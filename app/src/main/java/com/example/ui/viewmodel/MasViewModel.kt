package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActivityLog
import com.example.data.model.CatalogItem
import com.example.data.model.Category
import com.example.data.model.CloudBackupRecord
import com.example.data.model.CompanySettings
import com.example.data.model.Customer
import com.example.data.model.CustomerLedgerEntry
import com.example.data.model.DashboardStats
import com.example.data.model.DatedAmountEntry
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.LineItemDraft
import com.example.data.model.MonthlyStat
import com.example.data.model.Payment
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentReminderLog
import com.example.data.model.Quotation
import com.example.data.model.QuotationItem
import com.example.data.model.TeamRole
import com.example.data.model.UserProfile
import com.example.data.repository.MasRepository
import com.example.util.AppLanguage
import com.example.util.CurrencyFormatter
import com.example.util.PakistanTime
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MasWorkspaceData(
    val isLoading: Boolean = true,
    val isDemoMode: Boolean = false,
    val errorMessage: String? = null,
    val userProfile: UserProfile? = null,
    val language: AppLanguage = AppLanguage.EN,
    val companySettings: CompanySettings = CompanySettings(),
    val customers: List<Customer> = emptyList(),
    val categories: List<Category> = emptyList(),
    val items: List<CatalogItem> = emptyList(),
    val invoices: List<Invoice> = emptyList(),
    val invoiceItems: List<InvoiceItem> = emptyList(),
    val quotations: List<Quotation> = emptyList(),
    val quotationItems: List<QuotationItem> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val receipts: List<PaymentReceipt> = emptyList(),
    val ledgerEntries: List<CustomerLedgerEntry> = emptyList(),
    val roles: List<TeamRole> = emptyList(),
    val activityLogs: List<ActivityLog> = emptyList(),
    val cloudBackups: List<CloudBackupRecord> = emptyList(),
    val paymentReminders: List<PaymentReminderLog> = emptyList(),
    val stats: DashboardStats = DashboardStats(),
    val activeRole: TeamRole = TeamRole(
        memberName = "Owner",
        roleName = "Owner",
        canManageInvoices = true,
        canManageQuotations = true,
        canManagePayments = true,
        canManageCustomers = true,
        canManageItems = true,
        canViewReports = true,
        canManageSettings = true,
    ),
)

internal fun computeDashboardStatsShared(
    invoices: List<Invoice>,
    quotations: List<Quotation>,
): DashboardStats {
    val today = PakistanTime.todayIso()
    var totalSales = 0.0
    var totalReceived = 0.0
    var totalOutstanding = 0.0
    var paid = 0
    var partial = 0
    var unpaid = 0
    var overdue = 0

    for (inv in invoices) {
        totalSales += inv.netAmount
        totalReceived += inv.amountPaid
        totalOutstanding += inv.remainingDue
        when {
            inv.paymentStatus == "paid" || inv.remainingDue <= 0.01 -> paid++
            inv.paymentStatus == "partial" -> partial++
            inv.dueDate.isNotBlank() && inv.dueDate < today && inv.remainingDue > 0.01 -> overdue++
            else -> unpaid++
        }
    }

    val monthlyMap = invoices.groupBy { it.monthKey.ifBlank { PakistanTime.extractMonthKey(it.issueDate) } }
        .map { (month, list) ->
            MonthlyStat(
                monthKey = month,
                totalSales = CurrencyFormatter.round2(list.sumOf { it.netAmount }),
                totalReceived = CurrencyFormatter.round2(list.sumOf { it.amountPaid }),
                invoiceCount = list.size,
            )
        }
        .sortedByDescending { it.monthKey }

    return DashboardStats(
        totalInvoices = invoices.size,
        totalQuotations = quotations.size,
        totalSales = CurrencyFormatter.round2(totalSales),
        totalReceived = CurrencyFormatter.round2(totalReceived),
        totalOutstanding = CurrencyFormatter.round2(totalOutstanding),
        paidInvoices = paid,
        partialInvoices = partial,
        unpaidInvoices = unpaid,
        overdueInvoices = overdue,
        acceptedQuotations = quotations.count { it.status == "accepted" || it.status == "converted" },
        pendingQuotations = quotations.count { it.status == "draft" || it.status == "sent" || it.status == "pending" },
        rejectedQuotations = quotations.count { it.status == "rejected" },
        monthlyStats = monthlyMap,
    )
}

