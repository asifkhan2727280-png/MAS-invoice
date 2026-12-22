package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val preferredLanguage: String = "en",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class TeamRole(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memberName: String = "",
    val email: String = "",
    val mobileNumber: String = "",
    val roleName: String = "Staff", // Owner, Accountant, Manager, Staff
    val canManageInvoices: Boolean = true,
    val canManageQuotations: Boolean = true,
    val canManagePayments: Boolean = false,
    val canManageCustomers: Boolean = true,
    val canManageItems: Boolean = true,
    val canViewReports: Boolean = false,
    val canManageSettings: Boolean = false,
    val isActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class PaymentQrEntry(
    val id: String = "",
    val providerName: String = "",
    val accountTitle: String = "",
    val accountNumber: String = "",
    val qrImageBase64: String = "",
    val isActive: Boolean = true,
)

@IgnoreExtraProperties
data class CompanySettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val companyName: String = "MAS Engineering",
    val officeAddress: String = "Plot 14, Industrial Estate, Lahore, Pakistan",
    val email: String = "info@masengineering.pk",
    val phone: String = "+92 300 0000000",
    val ntn: String = "0000000-0",
    val bankName: String = "Meezan Bank Limited",
    val branchName: String = "Industrial Area Branch, Lahore",
    val accountTitle: String = "MAS Engineering",
    val accountNumber: String = "00000000000000",
    val iban: String = "PK00MEZN0000000000000000",
    val upiId: String = "",
    val paymentQrEnabled: Boolean = true,
    val customQrCodes: List<PaymentQrEntry> = emptyList(),
    val defaultQrId: String = "meezan_builtin",
    val paymentInstructions: String = "Please make cheque/transfer payable to MAS Engineering and share payment advice on WhatsApp.",
    val authorizedPerson: String = "Authorized Signatory",
    val termsAndConditions: String = "1. Payment is due within the specified due date.\n2. Goods/services once delivered are subject to standard inspection terms.\n3. All amounts are in Pakistani Rupees (PKR).",
    val agreementStatement: String = "We confirm that the items and specifications listed above are accepted as per agreed terms.",
    val logoBase64: String = "",
    val signatureBase64: String = "",
    val stampBase64: String = "",
    val autoAttachStamp: Boolean = true,
    val titleFontFamily: String = "SansSerif",
    val titleFontSize: Double = 22.0,
    val titleFontWeight: String = "Bold",
    val titleColorHex: String = "#0F2942",
    val titleBannerBase64: String = "",
    val invoiceLayoutStyle: String = "MODERN_MINIMALIST",
    val invoicePrimaryColorHex: String = "#0F2942",
    val invoiceSecondaryColorHex: String = "#334155",
    val invoiceAccentColorHex: String = "#0284C7",
    val invoiceBgTintHex: String = "#FFFFFF",
    val watermarkEnabled: Boolean = true,
    val autoDailyBackupEnabled: Boolean = true,
    val backupFrequency: String = "Daily (Auto Sync)",
    val backupRetentionDays: Long = 30L,
    val lastAutoBackupDate: String = "",
    val lastBackupAt: String = "",
    val remindersEnabled: Boolean = true,
    val reminderDaysBefore: Long = 3L,
    val reminderDaysAfter: Long = 3L,
    val reminderEmailEnabled: Boolean = true,
    val reminderWhatsappEnabled: Boolean = true,
    val reminderEmailTemplate: String = "Dear {customer},\n\nThis is a friendly reminder regarding Invoice {invoice} for {amount}, due on {dueDate} ({status}).\n\nPlease arrange payment at your earliest convenience. Thank you!\n\nRegards,\n{company}",
    val reminderWhatsappTemplate: String = "Assalam-o-Alaikum {customer}, reminder from {company}: Invoice {invoice} ({amount}) is {status} (Due: {dueDate}). Please share payment confirmation once sent. Thank you!",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class CloudBackupRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val backupDate: String = "",
    val backupTimeLabel: String = "",
    val backupType: String = "auto_daily", // auto_daily, manual_cloud
    val recordCount: Long = 0L,
    val invoiceCount: Long = 0L,
    val quotationCount: Long = 0L,
    val customerCount: Long = 0L,
    val payloadJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class DatedAmountEntry(
    val amount: Double = 0.0,
    val date: String = "",
    val method: String = "",
    val note: String = "",
)

@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerCode: String = "",
    val customerName: String = "",
    val companyName: String = "",
    val contactPerson: String = "",
    val mobileNumber: String = "",
    val whatsappNumber: String = "",
    val email: String = "",
    val address: String = "",
    val ntn: String = "",
    val recurring: Boolean = true,
    val previousBalance: Double = 0.0,
    val totalInvoices: Long = 0L,
    val totalPayments: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class CatalogItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemCode: String = "",
    val itemName: String = "",
    val description: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val unit: String = "pcs",
    val purchasePrice: Double = 0.0,
    val salePrice: Double = 0.0,
    val taxPercentage: Double = 0.0,
    val isActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val invoiceNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerCompany: String = "",
    val customerAddress: String = "",
    val customerPhone: String = "",
    val customerEmail: String = "",
    val customerNtn: String = "",
    val issueDate: String = "",
    val dueDate: String = "",
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val netAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val advancePayment: Double = 0.0,
    val advanceEntries: List<DatedAmountEntry> = emptyList(),
    val previousBalance: Double = 0.0,
    val amountPaid: Double = 0.0,
    val remainingDue: Double = 0.0,
    val paymentMethod: String = "Bank Transfer",
    val paymentStatus: String = "unpaid", // paid, partial, unpaid, overdue
    val notes: String = "",
    val sourceQuotationId: String = "",
    val signatureBase64: String = "",
    val signedBy: String = "",
    val signedAt: String = "",
    val stampBase64: String = "",
    val paymentProofBase64: String = "",
    val transactionId: String = "",
    val paymentProofProvider: String = "",
    val monthKey: String = "",
    val yearKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class InvoiceItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val invoiceId: String = "",
    val catalogItemId: String = "",
    val itemName: String = "",
    val description: String = "",
    val unit: String = "pcs",
    val unitPrice: Double = 0.0,
    val quantity: Double = 1.0,
    val lineAmount: Double = 0.0,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class Quotation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val quotationNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerCompany: String = "",
    val customerAddress: String = "",
    val customerPhone: String = "",
    val customerEmail: String = "",
    val customerNtn: String = "",
    val quotationDate: String = "",
    val validUntil: String = "",
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val status: String = "draft", // draft, sent, pending, accepted, rejected, converted
    val termsAndConditions: String = "",
    val notes: String = "",
    val convertedInvoiceId: String = "",
    val monthKey: String = "",
    val yearKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class QuotationItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val quotationId: String = "",
    val catalogItemId: String = "",
    val itemName: String = "",
    val description: String = "",
    val unit: String = "pcs",
    val unitPrice: Double = 0.0,
    val quantity: Double = 1.0,
    val lineAmount: Double = 0.0,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class Payment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val invoiceId: String = "",
    val invoiceNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val amount: Double = 0.0,
    val paymentMethod: String = "Cash", // Cash, Bank Transfer, Cheque, Online Payment, Other
    val paymentDate: String = "",
    val referenceNo: String = "",
    val notes: String = "",
    val receiptId: String = "",
    val receiptNumber: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class PaymentReceipt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val receiptNumber: String = "",
    val paymentId: String = "",
    val invoiceId: String = "",
    val invoiceNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val amountPaid: Double = 0.0,
    val remainingBalance: Double = 0.0,
    val paymentMethod: String = "Cash",
    val paymentDate: String = "",
    val referenceNo: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class CustomerLedgerEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val entryType: String = "invoice", // invoice, payment, opening_balance, adjustment
    val referenceId: String = "",
    val referenceNumber: String = "",
    val description: String = "",
    val debitAmount: Double = 0.0,
    val creditAmount: Double = 0.0,
    val runningBalance: Double = 0.0,
    val entryDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class DocumentSequence(
    @DocumentId val id: String = "",
    val userId: String = "",
    val docType: String = "invoice", // invoice, quotation, receipt, customer, item
    val prefix: String = "INV",
    val nextNumber: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actorEmail: String = "",
    val actorRole: String = "Owner",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val summary: String = "",
    val timestampStr: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@IgnoreExtraProperties
data class PaymentReminderLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val invoiceId: String = "",
    val invoiceNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val channel: String = "whatsapp", // email, whatsapp, local_alert
    val triggerStage: String = "before_due", // before_due, on_due, overdue
    val daysOffset: Long = 0L,
    val recipient: String = "",
    val messagePreview: String = "",
    val status: String = "sent", // sent, dismissed
    val reminderDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class LineItemDraft(
    val localKey: String,
    val catalogItemId: String = "",
    val itemName: String = "",
    val description: String = "",
    val unit: String = "pcs",
    val unitPrice: Double = 0.0,
    val quantity: Double = 1.0,
) {
    val lineAmount: Double get() = (unitPrice * quantity).coerceAtLeast(0.0)
}

data class MonthlyStat(
    val monthKey: String,
    val totalSales: Double,
    val totalReceived: Double,
    val invoiceCount: Int,
)

data class DashboardStats(
    val totalInvoices: Int = 0,
    val totalQuotations: Int = 0,
    val totalSales: Double = 0.0,
    val totalReceived: Double = 0.0,
    val totalOutstanding: Double = 0.0,
    val paidInvoices: Int = 0,
    val partialInvoices: Int = 0,
    val unpaidInvoices: Int = 0,
    val overdueInvoices: Int = 0,
    val acceptedQuotations: Int = 0,
    val pendingQuotations: Int = 0,
    val rejectedQuotations: Int = 0,
    val monthlyStats: List<MonthlyStat> = emptyList(),
)
