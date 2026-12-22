package com.example.ui.viewmodel

import com.example.data.model.CatalogItem
import com.example.data.model.Category
import com.example.data.model.CloudBackupRecord
import com.example.data.model.CompanySettings
import com.example.data.model.Customer
import com.example.data.model.DatedAmountEntry
import com.example.data.model.Invoice
import com.example.data.model.LineItemDraft
import com.example.data.model.PaymentReminderLog
import com.example.data.model.Quotation
import com.example.data.model.TeamRole
import kotlinx.coroutines.flow.StateFlow

interface MasSessionActions {
    val uiState: StateFlow<MasWorkspaceData>
    val isBusy: StateFlow<Boolean>
    val feedbackMessage: StateFlow<String?>

    fun clearFeedback()
    fun showMessage(msg: String)
    fun toggleLanguage()
    fun switchActiveRolePreview(roleId: String)

    fun saveCompanySettings(settings: CompanySettings)
    fun saveCustomer(customer: Customer, onDone: (String) -> Unit = {})
    fun deleteCustomer(customer: Customer)
    fun saveCategory(category: Category)
    fun deleteCategory(categoryId: String)
    fun saveCatalogItem(item: CatalogItem)
    fun deleteCatalogItem(item: CatalogItem)

    fun createInvoice(
        customer: Customer,
        issueDate: String,
        dueDate: String,
        items: List<LineItemDraft>,
        discount: Double,
        taxAmount: Double,
        advanceEntries: List<DatedAmountEntry>,
        paymentMethod: String,
        notes: String,
        signatureBase64: String = "",
        signedBy: String = "",
        signedAt: String = "",
        stampBase64: String = "",
        paymentProofBase64: String = "",
        transactionId: String = "",
        paymentProofProvider: String = "",
        onCreated: (String) -> Unit,
    )

    fun updateInvoiceSignature(
        invoiceId: String,
        signatureBase64: String,
        signedBy: String,
        signedAt: String,
    )

    fun updateInvoiceStamp(
        invoiceId: String,
        stampBase64: String,
    )

    fun updateInvoicePaymentProof(
        invoiceId: String,
        paymentProofBase64: String,
        transactionId: String,
        paymentProofProvider: String,
    )

    fun recordAdvance(
        invoiceId: String,
        amount: Double,
        advanceDate: String,
        method: String,
        note: String,
        onRecorded: () -> Unit = {},
    )

    fun deleteInvoice(invoice: Invoice)

    fun saveQuotation(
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
    )

    fun updateQuotationStatus(quotation: Quotation, status: String)
    fun deleteQuotation(quotation: Quotation)
    fun convertQuotationToInvoice(quotation: Quotation, onConverted: (String) -> Unit)

    fun recordPayment(
        invoiceId: String,
        amount: Double,
        paymentMethod: String,
        paymentDate: String,
        referenceNo: String,
        notes: String,
        onRecorded: (String) -> Unit = {},
    )

    fun saveRole(role: TeamRole)
    fun deleteRole(role: TeamRole)

    fun exportBackup(onReady: (String) -> Unit)
    fun restoreBackup(jsonStr: String)

    fun updateCloudBackupConfig(
        autoDailyEnabled: Boolean,
        frequency: String,
        retentionDays: Long,
    )

    fun triggerCloudBackup(backupType: String = "manual_cloud")
    fun deleteCloudBackup(backup: CloudBackupRecord)
    fun restoreCloudBackup(backup: CloudBackupRecord)

    fun saveReminderSettings(
        enabled: Boolean,
        daysBefore: Long,
        daysAfter: Long,
        emailEnabled: Boolean,
        whatsappEnabled: Boolean,
        emailTemplate: String,
        whatsappTemplate: String,
    )

    fun recordReminderLog(log: PaymentReminderLog)
    fun deleteReminderLog(logId: String)
}
