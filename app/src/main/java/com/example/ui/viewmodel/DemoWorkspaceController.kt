package com.example.ui.viewmodel

import com.example.data.model.ActivityLog
import com.example.data.model.CatalogItem
import com.example.data.model.Category
import com.example.data.model.CloudBackupRecord
import com.example.data.model.CompanySettings
import com.example.data.model.Customer
import com.example.data.model.CustomerLedgerEntry
import com.example.data.model.DatedAmountEntry
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.LineItemDraft
import com.example.data.model.Payment
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentReminderLog
import com.example.data.model.Quotation
import com.example.data.model.QuotationItem
import com.example.data.model.TeamRole
import com.example.data.model.UserProfile
import com.example.util.AppLanguage
import com.example.util.CurrencyFormatter
import com.example.util.PakistanTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject

/**
 * Purely local, in-memory controller for Guest / Demo Mode.
 * Performs ZERO Firestore / FirebaseAuth calls so unauthenticated testing never touches cloud rules.
 */
class DemoWorkspaceController : MasSessionActions {

    private var invCounter = 3
    private var quoCounter = 2
    private var rcpCounter = 3
    private var seqCounter = 100

    private val initialCustomers = listOf(
        Customer(
            id = "demo_cust_1",
            userId = "demo_guest",
            customerCode = "CUST-0001",
            customerName = "Tariq Mehmood",
            companyName = "Lahore Precision Mills",
            contactPerson = "Tariq Mehmood",
            mobileNumber = "+92 300 4567890",
            whatsappNumber = "+92 300 4567890",
            email = "accounts@lahoreprecision.pk",
            address = "Plot 42, Sundar Industrial Estate, Lahore",
            ntn = "4123456-7",
            previousBalance = 145000.0,
            totalInvoices = 2L,
            totalPayments = 120000.0,
        ),
        Customer(
            id = "demo_cust_2",
            userId = "demo_guest",
            customerCode = "CUST-0002",
            customerName = "Faisal Raza",
            companyName = "Indus Auto Components Ltd",
            contactPerson = "Faisal Raza",
            mobileNumber = "+92 321 9876543",
            whatsappNumber = "+92 321 9876543",
            email = "procurement@indusauto.pk",
            address = "Sector I-9/3, Islamabad",
            ntn = "7894561-2",
            previousBalance = 0.0,
            totalInvoices = 1L,
            totalPayments = 85000.0,
        ),
    )

    private val initialCategories = listOf(
        Category(id = "demo_cat_1", userId = "demo_guest", name = "CNC Machining", description = "Precision turning & milling"),
        Category(id = "demo_cat_2", userId = "demo_guest", name = "Steel Fabrication", description = "Industrial assemblies & frames"),
    )

    private val initialItems = listOf(
        CatalogItem(
            id = "demo_item_1",
            userId = "demo_guest",
            itemCode = "ITM-0001",
            itemName = "CNC Hydraulic Shaft Assembly",
            description = "Hardened 4140 alloy steel, tolerance ±0.02mm",
            categoryId = "demo_cat_1",
            categoryName = "CNC Machining",
            unit = "pcs",
            purchasePrice = 14000.0,
            salePrice = 22500.0,
            taxPercentage = 18.0,
        ),
        CatalogItem(
            id = "demo_item_2",
            userId = "demo_guest",
            itemCode = "ITM-0002",
            itemName = "SS-304 Flange 6-Inch Heavy Duty",
            description = "Laser cut and CNC faced ANSI 150# flange",
            categoryId = "demo_cat_2",
            categoryName = "Steel Fabrication",
            unit = "pcs",
            purchasePrice = 5500.0,
            salePrice = 8500.0,
            taxPercentage = 18.0,
        ),
        CatalogItem(
            id = "demo_item_3",
            userId = "demo_guest",
            itemCode = "ITM-0003",
            itemName = "Gearbox Overhaul & Calibration Service",
            description = "On-site alignment, bearing replacement & laser balancing",
            categoryId = "demo_cat_1",
            categoryName = "CNC Machining",
            unit = "job",
            purchasePrice = 18000.0,
            salePrice = 40000.0,
            taxPercentage = 0.0,
        ),
    )