class MasViewModel(
    private val repository: MasRepository,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
) : ViewModel(), MasSessionActions {

    private val _busy = MutableStateFlow(false)
    override val isBusy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    override val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _localLanguageOverride = MutableStateFlow<AppLanguage?>(null)

    private val _selectedRoleId = MutableStateFlow<String?>(null)

    private var autoBackupCheckedThisSession = false

    private fun <T> Flow<T>.safeCatch(fallback: T, label: String): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Stream error on $label", rootError)
        _feedbackMessage.value = rootError.message ?: "Error loading $label"
        emit(fallback)
    }

    private val coreBundleA = combine(
        repository.observeUserProfile(currentUserId).safeCatch(null, "profile"),
        repository.observeCompanySettings(currentUserId).safeCatch(CompanySettings(userId = currentUserId), "settings"),
        repository.observeCustomers(currentUserId).safeCatch(emptyList(), "customers"),
        repository.observeCategories(currentUserId).safeCatch(emptyList(), "categories"),
        repository.observeItems(currentUserId).safeCatch(emptyList(), "items"),
    ) { profile, settings, customers, categories, items ->
        CoreBundleA(profile, settings, customers, categories, items)
    }

    private val coreBundleB = combine(
        repository.observeInvoices(currentUserId).safeCatch(emptyList(), "invoices"),
        repository.observeAllInvoiceItems(currentUserId).safeCatch(emptyList(), "invoice_items"),
        repository.observeQuotations(currentUserId).safeCatch(emptyList(), "quotations"),
        repository.observeAllQuotationItems(currentUserId).safeCatch(emptyList(), "quotation_items"),
        repository.observePayments(currentUserId).safeCatch(emptyList(), "payments"),
    ) { invoices, invoiceItems, quotations, quotationItems, payments ->
        CoreBundleB(invoices, invoiceItems, quotations, quotationItems, payments)
    }

    private val coreBundleC = combine(
        repository.observeReceipts(currentUserId).safeCatch(emptyList(), "receipts"),
        repository.observeCustomerLedger(currentUserId).safeCatch(emptyList(), "ledger"),
        repository.observeRoles(currentUserId).safeCatch(emptyList(), "roles"),
        repository.observeActivityLogs(currentUserId).safeCatch(emptyList(), "logs"),
    ) { receipts, ledger, roles, logs ->
        CoreBundleC(receipts, ledger, roles, logs)
    }

    private val coreBundleD = combine(
        repository.observeCloudBackups(currentUserId).safeCatch(emptyList(), "cloud_backups"),
        repository.observePaymentReminders(currentUserId).safeCatch(emptyList(), "payment_reminders"),
        _localLanguageOverride,
        _selectedRoleId,
    ) { cloudBackups, reminders, langOverride, selectedRoleId ->
        CoreBundleD(cloudBackups, reminders, langOverride, selectedRoleId)
    }

    override val uiState: StateFlow<MasWorkspaceData> = combine(
        coreBundleA,
        coreBundleB,
        coreBundleC,
        coreBundleD,
    ) { a, b, c, d ->
        val sortedInvoices = b.invoices.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        val sortedQuotations = b.quotations.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        val sortedPayments = b.payments.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        val sortedReceipts = c.receipts.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        val sortedLedger = c.ledger.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        val sortedLogs = c.logs.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        val sortedBackups = d.cloudBackups.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        val sortedReminders = d.paymentReminders.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        val sortedCustomers = a.customers.sortedBy { it.customerName.lowercase() }
        val sortedItems = a.items.sortedBy { it.itemName.lowercase() }
        val sortedCategories = a.categories.sortedBy { it.name.lowercase() }

        val lang = d.langOverride ?: if (a.profile?.preferredLanguage == "ur") AppLanguage.UR else AppLanguage.EN
        val activeRole = c.roles.firstOrNull { it.id == d.selectedRoleId }
            ?: c.roles.firstOrNull { it.roleName == "Owner" }
            ?: MasWorkspaceData().activeRole

        MasWorkspaceData(
            isLoading = false,
            isDemoMode = false,
            userProfile = a.profile,
            language = lang,
            companySettings = a.settings,
            customers = sortedCustomers,
            categories = sortedCategories,
            items = sortedItems,
            invoices = sortedInvoices,
            invoiceItems = b.invoiceItems,
            quotations = sortedQuotations,
            quotationItems = b.quotationItems,
            payments = sortedPayments,
            receipts = sortedReceipts,
            ledgerEntries = sortedLedger,
            roles = c.roles,
            activityLogs = sortedLogs,
            cloudBackups = sortedBackups,
            paymentReminders = sortedReminders,
            stats = computeDashboardStatsShared(sortedInvoices, sortedQuotations),
            activeRole = activeRole,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = MasWorkspaceData(isLoading = true),
    )

    init {
        viewModelScope.launch {
            try {
                repository.ensureWorkspaceInitialized(currentUserId, userDisplayName, userEmail)
                val readyState = uiState.first { !it.isLoading }
                maybeRunAutoDailyBackup(readyState)
            } catch (e: Exception) {
                Log.w(TAG, "Workspace init warning", e)
            }
        }
    }

    private suspend fun maybeRunAutoDailyBackup(state: MasWorkspaceData) {
        if (autoBackupCheckedThisSession) return
        autoBackupCheckedThisSession = true
        val settings = state.companySettings
        val today = PakistanTime.todayIso()
        val hasBusinessData = state.invoices.isNotEmpty() || state.quotations.isNotEmpty() || state.customers.isNotEmpty()
        if (settings.autoDailyBackupEnabled && settings.lastAutoBackupDate != today && hasBusinessData) {
            try {
                repository.createCloudBackupSnapshot(
                    userId = currentUserId,
                    backupType = "auto_daily",
                    actorEmail = userEmail,
                    actorRole = state.activeRole.roleName,
                    retentionDays = settings.backupRetentionDays,
                )
            } catch (e: Exception) {
                Log.w(TAG, "Auto daily cloud backup skipped", e)
            }
        }
    }

    override fun clearFeedback() {
        _feedbackMessage.value = null
    }

    override fun showMessage(msg: String) {
        _feedbackMessage.value = msg
    }

    override fun toggleLanguage() {
        val current = uiState.value.language
        val next = if (current == AppLanguage.EN) AppLanguage.UR else AppLanguage.EN
        _localLanguageOverride.value = next
        viewModelScope.launch {
            try {
                repository.updatePreferredLanguage(currentUserId, next.code)
            } catch (_: Exception) {
            }
        }
    }

    override fun switchActiveRolePreview(roleId: String) {
        _selectedRoleId.value = roleId
    }

    private fun actorRoleName(): String = uiState.value.activeRole.roleName

    private inline fun runTask(crossinline block: suspend () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedbackMessage.value = e.localizedMessage ?: "Operation failed"
            } finally {
                _busy.value = false
            }
        }
    }

    override fun saveCompanySettings(settings: CompanySettings) = runTask {
        repository.saveCompanySettings(currentUserId, settings, userEmail, actorRoleName())
        _feedbackMessage.value = "Company settings saved"
    }

    override fun saveCustomer(customer: Customer, onDone: (String) -> Unit) = runTask {
        val id = repository.saveCustomer(currentUserId, customer, userEmail, actorRoleName())
        _feedbackMessage.value = "Customer saved"
        onDone(id)
    }

    override fun deleteCustomer(customer: Customer) = runTask {
        repository.deleteCustomer(currentUserId, customer.id, customer.customerName, userEmail, actorRoleName())
        _feedbackMessage.value = "Customer deleted"
    }

    override fun saveCategory(category: Category) = runTask {
        repository.saveCategory(currentUserId, category)
        _feedbackMessage.value = "Category saved"
    }

    override fun deleteCategory(categoryId: String) = runTask {
        repository.deleteCategory(currentUserId, categoryId)
        _feedbackMessage.value = "Category deleted"
    }

    override fun saveCatalogItem(item: CatalogItem) = runTask {
        repository.saveCatalogItem(currentUserId, item, userEmail, actorRoleName())
        _feedbackMessage.value = "Item saved"
    }

    override fun deleteCatalogItem(item: CatalogItem) = runTask {
        repository.deleteCatalogItem(currentUserId, item.id, item.itemName, userEmail, actorRoleName())
        _feedbackMessage.value = "Item deleted"
    }

    override fun createInvoice(
        customer: Customer,
        issueDate: String,
        dueDate: String,
        items: List<LineItemDraft>,
        discount: Double,
        taxAmount: Double,
        advanceEntries: List<DatedAmountEntry>,
        paymentMethod: String,
        notes: String,
        signatureBase64: String,
        signedBy: String,
        signedAt: String,
        stampBase64: String,
        paymentProofBase64: String,
        transactionId: String,
        paymentProofProvider: String,
        onCreated: (String) -> Unit,
    ) = runTask {
        val id = repository.createInvoiceAtomic(
            userId = currentUserId,
            customer = customer,
            issueDate = issueDate,
            dueDate = dueDate,
            items = items,
            discount = discount,
            taxAmount = taxAmount,
            advanceEntries = advanceEntries,
            paymentMethod = paymentMethod,
            notes = notes,
            signatureBase64 = signatureBase64,
            signedBy = signedBy,
            signedAt = signedAt,
            stampBase64 = stampBase64,
            paymentProofBase64 = paymentProofBase64,
            transactionId = transactionId,
            paymentProofProvider = paymentProofProvider,
            actorEmail = userEmail,
            actorRole = actorRoleName(),
        )
        _feedbackMessage.value = "Invoice created successfully"
        onCreated(id)
    }

    override fun updateInvoiceSignature(
        invoiceId: String,
        signatureBase64: String,
        signedBy: String,
        signedAt: String,
    ) = runTask {
        repository.updateInvoiceSignature(
            userId = currentUserId,
            invoiceId = invoiceId,
            signatureBase64 = signatureBase64,
            signedBy = signedBy,
            signedAt = signedAt,
            actorEmail = userEmail,
            actorRole = actorRoleName(),
        )
        _feedbackMessage.value = "Invoice digital signature saved"
    }

    override fun updateInvoiceStamp(
        invoiceId: String,
        stampBase64: String,
    ) = runTask {
        repository.updateInvoiceStamp(
            userId = currentUserId,
            invoiceId = invoiceId,
            stampBase64 = stampBase64,
            actorEmail = userEmail,
            actorRole = actorRoleName(),
        )
        _feedbackMessage.value = if (stampBase64.isNotBlank()) "Official stamp saved on invoice" else "Stamp removed from invoice"
    }

    override fun updateInvoicePaymentProof(
        invoiceId: String,
        paymentProofBase64: String,
        transactionId: String,
        paymentProofProvider: String,
    ) = runTask {
        repository.updateInvoicePaymentProof(
            userId = currentUserId,
            invoiceId = invoiceId,
            paymentProofBase64 = paymentProofBase64,
            transactionId = transactionId,
            paymentProofProvider = paymentProofProvider,
            actorEmail = userEmail,
            actorRole = actorRoleName(),
        )
        _feedbackMessage.value = "Payment proof & TID saved"
    }

    override fun recordAdvance(
        invoiceId: String,
        amount: Double,
        advanceDate: String,
        method: String,
        note: String,
        onRecorded: () -> Unit,
    ) = runTask {
        repository.recordAdvanceAtomic(
            userId = currentUserId,
            invoiceId = invoiceId,
            amount = amount,
            advanceDate = advanceDate,
            method = method,
            note = note,
            actorEmail = userEmail,
            actorRole = actorRoleName(),
        )
        _feedbackMessage.value = "Advance amount recorded"
        onRecorded()
    }

    override fun deleteInvoice(invoice: Invoice) = runTask {
        repository.deleteInvoice(currentUserId, invoice, userEmail, actorRoleName())
        _feedbackMessage.value = "Invoice ${invoice.invoiceNumber} deleted"
    }

    override fun saveQuotation(
        existing: Quotation?,
        customer: Customer,
        quotationDate: String,
        validUntil: String,
        items: List<LineItemDraft>,
        discount: Double,
        taxAmount: Double,
        status: String,
        termsAndConditions: String,
        notes: String,
        onSaved: (String) -> Unit,
    ) = runTask {
        val id = repository.saveQuotationAtomic(
            userId = currentUserId,
            existingQuotation = existing,
            customer = customer,
            quotationDate = quotationDate,
            validUntil = validUntil,
            items = items,
            discount = discount,
            taxAmount = taxAmount,
            status = status,
            termsAndConditions = termsAndConditions,
            notes = notes,
            actorEmail = userEmail,
            actorRole = actorRoleName(),
        )
        _feedbackMessage.value = "Quotation saved"
        onSaved(id)
    }

    override fun updateQuotationStatus(quotation: Quotation, status: String) = runTask {
        repository.updateQuotationStatus(currentUserId, quotation, status, userEmail, actorRoleName())
        _feedbackMessage.value = "Quotation marked as ${status.uppercase()}"
    }

    override fun deleteQuotation(quotation: Quotation) = runTask {
        repository.deleteQuotation(currentUserId, quotation, userEmail, actorRoleName())
        _feedbackMessage.value = "Quotation ${quotation.quotationNumber} deleted"
    }

    override fun convertQuotationToInvoice(quotation: Quotation, onConverted: (String) -> Unit) = runTask {
        val newInvId = repository.convertQuotationToInvoiceAtomic(currentUserId, quotation.id, userEmail, actorRoleName())
        _feedbackMessage.value = "Converted ${quotation.quotationNumber} to Invoice"
        onConverted(newInvId)
    }

    override fun recordPayment(
        invoiceId: String,
        amount: Double,
        paymentMethod: String,
        paymentDate: String,
        referenceNo: String,
        notes: String,
        onRecorded: (String) -> Unit,
    ) = runTask {
        val rcpId = repository.recordPaymentAtomic(
            userId = currentUserId,
            invoiceId = invoiceId,
            amount = amount,
            paymentMethod = paymentMethod,
            paymentDate = paymentDate,
            referenceNo = referenceNo,
            notes = notes,
            actorEmail = userEmail,
            actorRole = actorRoleName(),
        )
        _feedbackMessage.value = "Payment recorded & receipt generated"
        onRecorded(rcpId)
    }

    override fun saveRole(role: TeamRole) = runTask {
        repository.saveRole(currentUserId, role, userEmail, actorRoleName())
        _feedbackMessage.value = "Role updated"
    }

    override fun deleteRole(role: TeamRole) = runTask {
        repository.deleteRole(currentUserId, role.id, role.memberName, userEmail, actorRoleName())
        _feedbackMessage.value = "Team member removed"
    }

    override fun exportBackup(onReady: (String) -> Unit) = runTask {
        val json = repository.exportBackupJson(currentUserId)
        _feedbackMessage.value = "Backup generated"
        onReady(json)
    }

    override fun restoreBackup(jsonStr: String) = runTask {
        val count = repository.restoreBackupJson(currentUserId, jsonStr, userEmail, actorRoleName())
        _feedbackMessage.value = "Restored $count records from backup"
    }

    override fun updateCloudBackupConfig(
        autoDailyEnabled: Boolean,
        frequency: String,
        retentionDays: Long,
    ) = runTask {
        val updated = uiState.value.companySettings.copy(
            autoDailyBackupEnabled = autoDailyEnabled,
            backupFrequency = frequency,
            backupRetentionDays = retentionDays,
        )
        repository.saveCompanySettings(currentUserId, updated, userEmail, actorRoleName())
        _feedbackMessage.value = if (autoDailyEnabled) {
            "Automatic daily cloud backup enabled ($frequency)"
        } else {
            "Automatic daily cloud backup paused"
        }
    }

    override fun triggerCloudBackup(backupType: String) = runTask {
        repository.createCloudBackupSnapshot(
            userId = currentUserId,
            backupType = backupType,
            actorEmail = userEmail,
            actorRole = actorRoleName(),
            retentionDays = uiState.value.companySettings.backupRetentionDays,
        )
        _feedbackMessage.value = "Cloud backup saved to Firestore"
    }

    override fun deleteCloudBackup(backup: CloudBackupRecord) = runTask {
        repository.deleteCloudBackup(currentUserId, backup.id, userEmail, actorRoleName())
        _feedbackMessage.value = "Cloud backup snapshot deleted"
    }

    override fun restoreCloudBackup(backup: CloudBackupRecord) = runTask {
        val count = repository.restoreBackupJson(currentUserId, backup.payloadJson, userEmail, actorRoleName())
        _feedbackMessage.value = "Restored $count records from cloud backup (${backup.backupDate})"
    }

    override fun saveReminderSettings(
        enabled: Boolean,
        daysBefore: Long,
        daysAfter: Long,
        emailEnabled: Boolean,
        whatsappEnabled: Boolean,
        emailTemplate: String,
        whatsappTemplate: String,
    ) = runTask {
        val updated = uiState.value.companySettings.copy(
            remindersEnabled = enabled,
            reminderDaysBefore = daysBefore.coerceIn(0L, 60L),
            reminderDaysAfter = daysAfter.coerceIn(0L, 90L),
            reminderEmailEnabled = emailEnabled,
            reminderWhatsappEnabled = whatsappEnabled,
            reminderEmailTemplate = emailTemplate.trim(),
            reminderWhatsappTemplate = whatsappTemplate.trim(),
        )
        repository.saveCompanySettings(currentUserId, updated, userEmail, actorRoleName())
        _feedbackMessage.value = if (enabled) "Payment reminder rules saved" else "Payment reminders paused"
    }

    override fun recordReminderLog(log: PaymentReminderLog) = runTask {
        repository.recordPaymentReminder(currentUserId, log, userEmail, actorRoleName())
        _feedbackMessage.value = "Reminder logged (${log.channel.uppercase()} — ${log.status})"
    }

    override fun deleteReminderLog(logId: String) = runTask {
        repository.deletePaymentReminder(currentUserId, logId)
        _feedbackMessage.value = "Reminder history item deleted"
    }

    private data class CoreBundleA(
        val profile: UserProfile?,
        val settings: CompanySettings,
        val customers: List<Customer>,
        val categories: List<Category>,
        val items: List<CatalogItem>,
    )

    private data class CoreBundleB(
        val invoices: List<Invoice>,
        val invoiceItems: List<InvoiceItem>,
        val quotations: List<Quotation>,
        val quotationItems: List<QuotationItem>,
        val payments: List<Payment>,
    )

    private data class CoreBundleC(
        val receipts: List<PaymentReceipt>,
        val ledger: List<CustomerLedgerEntry>,
        val roles: List<TeamRole>,
        val logs: List<ActivityLog>,
    )

    private data class CoreBundleD(
        val cloudBackups: List<CloudBackupRecord>,
        val paymentReminders: List<PaymentReminderLog>,
        val langOverride: AppLanguage?,
        val selectedRoleId: String?,
    )

    private companion object {
        const val TAG = "MasViewModel"
    }
}