    private val today = PakistanTime.todayIso()
    private val initialInvoices = listOf(
        Invoice(
            id = "demo_inv_1",
            userId = "demo_guest",
            invoiceNumber = "INV-2026-0001",
            customerId = "demo_cust_1",
            customerName = "Tariq Mehmood",
            customerCompany = "Lahore Precision Mills",
            customerAddress = "Plot 42, Sundar Industrial Estate, Lahore",
            customerPhone = "+92 300 4567890",
            customerEmail = "accounts@lahoreprecision.pk",
            customerNtn = "4123456-7",
            issueDate = today,
            dueDate = PakistanTime.addDaysIso(2),
            subtotal = 265000.0,
            discount = 0.0,
            taxAmount = 0.0,
            netAmount = 265000.0,
            totalAmount = 265000.0,
            advancePayment = 60000.0,
            advanceEntries = listOf(
                DatedAmountEntry(amount = 35000.0, date = today, method = "Bank Transfer", note = "1st booking advance"),
                DatedAmountEntry(amount = 25000.0, date = today, method = "Cash", note = "Material deposit"),
            ),
            previousBalance = 0.0,
            amountPaid = 120000.0,
            remainingDue = 145000.0,
            paymentMethod = "Bank Transfer",
            paymentStatus = "partial",
            notes = "Urgent delivery batch — Gate Pass #LP-88",
            monthKey = PakistanTime.extractMonthKey(today),
            yearKey = PakistanTime.extractYearKey(today),
        ),
        Invoice(
            id = "demo_inv_2",
            userId = "demo_guest",
            invoiceNumber = "INV-2026-0002",
            customerId = "demo_cust_2",
            customerName = "Faisal Raza",
            customerCompany = "Indus Auto Components Ltd",
            customerAddress = "Sector I-9/3, Islamabad",
            customerPhone = "+92 321 9876543",
            customerEmail = "procurement@indusauto.pk",
            customerNtn = "7894561-2",
            issueDate = today,
            dueDate = PakistanTime.addDaysIso(10),
            subtotal = 85000.0,
            discount = 0.0,
            taxAmount = 0.0,
            netAmount = 85000.0,
            totalAmount = 85000.0,
            advancePayment = 0.0,
            previousBalance = 0.0,
            amountPaid = 85000.0,
            remainingDue = 0.0,
            paymentMethod = "Bank Transfer",
            paymentStatus = "paid",
            notes = "Settled in full",
            monthKey = PakistanTime.extractMonthKey(today),
            yearKey = PakistanTime.extractYearKey(today),
        ),
        Invoice(
            id = "demo_inv_3",
            userId = "demo_guest",
            invoiceNumber = "INV-2026-0003",
            customerId = "demo_cust_1",
            customerName = "Tariq Mehmood",
            customerCompany = "Lahore Precision Mills",
            customerAddress = "Plot 42, Sundar Industrial Estate, Lahore",
            customerPhone = "+92 300 4567890",
            customerEmail = "accounts@lahoreprecision.pk",
            customerNtn = "4123456-7",
            issueDate = PakistanTime.addDaysIso(-18),
            dueDate = PakistanTime.addDaysIso(-3),
            subtotal = 48000.0,
            discount = 0.0,
            taxAmount = 0.0,
            netAmount = 48000.0,
            totalAmount = 48000.0,
            advancePayment = 0.0,
            previousBalance = 0.0,
            amountPaid = 0.0,
            remainingDue = 48000.0,
            paymentMethod = "Bank Transfer",
            paymentStatus = "overdue",
            notes = "Balance overdue — follow up via Email / WhatsApp",
            monthKey = PakistanTime.extractMonthKey(today),
            yearKey = PakistanTime.extractYearKey(today),
        ),
    )

    private val initialInvoiceItems = listOf(
        InvoiceItem(
            id = "demo_ii_1",
            userId = "demo_guest",
            invoiceId = "demo_inv_1",
            catalogItemId = "demo_item_1",
            itemName = "CNC Hydraulic Shaft Assembly",
            description = "Hardened 4140 alloy steel, tolerance ±0.02mm",
            unit = "pcs",
            unitPrice = 22500.0,
            quantity = 10.0,
            lineAmount = 225000.0,
            sortOrder = 0L,
        ),
        InvoiceItem(
            id = "demo_ii_2",
            userId = "demo_guest",
            invoiceId = "demo_inv_1",
            catalogItemId = "demo_item_3",
            itemName = "Gearbox Overhaul & Calibration Service",
            description = "On-site alignment & laser balancing",
            unit = "job",
            unitPrice = 40000.0,
            quantity = 1.0,
            lineAmount = 40000.0,
            sortOrder = 1L,
        ),
        InvoiceItem(
            id = "demo_ii_3",
            userId = "demo_guest",
            invoiceId = "demo_inv_2",
            catalogItemId = "demo_item_2",
            itemName = "SS-304 Flange 6-Inch Heavy Duty",
            description = "ANSI 150# machined flange",
            unit = "pcs",
            unitPrice = 8500.0,
            quantity = 10.0,
            lineAmount = 85000.0,
            sortOrder = 0L,
        ),
    )

    private val initialPayments = listOf(
        Payment(
            id = "demo_pay_1",
            userId = "demo_guest",
            invoiceId = "demo_inv_1",
            invoiceNumber = "INV-2026-0001",
            customerId = "demo_cust_1",
            customerName = "Tariq Mehmood",
            amount = 60000.0,
            paymentMethod = "Bank Transfer",
            paymentDate = today,
            referenceNo = "MEZN-99812",
            notes = "Installment payment against shaft assembly",
            receiptId = "demo_rcp_1",
            receiptNumber = "RCP-2026-0001",
        ),
        Payment(
            id = "demo_pay_2",
            userId = "demo_guest",
            invoiceId = "demo_inv_2",
            invoiceNumber = "INV-2026-0002",
            customerId = "demo_cust_2",
            customerName = "Faisal Raza",
            amount = 85000.0,
            paymentMethod = "Bank Transfer",
            paymentDate = today,
            referenceNo = "HBL-77102",
            notes = "Full payment",
            receiptId = "demo_rcp_2",
            receiptNumber = "RCP-2026-0002",
        ),
    )

    private val initialReceipts = listOf(
        PaymentReceipt(
            id = "demo_rcp_1",
            userId = "demo_guest",
            receiptNumber = "RCP-2026-0001",
            paymentId = "demo_pay_1",
            invoiceId = "demo_inv_1",
            invoiceNumber = "INV-2026-0001",
            customerId = "demo_cust_1",
            customerName = "Tariq Mehmood",
            amountPaid = 60000.0,
            remainingBalance = 145000.0,
            paymentMethod = "Bank Transfer",
            paymentDate = today,
            referenceNo = "MEZN-99812",
        ),
        PaymentReceipt(
            id = "demo_rcp_2",
            userId = "demo_guest",
            receiptNumber = "RCP-2026-0002",
            paymentId = "demo_pay_2",
            invoiceId = "demo_inv_2",
            invoiceNumber = "INV-2026-0002",
            customerId = "demo_cust_2",
            customerName = "Faisal Raza",
            amountPaid = 85000.0,
            remainingBalance = 0.0,
            paymentMethod = "Bank Transfer",
            paymentDate = today,
            referenceNo = "HBL-77102",
        ),
    )

    private val initialQuotations = listOf(
        Quotation(
            id = "demo_quo_1",
            userId = "demo_guest",
            quotationNumber = "QUO-2026-0001",
            customerId = "demo_cust_1",
            customerName = "Tariq Mehmood",
            customerCompany = "Lahore Precision Mills",
            customerAddress = "Plot 42, Sundar Industrial Estate, Lahore",
            customerPhone = "+92 300 4567890",
            customerEmail = "accounts@lahoreprecision.pk",
            customerNtn = "4123456-7",
            quotationDate = today,
            validUntil = PakistanTime.addDaysIso(20),
            subtotal = 68000.0,
            discount = 0.0,
            taxAmount = 0.0,
            grandTotal = 68000.0,
            status = "sent",
            termsAndConditions = "50% advance with purchase order, balance upon inspection.",
            notes = "Ex-works Lahore quotation",
            monthKey = PakistanTime.extractMonthKey(today),
            yearKey = PakistanTime.extractYearKey(today),
        )
    )

    private val initialQuotationItems = listOf(
        QuotationItem(
            id = "demo_qi_1",
            userId = "demo_guest",
            quotationId = "demo_quo_1",
            catalogItemId = "demo_item_2",
            itemName = "SS-304 Flange 6-Inch Heavy Duty",
            description = "ANSI 150# flange",
            unit = "pcs",
            unitPrice = 8500.0,
            quantity = 8.0,
            lineAmount = 68000.0,
            sortOrder = 0L,
        )
    )

    private val ownerRole = TeamRole(
        id = "owner_default",
        userId = "demo_guest",
        memberName = "Guest Owner (Demo)",
        email = "demo@masengineering.pk",
        roleName = "Owner",
        canManageInvoices = true,
        canManageQuotations = true,
        canManagePayments = true,
        canManageCustomers = true,
        canManageItems = true,
        canViewReports = true,
        canManageSettings = true,
        isActive = true,
    )

    private val _uiState = MutableStateFlow(
        MasWorkspaceData(
            isLoading = false,
            isDemoMode = true,
            userProfile = UserProfile(
                id = "demo_guest",
                userId = "demo_guest",
                displayName = "Guest User (Demo)",
                email = "demo@masengineering.pk",
                preferredLanguage = "en",
            ),
            language = AppLanguage.EN,
            companySettings = CompanySettings(
                id = "default",
                userId = "demo_guest",
                upiId = "masengineering@okaxis",
                paymentQrEnabled = true,
                autoDailyBackupEnabled = true,
                lastAutoBackupDate = today,
                lastBackupAt = PakistanTime.nowReadable(),
            ),
            customers = initialCustomers,
            categories = initialCategories,
            items = initialItems,
            invoices = initialInvoices,
            invoiceItems = initialInvoiceItems,
            quotations = initialQuotations,
            quotationItems = initialQuotationItems,
            payments = initialPayments,
            receipts = initialReceipts,
            ledgerEntries = listOf(
                CustomerLedgerEntry(
                    id = "demo_led_1",
                    userId = "demo_guest",
                    customerId = "demo_cust_1",
                    customerName = "Tariq Mehmood",
                    entryType = "invoice",
                    referenceNumber = "INV-2026-0001",
                    description = "Invoice INV-2026-0001",
                    debitAmount = 265000.0,
                    creditAmount = 120000.0,
                    runningBalance = 145000.0,
                    entryDate = today,
                )
            ),
            roles = listOf(ownerRole),
            activityLogs = listOf(
                ActivityLog(
                    id = "demo_log_1",
                    userId = "demo_guest",
                    actorEmail = "demo@masengineering.pk",
                    actorRole = "Owner",
                    action = "DEMO_SESSION",
                    entityType = "workspace",
                    summary = "Started local Guest / Demo workspace",
                    timestampStr = PakistanTime.nowReadable(),
                )
            ),
            cloudBackups = listOf(
                CloudBackupRecord(
                    id = "auto_$today",
                    userId = "demo_guest",
                    backupDate = today,
                    backupTimeLabel = PakistanTime.nowReadable(),
                    backupType = "auto_daily",
                    recordCount = 12L,
                    invoiceCount = 2L,
                    quotationCount = 1L,
                    customerCount = 2L,
                    payloadJson = "{}",
                )
            ),
            stats = computeDashboardStatsShared(initialInvoices, initialQuotations),
            activeRole = ownerRole,
        )
    )
    override val uiState: StateFlow<MasWorkspaceData> = _uiState.asStateFlow()

    private val _busy = MutableStateFlow(false)
    override val isBusy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    override val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private fun nextId(prefix: String): String = "${prefix}_${++seqCounter}"

    override fun clearFeedback() {
        _feedbackMessage.value = null
    }

    override fun showMessage(msg: String) {
        _feedbackMessage.value = msg
    }

    override fun toggleLanguage() {
        _uiState.update { cur ->
            cur.copy(language = if (cur.language == AppLanguage.EN) AppLanguage.UR else AppLanguage.EN)
        }
    }

    override fun switchActiveRolePreview(roleId: String) {
        _uiState.update { cur ->
            val found = cur.roles.firstOrNull { it.id == roleId } ?: cur.activeRole
            cur.copy(activeRole = found)
        }
    }

    override fun saveCompanySettings(settings: CompanySettings) {
        _uiState.update { it.copy(companySettings = settings) }
        _feedbackMessage.value = "Company settings updated (Demo Mode)"
    }

    override fun saveCustomer(customer: Customer, onDone: (String) -> Unit) {
        val id = customer.id.ifBlank { nextId("demo_cust") }
        val code = customer.customerCode.ifBlank { "CUST-${(seqCounter).toString().padStart(4, '0')}" }
        val saved = customer.copy(id = id, userId = "demo_guest", customerCode = code)
        _uiState.update { cur ->
            val updated = cur.customers.filterNot { it.id == id } + saved
            cur.copy(customers = updated.sortedBy { it.customerName.lowercase() })
        }
        _feedbackMessage.value = "Customer saved (Demo Mode)"
        onDone(id)
    }

    override fun deleteCustomer(customer: Customer) {
        _uiState.update { cur -> cur.copy(customers = cur.customers.filterNot { it.id == customer.id }) }
        _feedbackMessage.value = "Customer removed (Demo Mode)"
    }

    override fun saveCategory(category: Category) {
        val id = category.id.ifBlank { nextId("demo_cat") }
        val saved = category.copy(id = id, userId = "demo_guest")
        _uiState.update { cur ->
            cur.copy(categories = (cur.categories.filterNot { it.id == id } + saved).sortedBy { it.name.lowercase() })
        }
        _feedbackMessage.value = "Category saved"
    }

    override fun deleteCategory(categoryId: String) {
        _uiState.update { cur -> cur.copy(categories = cur.categories.filterNot { it.id == categoryId }) }
        _feedbackMessage.value = "Category deleted"
    }

    override fun saveCatalogItem(item: CatalogItem) {
        val id = item.id.ifBlank { nextId("demo_item") }
        val saved = item.copy(
            id = id,
            userId = "demo_guest",
            itemCode = item.itemCode.ifBlank { "ITM-${seqCounter.toString().padStart(4, '0')}" },
        )
        _uiState.update { cur ->
            cur.copy(items = (cur.items.filterNot { it.id == id } + saved).sortedBy { it.itemName.lowercase() })
        }
        _feedbackMessage.value = "Item saved"
    }

    override fun deleteCatalogItem(item: CatalogItem) {
        _uiState.update { cur -> cur.copy(items = cur.items.filterNot { it.id == item.id }) }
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
    ) {
        val invId = nextId("demo_inv")
        val invNo = "INV-${PakistanTime.extractYearKey(issueDate)}-${(invCounter++).toString().padStart(4, '0')}"
        val subtotal = CurrencyFormatter.round2(items.sumOf { it.lineAmount })
        val safeDisc = CurrencyFormatter.round2(discount.coerceAtLeast(0.0))
        val safeTax = CurrencyFormatter.round2(taxAmount.coerceAtLeast(0.0))
        val net = CurrencyFormatter.round2((subtotal - safeDisc + safeTax).coerceAtLeast(0.0))
        val total = CurrencyFormatter.round2(net + customer.previousBalance)
        val safeAdv = CurrencyFormatter.round2(advanceEntries.sumOf { it.amount })
        val rem = CurrencyFormatter.round2((total - safeAdv).coerceAtLeast(0.0))
        val status = when {
            rem <= 0.01 -> "paid"
            safeAdv > 0.0 -> "partial"
            else -> "unpaid"
        }
        val newInv = Invoice(
            id = invId,
            userId = "demo_guest",
            invoiceNumber = invNo,
            customerId = customer.id,
            customerName = customer.customerName,
            customerCompany = customer.companyName,
            customerAddress = customer.address,
            customerPhone = customer.mobileNumber,
            customerEmail = customer.email,
            customerNtn = customer.ntn,
            issueDate = issueDate,
            dueDate = dueDate,
            subtotal = subtotal,
            discount = safeDisc,
            taxAmount = safeTax,
            netAmount = net,
            totalAmount = total,
            advancePayment = safeAdv,
            advanceEntries = advanceEntries,
            previousBalance = customer.previousBalance,
            amountPaid = safeAdv,
            remainingDue = rem,
            paymentMethod = paymentMethod,
            paymentStatus = status,
            notes = notes,
            signatureBase64 = signatureBase64,
            signedBy = signedBy,
            signedAt = signedAt,
            stampBase64 = stampBase64,
            paymentProofBase64 = paymentProofBase64,
            transactionId = transactionId.trim(),
            paymentProofProvider = paymentProofProvider.trim(),
            monthKey = PakistanTime.extractMonthKey(issueDate),
            yearKey = PakistanTime.extractYearKey(issueDate),
        )
        val lineEntities = items.mapIndexed { idx, d ->
            InvoiceItem(
                id = nextId("demo_ii"),
                userId = "demo_guest",
                invoiceId = invId,
                catalogItemId = d.catalogItemId,
                itemName = d.itemName,
                description = d.description,
                unit = d.unit,
                unitPrice = d.unitPrice,
                quantity = d.quantity,
                lineAmount = d.lineAmount,
                sortOrder = idx.toLong(),
            )
        }
        _uiState.update { cur ->
            val invoices = listOf(newInv) + cur.invoices
            cur.copy(
                invoices = invoices,
                invoiceItems = cur.invoiceItems + lineEntities,
                stats = computeDashboardStatsShared(invoices, cur.quotations),
            )
        }
        _feedbackMessage.value = "Invoice $invNo created (Demo Mode)"
        onCreated(invId)
    }

    override fun updateInvoiceSignature(
        invoiceId: String,
        signatureBase64: String,
        signedBy: String,
        signedAt: String,
    ) {
        _uiState.update { cur ->
            val updated = cur.invoices.map { inv ->
                if (inv.id != invoiceId) inv else inv.copy(
                    signatureBase64 = signatureBase64,
                    signedBy = signedBy,
                    signedAt = signedAt,
                )
            }
            cur.copy(invoices = updated)
        }
        _feedbackMessage.value = "Digital signature applied (Demo Mode)"
    }

    override fun updateInvoiceStamp(
        invoiceId: String,
        stampBase64: String,
    ) {
        _uiState.update { cur ->
            val updated = cur.invoices.map { inv ->
                if (inv.id != invoiceId) inv else inv.copy(stampBase64 = stampBase64)
            }
            cur.copy(invoices = updated)
        }
        _feedbackMessage.value = if (stampBase64.isNotBlank()) "Official stamp applied (Demo Mode)" else "Stamp removed (Demo Mode)"
    }

    override fun updateInvoicePaymentProof(
        invoiceId: String,
        paymentProofBase64: String,
        transactionId: String,
        paymentProofProvider: String,
    ) {
        _uiState.update { cur ->
            val updated = cur.invoices.map { inv ->
                if (inv.id != invoiceId) inv else inv.copy(
                    paymentProofBase64 = paymentProofBase64,
                    transactionId = transactionId.trim(),
                    paymentProofProvider = paymentProofProvider.trim(),
                )
            }
            cur.copy(invoices = updated)
        }
        _feedbackMessage.value = "Payment proof & TID saved (Demo Mode)"
    }

    override fun recordAdvance(
        invoiceId: String,
        amount: Double,
        advanceDate: String,
        method: String,
        note: String,
        onRecorded: () -> Unit,
    ) {
        if (amount <= 0.0) return
        _uiState.update { cur ->
            val updatedInvoices = cur.invoices.map { inv ->
                if (inv.id != invoiceId) inv else {
                    val entries = inv.advanceEntries + DatedAmountEntry(amount, advanceDate, method, note)
                    val newPaid = CurrencyFormatter.round2(inv.amountPaid + amount)
                    val newRem = CurrencyFormatter.round2((inv.totalAmount - newPaid).coerceAtLeast(0.0))
                    inv.copy(
                        advancePayment = CurrencyFormatter.round2(entries.sumOf { it.amount }),
                        advanceEntries = entries,
                        amountPaid = newPaid,
                        remainingDue = newRem,
                        paymentStatus = if (newRem <= 0.01) "paid" else "partial",
                    )
                }
            }
            cur.copy(invoices = updatedInvoices, stats = computeDashboardStatsShared(updatedInvoices, cur.quotations))
        }
        _feedbackMessage.value = "Advance recorded (Demo Mode)"
        onRecorded()
    }

    override fun deleteInvoice(invoice: Invoice) {
        _uiState.update { cur ->
            val updated = cur.invoices.filterNot { it.id == invoice.id }
            cur.copy(
                invoices = updated,
                invoiceItems = cur.invoiceItems.filterNot { it.invoiceId == invoice.id },
                stats = computeDashboardStatsShared(updated, cur.quotations),
            )
        }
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
    ) {
        val quoId = existing?.id ?: nextId("demo_quo")
        val quoNo = existing?.quotationNumber ?: "QUO-${PakistanTime.extractYearKey(quotationDate)}-${(quoCounter++).toString().padStart(4, '0')}"
        val subtotal = CurrencyFormatter.round2(items.sumOf { it.lineAmount })
        val grandTotal = CurrencyFormatter.round2((subtotal - discount + taxAmount).coerceAtLeast(0.0))
        val savedQ = Quotation(
            id = quoId,
            userId = "demo_guest",
            quotationNumber = quoNo,
            customerId = customer.id,
            customerName = customer.customerName,
            customerCompany = customer.companyName,
            customerAddress = customer.address,
            customerPhone = customer.mobileNumber,
            customerEmail = customer.email,
            customerNtn = customer.ntn,
            quotationDate = quotationDate,
            validUntil = validUntil,
            subtotal = subtotal,
            discount = discount,
            taxAmount = taxAmount,
            grandTotal = grandTotal,
            status = status,
            termsAndConditions = termsAndConditions,
            notes = notes,
            monthKey = PakistanTime.extractMonthKey(quotationDate),
            yearKey = PakistanTime.extractYearKey(quotationDate),
        )
        val lineEntities = items.mapIndexed { idx, d ->
            QuotationItem(
                id = nextId("demo_qi"),
                userId = "demo_guest",
                quotationId = quoId,
                catalogItemId = d.catalogItemId,
                itemName = d.itemName,
                description = d.description,
                unit = d.unit,
                unitPrice = d.unitPrice,
                quantity = d.quantity,
                lineAmount = d.lineAmount,
                sortOrder = idx.toLong(),
            )
        }
        _uiState.update { cur ->
            val updatedQs = (listOf(savedQ) + cur.quotations.filterNot { it.id == quoId })
            val updatedItems = cur.quotationItems.filterNot { it.quotationId == quoId } + lineEntities
            cur.copy(quotations = updatedQs, quotationItems = updatedItems, stats = computeDashboardStatsShared(cur.invoices, updatedQs))
        }
        _feedbackMessage.value = "Quotation $quoNo saved"
        onSaved(quoId)
    }

    override fun updateQuotationStatus(quotation: Quotation, status: String) {
        _uiState.update { cur ->
            val updated = cur.quotations.map { if (it.id == quotation.id) it.copy(status = status) else it }
            cur.copy(quotations = updated, stats = computeDashboardStatsShared(cur.invoices, updated))
        }
        _feedbackMessage.value = "Quotation marked as ${status.uppercase()}"
    }

    override fun deleteQuotation(quotation: Quotation) {
        _uiState.update { cur ->
            val updated = cur.quotations.filterNot { it.id == quotation.id }
            cur.copy(
                quotations = updated,
                quotationItems = cur.quotationItems.filterNot { it.quotationId == quotation.id },
                stats = computeDashboardStatsShared(cur.invoices, updated),
            )
        }
        _feedbackMessage.value = "Quotation deleted"
    }

    override fun convertQuotationToInvoice(quotation: Quotation, onConverted: (String) -> Unit) {
        val cur = _uiState.value
        val customer = cur.customers.firstOrNull { it.id == quotation.customerId }
            ?: Customer(
                id = quotation.customerId,
                customerName = quotation.customerName,
                companyName = quotation.customerCompany,
                address = quotation.customerAddress,
                mobileNumber = quotation.customerPhone,
                email = quotation.customerEmail,
                ntn = quotation.customerNtn,
            )
        val drafts = cur.quotationItems.filter { it.quotationId == quotation.id }.map { qi ->
            LineItemDraft(
                localKey = nextId("draft"),
                catalogItemId = qi.catalogItemId,
                itemName = qi.itemName,
                description = qi.description,
                unit = qi.unit,
                unitPrice = qi.unitPrice,
                quantity = qi.quantity,
            )
        }
        createInvoice(
            customer = customer,
            issueDate = PakistanTime.todayIso(),
            dueDate = PakistanTime.addDaysIso(15),
            items = drafts,
            discount = quotation.discount,
            taxAmount = quotation.taxAmount,
            advanceEntries = emptyList(),
            paymentMethod = "Bank Transfer",
            notes = quotation.notes,
        ) { newInvId ->
            updateQuotationStatus(quotation, "converted")
            onConverted(newInvId)
        }
    }

    override fun recordPayment(
        invoiceId: String,
        amount: Double,
        paymentMethod: String,
        paymentDate: String,
        referenceNo: String,
        notes: String,
        onRecorded: (String) -> Unit,
    ) {
        if (amount <= 0.0) return
        val payId = nextId("demo_pay")
        val rcpId = nextId("demo_rcp")
        val rcpNo = "RCP-${PakistanTime.extractYearKey(paymentDate)}-${(rcpCounter++).toString().padStart(4, '0')}"

        _uiState.update { cur ->
            val targetInv = cur.invoices.firstOrNull { it.id == invoiceId } ?: return@update cur
            val newPaid = CurrencyFormatter.round2(targetInv.amountPaid + amount)
            val newRem = CurrencyFormatter.round2((targetInv.totalAmount - newPaid).coerceAtLeast(0.0))
            val updatedInvoices = cur.invoices.map { inv ->
                if (inv.id != invoiceId) inv else inv.copy(
                    amountPaid = newPaid,
                    remainingDue = newRem,
                    paymentStatus = if (newRem <= 0.01) "paid" else "partial",
                    paymentMethod = paymentMethod,
                )
            }
            val newPay = Payment(
                id = payId,
                userId = "demo_guest",
                invoiceId = targetInv.id,
                invoiceNumber = targetInv.invoiceNumber,
                customerId = targetInv.customerId,
                customerName = targetInv.customerName,
                amount = amount,
                paymentMethod = paymentMethod,
                paymentDate = paymentDate,
                referenceNo = referenceNo,
                notes = notes,
                receiptId = rcpId,
                receiptNumber = rcpNo,
            )
            val newRcp = PaymentReceipt(
                id = rcpId,
                userId = "demo_guest",
                receiptNumber = rcpNo,
                paymentId = payId,
                invoiceId = targetInv.id,
                invoiceNumber = targetInv.invoiceNumber,
                customerId = targetInv.customerId,
                customerName = targetInv.customerName,
                amountPaid = amount,
                remainingBalance = newRem,
                paymentMethod = paymentMethod,
                paymentDate = paymentDate,
                referenceNo = referenceNo,
            )
            cur.copy(
                invoices = updatedInvoices,
                payments = listOf(newPay) + cur.payments,
                receipts = listOf(newRcp) + cur.receipts,
                stats = computeDashboardStatsShared(updatedInvoices, cur.quotations),
            )
        }
        _feedbackMessage.value = "Payment recorded & receipt $rcpNo generated"
        onRecorded(rcpId)
    }

    override fun saveRole(role: TeamRole) {
        val id = role.id.ifBlank { nextId("demo_role") }
        val saved = role.copy(id = id, userId = "demo_guest")
        _uiState.update { cur ->
            cur.copy(roles = cur.roles.filterNot { it.id == id } + saved)
        }
        _feedbackMessage.value = "Role saved (Demo Mode)"
    }

    override fun deleteRole(role: TeamRole) {
        _uiState.update { cur -> cur.copy(roles = cur.roles.filterNot { it.id == role.id }) }
        _feedbackMessage.value = "Role removed"
    }

    override fun exportBackup(onReady: (String) -> Unit) {
        val st = _uiState.value
        val obj = JSONObject()
        obj.put("mode", "demo_local_export")
        obj.put("exportedAt", PakistanTime.nowReadable())
        obj.put("invoiceCount", st.invoices.size)
        obj.put("customerCount", st.customers.size)
        onReady(obj.toString(2))
        _feedbackMessage.value = "Demo JSON snapshot exported"
    }

    override fun restoreBackup(jsonStr: String) {
        _feedbackMessage.value = "Demo workspace snapshot validated (${jsonStr.length} bytes)"
    }

    override fun updateCloudBackupConfig(
        autoDailyEnabled: Boolean,
        frequency: String,
        retentionDays: Long,
    ) {
        _uiState.update { cur ->
            cur.copy(
                companySettings = cur.companySettings.copy(
                    autoDailyBackupEnabled = autoDailyEnabled,
                    backupFrequency = frequency,
                    backupRetentionDays = retentionDays,
                )
            )
        }
        _feedbackMessage.value = "Cloud backup schedule updated (sign in with Google to sync to Firestore)"
    }

    override fun triggerCloudBackup(backupType: String) {
        val cur = _uiState.value
        val snap = CloudBackupRecord(
            id = nextId("demo_bkp"),
            userId = "demo_guest",
            backupDate = PakistanTime.todayIso(),
            backupTimeLabel = PakistanTime.nowReadable(),
            backupType = backupType,
            recordCount = (cur.invoices.size + cur.customers.size + cur.quotations.size + cur.items.size).toLong(),
            invoiceCount = cur.invoices.size.toLong(),
            quotationCount = cur.quotations.size.toLong(),
            customerCount = cur.customers.size.toLong(),
            payloadJson = "{}",
        )
        _uiState.update {
            it.copy(
                cloudBackups = listOf(snap) + it.cloudBackups,
                companySettings = it.companySettings.copy(lastBackupAt = PakistanTime.nowReadable()),
            )
        }
        _feedbackMessage.value = "Demo snapshot created locally — sign in with Google to sync to Cloud Firestore"
    }

    override fun deleteCloudBackup(backup: CloudBackupRecord) {
        _uiState.update { cur -> cur.copy(cloudBackups = cur.cloudBackups.filterNot { it.id == backup.id }) }
        _feedbackMessage.value = "Backup snapshot removed"
    }

    override fun restoreCloudBackup(backup: CloudBackupRecord) {
        _feedbackMessage.value = "Simulated restore from ${backup.backupDate} (Demo Mode)"
    }

    override fun saveReminderSettings(
        enabled: Boolean,
        daysBefore: Long,
        daysAfter: Long,
        emailEnabled: Boolean,
        whatsappEnabled: Boolean,
        emailTemplate: String,
        whatsappTemplate: String,
    ) {
        _uiState.update { cur ->
            cur.copy(
                companySettings = cur.companySettings.copy(
                    remindersEnabled = enabled,
                    reminderDaysBefore = daysBefore.coerceIn(0L, 60L),
                    reminderDaysAfter = daysAfter.coerceIn(0L, 90L),
                    reminderEmailEnabled = emailEnabled,
                    reminderWhatsappEnabled = whatsappEnabled,
                    reminderEmailTemplate = emailTemplate.trim(),
                    reminderWhatsappTemplate = whatsappTemplate.trim(),
                )
            )
        }
        _feedbackMessage.value = if (enabled) "Reminder rules updated (Demo Mode)" else "Reminders paused (Demo Mode)"
    }

    override fun recordReminderLog(log: PaymentReminderLog) {
        val saved = log.copy(
            id = log.id.ifBlank { nextId("demo_rem") },
            userId = "demo_guest",
            reminderDate = log.reminderDate.ifBlank { PakistanTime.todayIso() },
        )
        _uiState.update { cur ->
            cur.copy(paymentReminders = listOf(saved) + cur.paymentReminders)
        }
        _feedbackMessage.value = "Reminder logged (${log.channel.uppercase()} — Demo Mode)"
    }

    override fun deleteReminderLog(logId: String) {
        _uiState.update { cur ->
            cur.copy(paymentReminders = cur.paymentReminders.filterNot { it.id == logId })
        }
        _feedbackMessage.value = "Reminder log removed"
    }
}
