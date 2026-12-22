package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.FilterChip
import androidx.compose.ui.graphics.asImageBitmap
import com.example.R
import com.example.data.model.CompanySettings
import com.example.data.model.Customer
import com.example.data.model.DatedAmountEntry
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.Payment
import com.example.data.model.PaymentReceipt
import com.example.data.model.Quotation
import com.example.data.model.QuotationItem
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyPrimary
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import com.example.util.DocumentBillingUtils
import com.example.util.DocumentThemeUtils
import com.example.util.ImageEncodingUtils
import com.example.util.InvoiceLayoutStyle
import com.example.util.PakistanTime
import com.example.util.PaymentQrGenerator
import com.example.util.PaymentQrMode
import com.example.util.PdfGenerator

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InvoiceDocumentPreviewSheet(
    invoice: Invoice,
    items: List<InvoiceItem>,
    payments: List<Payment>,
    company: CompanySettings,
    strings: AppStrings,
    canManagePayments: Boolean,
    onRecordPayment: () -> Unit,
    onRecordAdvance: (amount: Double, date: String, method: String, note: String) -> Unit,
    onDismiss: () -> Unit,
    canManageSettings: Boolean = false,
    onSaveCompanyTheme: (CompanySettings) -> Unit = {},
    customers: List<Customer> = emptyList(),
    onSaveInvoiceSignature: ((base64: String, signer: String, timestamp: String) -> Unit)? = null,
    onSaveInvoiceStamp: ((base64: String) -> Unit)? = null,
    onSaveInvoicePaymentProof: ((base64: String, tid: String, provider: String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAddAdvanceDialog by remember { mutableStateOf(false) }
    var showEmailDraftDialog by remember { mutableStateOf(false) }
    var showQrPayDialog by remember { mutableStateOf(false) }
    var showSignDialog by remember { mutableStateOf(false) }
    var showProofDialog by remember { mutableStateOf(false) }
    var showZoomProofDialog by remember { mutableStateOf(false) }
    var pendingRawStamp by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var liveCompany by remember(company) { mutableStateOf(company) }

    val stampPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            ImageEncodingUtils.decodeScaledBitmapFromUri(context, uri, 380)?.let { pendingRawStamp = it }
        }
    }

    val resolvedClientEmail = remember(invoice, customers) {
        invoice.customerEmail.ifBlank {
            customers.firstOrNull { it.id == invoice.customerId }?.email.orEmpty()
        }
    }
    val qrPayload = remember(liveCompany, invoice) {
        if (liveCompany.paymentQrEnabled && invoice.remainingDue > 0.01) {
            PaymentQrGenerator.buildPaymentPayload(liveCompany, invoice)
        } else {
            null
        }
    }
    val qrModeLabel = remember(liveCompany) {
        PaymentQrGenerator.resolveDefaultQrOption(liveCompany).label
    }

    val invoicePayments = remember(payments, invoice.id) {
        payments.filter { it.invoiceId == invoice.id && it.amount > 0.001 }
            .sortedBy { it.paymentDate }
    }
    val advanceEntries = remember(invoice) { DocumentBillingUtils.resolveAdvanceEntries(invoice) }
    val paidEntries = remember(invoicePayments) {
        invoicePayments.map { p ->
            val detail = listOfNotNull(
                p.paymentMethod.takeIf { it.isNotBlank() },
                p.referenceNo.takeIf { it.isNotBlank() },
                p.receiptNumber.takeIf { it.isNotBlank() },
            ).joinToString(" • ")
            DatedAmountEntry(
                amount = p.amount,
                date = p.paymentDate,
                method = p.paymentMethod,
                note = detail,
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${strings.preview}: ${invoice.invoiceNumber}",
                    style = MaterialTheme.typography.titleMedium,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close preview")
                }
            }

            // Action Buttons (Never included in PDF)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        val file = PdfGenerator.generateInvoicePdf(context, liveCompany, invoice, items, invoicePayments)
                        PdfGenerator.openOrSharePdf(context, file, "Save or Share ${invoice.invoiceNumber}")
                    },
                    modifier = Modifier.testTag("download_invoice_pdf_btn"),
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.downloadPdf)
                }
                OutlinedButton(
                    onClick = {
                        val file = PdfGenerator.generateInvoicePdf(context, liveCompany, invoice, items, invoicePayments)
                        PdfGenerator.printPdf(context, file, invoice.invoiceNumber)
                    },
                    modifier = Modifier.testTag("print_invoice_btn"),
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.printDoc)
                }
                OutlinedButton(
                    onClick = {
                        val file = PdfGenerator.generateInvoicePdf(context, liveCompany, invoice, items, invoicePayments)
                        PdfGenerator.sharePdfViaWhatsApp(
                            context,
                            file,
                            invoice.customerPhone,
                            "Dear ${invoice.customerName}, please find Invoice ${invoice.invoiceNumber} from ${liveCompany.companyName}. Remaining Due: ${CurrencyFormatter.pkr(invoice.remainingDue)}",
                        )
                    },
                    modifier = Modifier.testTag("whatsapp_invoice_btn"),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.shareWhatsapp)
                }
                OutlinedButton(
                    onClick = { showEmailDraftDialog = true },
                    modifier = Modifier.testTag("auto_draft_email_btn"),
                ) {
                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Auto-Draft Email")
                }
                if (liveCompany.paymentQrEnabled) {
                    OutlinedButton(
                        onClick = { showQrPayDialog = true },
                        modifier = Modifier.testTag("invoice_qr_pay_btn"),
                    ) {
                        Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("QR Pay")
                    }
                }
                if (onSaveInvoiceSignature != null) {
                    OutlinedButton(
                        onClick = { showSignDialog = true },
                        modifier = Modifier.testTag("preview_sign_invoice_btn"),
                    ) {
                        Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (invoice.signatureBase64.isNotBlank()) "Re-Sign" else "Sign")
                    }
                }
                if (onSaveInvoiceStamp != null) {
                    OutlinedButton(
                        onClick = {
                            stampPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.testTag("preview_stamp_invoice_btn"),
                    ) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (invoice.stampBase64.isNotBlank() || (liveCompany.autoAttachStamp && liveCompany.stampBase64.isNotBlank())) "Change Stamp" else "Add Stamp")
                    }
                }
                if (onSaveInvoicePaymentProof != null) {
                    OutlinedButton(
                        onClick = { showProofDialog = true },
                        modifier = Modifier.testTag("preview_payment_proof_btn"),
                    ) {
                        Icon(
                            imageVector = if (invoice.paymentProofBase64.isNotBlank()) Icons.Default.ReceiptLong else Icons.Default.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (invoice.paymentProofBase64.isNotBlank() || invoice.transactionId.isNotBlank()) "Edit Proof / TID" else "Attach Proof / TID")
                    }
                }
                if (canManagePayments && invoice.remainingDue > 0.01) {
                    OutlinedButton(
                        onClick = { showAddAdvanceDialog = true },
                        modifier = Modifier.testTag("preview_add_advance_btn"),
                    ) {
                        Icon(Icons.Default.AddCard, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Advance")
                    }
                    Button(
                        onClick = onRecordPayment,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid, contentColor = Color.White),
                        modifier = Modifier.testTag("preview_record_payment_btn"),
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.recordPayment)
                    }
                }
            }

            QuickDocumentThemeBar(
                liveCompany = liveCompany,
                savedCompany = company,
                canSaveDefault = canManageSettings,
                onLiveUpdate = { liveCompany = it },
                onSaveDefault = onSaveCompanyTheme,
            )

            // Customizable A4 Paper Card with Dynamic Layout Style, Palette & Watermark
            ExactDocumentPaperCard(
                docTitle = "INVOICE",
                docNumberLabel = "INVOICE NUMBER",
                docNumber = invoice.invoiceNumber,
                dateLabel1 = "ISSUE DATE",
                date1 = PakistanTime.formatDisplayDate(invoice.issueDate),
                dateLabel2 = "DUE DATE",
                date2 = PakistanTime.formatDisplayDate(invoice.dueDate),
                statusText = invoice.paymentStatus,
                company = liveCompany,
                customerName = invoice.customerName,
                customerCompany = invoice.customerCompany,
                customerAddress = invoice.customerAddress,
                customerPhone = invoice.customerPhone,
                customerEmail = invoice.customerEmail,
                customerNtn = invoice.customerNtn,
                rows = items.sortedBy { it.sortOrder }.map {
                    DocLineUi(it.itemName, it.description, it.unit, it.unitPrice, it.quantity, it.lineAmount)
                },
                summaryPairs = DocumentBillingUtils.buildInvoiceSummaryRows(invoice),
                advanceEntries = advanceEntries,
                paidEntries = paidEntries,
                showDatedPaymentBoxes = true,
                termsText = liveCompany.termsAndConditions,
                notesText = invoice.notes,
                signatureDate = invoice.signedAt.ifBlank { PakistanTime.formatDisplayDate(invoice.issueDate) },
                paymentQrPayload = qrPayload,
                paymentQrModeLabel = qrModeLabel,
                signatureOverrideBase64 = invoice.signatureBase64,
                signedByOverride = invoice.signedBy,
                stampOverrideBase64 = invoice.stampBase64,
                paymentProofBase64 = invoice.paymentProofBase64,
                transactionId = invoice.transactionId,
                paymentProofProvider = invoice.paymentProofProvider,
                onZoomProof = { if (invoice.paymentProofBase64.isNotBlank()) showZoomProofDialog = true },
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAddAdvanceDialog) {
        AddDatedAdvanceDialog(
            maxRecommended = invoice.remainingDue,
            onSave = { amount, date, method, note ->
                showAddAdvanceDialog = false
                onRecordAdvance(amount, date, method, note)
            },
            onDismiss = { showAddAdvanceDialog = false },
        )
    }

    if (showEmailDraftDialog) {
        val defaultSubject = "Invoice ${invoice.invoiceNumber} - ${liveCompany.companyName} (${CurrencyFormatter.pkr(invoice.remainingDue)} Due)"
        val defaultBody = buildString {
            appendLine("Dear ${invoice.customerName},")
            appendLine()
            appendLine("Please find attached Invoice ${invoice.invoiceNumber} issued by ${liveCompany.companyName} on ${PakistanTime.formatDisplayDate(invoice.issueDate)}.")
            appendLine()
            appendLine("Invoice Summary:")
            appendLine("• Invoice Number: ${invoice.invoiceNumber}")
            appendLine("• Due Date: ${PakistanTime.formatDisplayDate(invoice.dueDate)}")
            appendLine("• Net Amount: ${CurrencyFormatter.pkr(invoice.netAmount)}")
            appendLine("• Amount Paid: ${CurrencyFormatter.pkr(invoice.amountPaid)}")
            appendLine("• Remaining Balance Due: ${CurrencyFormatter.pkr(invoice.remainingDue)}")
            appendLine()
            appendLine("Bank Transfer Details:")
            appendLine("${liveCompany.bankName} — ${liveCompany.accountTitle} (IBAN: ${liveCompany.iban})")
            if (liveCompany.upiId.isNotBlank()) {
                appendLine("Quick Pay ID / UPI: ${liveCompany.upiId}")
            }
            appendLine()
            appendLine("Thank you for your business.")
            appendLine("Regards,")
            append(liveCompany.authorizedPerson.ifBlank { liveCompany.companyName })
        }
        AutoEmailDraftDialog(
            documentLabel = "${invoice.invoiceNumber}.pdf",
            initialTo = resolvedClientEmail,
            initialSubject = defaultSubject,
            initialBody = defaultBody,
            onSend = { toEmail, subject, body ->
                showEmailDraftDialog = false
                val file = PdfGenerator.generateInvoicePdf(context, liveCompany, invoice, items, invoicePayments)
                PdfGenerator.sharePdfViaEmail(context, file, toEmail, subject, body)
            },
            onDismiss = { showEmailDraftDialog = false },
        )
    }

    if (showQrPayDialog) {
        PaymentQrDialog(
            company = liveCompany,
            invoice = invoice,
            onDismiss = { showQrPayDialog = false },
        )
    }

    if (showSignDialog && onSaveInvoiceSignature != null) {
        SignatureCaptureDialog(
            initialSignerName = invoice.signedBy.ifBlank { liveCompany.authorizedPerson.ifBlank { "Authorized Signatory" } },
            savedCompanySignature = liveCompany.signatureBase64,
            saveAsDefaultEnabled = canManageSettings,
            onSave = { b64, signer, ts ->
                showSignDialog = false
                onSaveInvoiceSignature(b64, signer, ts)
            },
            onSaveWithDefault = { b64, signer, ts, makeDefault ->
                showSignDialog = false
                onSaveInvoiceSignature(b64, signer, ts)
                if (makeDefault && canManageSettings) {
                    val updatedCompany = liveCompany.copy(
                        signatureBase64 = b64,
                        authorizedPerson = signer,
                    )
                    liveCompany = updatedCompany
                    onSaveCompanyTheme(updatedCompany)
                }
            },
            onDismiss = { showSignDialog = false },
        )
    }

    if (showProofDialog && onSaveInvoicePaymentProof != null) {
        PaymentProofDialog(
            initialProofBase64 = invoice.paymentProofBase64,
            initialTransactionId = invoice.transactionId,
            initialProvider = invoice.paymentProofProvider,
            onSave = { b64, tid, prov ->
                showProofDialog = false
                onSaveInvoicePaymentProof(b64, tid, prov)
            },
            onDismiss = { showProofDialog = false },
        )
    }

    if (showZoomProofDialog && invoice.paymentProofBase64.isNotBlank()) {
        PaymentProofZoomDialog(
            proofBase64 = invoice.paymentProofBase64,
            provider = invoice.paymentProofProvider,
            transactionId = invoice.transactionId,
            onDismiss = { showZoomProofDialog = false },
        )
    }

    pendingRawStamp?.let { raw ->
        StampCleanerDialog(
            sourceBitmap = raw,
            showSaveAsDefault = canManageSettings,
            onSave = { cleanedB64, makeDefault ->
                pendingRawStamp = null
                onSaveInvoiceStamp?.invoke(cleanedB64)
                if (makeDefault && canManageSettings) {
                    val updatedCompany = liveCompany.copy(stampBase64 = cleanedB64, autoAttachStamp = true)
                    liveCompany = updatedCompany
                    onSaveCompanyTheme(updatedCompany)
                }
            },
            onDismiss = { pendingRawStamp = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddDatedAdvanceDialog(
    maxRecommended: Double,
    onSave: (Double, String, String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var amountStr by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(PakistanTime.todayIso()) }
    var method by remember { mutableStateOf("Cash") }
    var methodExpanded by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Dated Advance Amount") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Remaining Due: ${CurrencyFormatter.pkr(maxRecommended)}",
                    style = MaterialTheme.typography.labelLarge,
                )
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Advance Amount (PKR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.testTag("add_advance_amount_input"),
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Advance Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.testTag("add_advance_date_input"),
                )
                ExposedDropdownMenuBox(
                    expanded = methodExpanded,
                    onExpandedChange = { methodExpanded = !methodExpanded },
                ) {
                    OutlinedTextField(
                        value = method,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Method") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = methodExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(expanded = methodExpanded, onDismissRequest = { methodExpanded = false }) {
                        listOf("Cash", "Bank Transfer", "Cheque", "Online Payment", "Other").forEach { m ->
                            DropdownMenuItem(text = { Text(m) }, onClick = { method = m; methodExpanded = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Details / Reference") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0) {
                        onSave(amt, date.ifBlank { PakistanTime.todayIso() }, method, note)
                    }
                },
                modifier = Modifier.testTag("confirm_add_advance_btn"),
            ) { Text("Save Advance") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuotationDocumentPreviewSheet(
    quotation: Quotation,
    items: List<QuotationItem>,
    company: CompanySettings,
    strings: AppStrings,
    canEdit: Boolean,
    onEdit: () -> Unit,
    onConvertToInvoice: () -> Unit,
    onUpdateStatus: (String) -> Unit,
    onDismiss: () -> Unit,
    canManageSettings: Boolean = false,
    onSaveCompanyTheme: (CompanySettings) -> Unit = {},
    customers: List<Customer> = emptyList(),
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var liveCompany by remember(company) { mutableStateOf(company) }
    var showEmailDraftDialog by remember { mutableStateOf(false) }
    val resolvedClientEmail = remember(quotation, customers) {
        quotation.customerEmail.ifBlank {
            customers.firstOrNull { it.id == quotation.customerId }?.email.orEmpty()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${strings.preview}: ${quotation.quotationNumber}",
                    style = MaterialTheme.typography.titleMedium,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close preview")
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        val file = PdfGenerator.generateQuotationPdf(context, liveCompany, quotation, items)
                        PdfGenerator.openOrSharePdf(context, file, "Save or Share ${quotation.quotationNumber}")
                    },
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.downloadPdf)
                }
                OutlinedButton(
                    onClick = {
                        val file = PdfGenerator.generateQuotationPdf(context, liveCompany, quotation, items)
                        PdfGenerator.printPdf(context, file, quotation.quotationNumber)
                    },
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.printDoc)
                }
                OutlinedButton(
                    onClick = {
                        val file = PdfGenerator.generateQuotationPdf(context, liveCompany, quotation, items)
                        PdfGenerator.sharePdfViaWhatsApp(
                            context,
                            file,
                            quotation.customerPhone,
                            "Dear ${quotation.customerName}, please review Quotation ${quotation.quotationNumber} from ${liveCompany.companyName}. Grand Total: ${CurrencyFormatter.pkr(quotation.grandTotal)}",
                        )
                    },
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.shareWhatsapp)
                }
                OutlinedButton(
                    onClick = { showEmailDraftDialog = true },
                    modifier = Modifier.testTag("auto_draft_quotation_email_btn"),
                ) {
                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Auto-Draft Email")
                }
                if (canEdit && quotation.status != "converted") {
                    OutlinedButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.edit)
                    }
                    Button(
                        onClick = onConvertToInvoice,
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary, contentColor = Color.White),
                        modifier = Modifier.testTag("convert_quotation_btn"),
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.convertToInvoice)
                    }
                }
            }

            if (canEdit && quotation.status != "converted") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onUpdateStatus("sent") }) { Text("Send") }
                    OutlinedButton(onClick = { onUpdateStatus("accepted") }) { Text("Accept") }
                    OutlinedButton(onClick = { onUpdateStatus("rejected") }) { Text("Reject") }
                }
            }

            QuickDocumentThemeBar(
                liveCompany = liveCompany,
                savedCompany = company,
                canSaveDefault = canManageSettings,
                onLiveUpdate = { liveCompany = it },
                onSaveDefault = onSaveCompanyTheme,
            )

            ExactDocumentPaperCard(
                docTitle = "QUOTATION",
                docNumberLabel = "QUOTATION NUMBER",
                docNumber = quotation.quotationNumber,
                dateLabel1 = "QUOTATION DATE",
                date1 = PakistanTime.formatDisplayDate(quotation.quotationDate),
                dateLabel2 = "VALID UNTIL",
                date2 = PakistanTime.formatDisplayDate(quotation.validUntil),
                statusText = quotation.status,
                company = liveCompany,
                customerName = quotation.customerName,
                customerCompany = quotation.customerCompany,
                customerAddress = quotation.customerAddress,
                customerPhone = quotation.customerPhone,
                customerEmail = quotation.customerEmail,
                customerNtn = quotation.customerNtn,
                rows = items.sortedBy { it.sortOrder }.map {
                    DocLineUi(it.itemName, it.description, it.unit, it.unitPrice, it.quantity, it.lineAmount)
                },
                summaryPairs = DocumentBillingUtils.buildQuotationSummaryRows(quotation),
                advanceEntries = emptyList(),
                paidEntries = emptyList(),
                showDatedPaymentBoxes = false,
                termsText = quotation.termsAndConditions.ifBlank { liveCompany.termsAndConditions },
                notesText = quotation.notes,
                signatureDate = PakistanTime.formatDisplayDate(quotation.quotationDate),
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showEmailDraftDialog) {
        AutoEmailDraftDialog(
            documentLabel = "${quotation.quotationNumber}.pdf",
            initialTo = resolvedClientEmail,
            initialSubject = "Quotation ${quotation.quotationNumber} - ${liveCompany.companyName}",
            initialBody = "Dear ${quotation.customerName},\n\nPlease find attached Quotation ${quotation.quotationNumber} dated ${PakistanTime.formatDisplayDate(quotation.quotationDate)}.\nGrand Total: ${CurrencyFormatter.pkr(quotation.grandTotal)}\nValid Until: ${PakistanTime.formatDisplayDate(quotation.validUntil)}\n\nRegards,\n${liveCompany.companyName}",
            onSend = { toEmail, subject, body ->
                showEmailDraftDialog = false
                val file = PdfGenerator.generateQuotationPdf(context, liveCompany, quotation, items)
                PdfGenerator.sharePdfViaEmail(context, file, toEmail, subject, body)
            },
            onDismiss = { showEmailDraftDialog = false },
        )
    }
}

@Composable
private fun AutoEmailDraftDialog(
    documentLabel: String,
    initialTo: String,
    initialSubject: String,
    initialBody: String,
    onSend: (toEmail: String, subject: String, body: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var toEmail by remember { mutableStateOf(initialTo) }
    var subject by remember { mutableStateOf(initialSubject) }
    var body by remember { mutableStateOf(initialBody) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Auto-Draft Email with PDF") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "PDF Attachment Ready: $documentLabel",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                OutlinedTextField(
                    value = toEmail,
                    onValueChange = { toEmail = it },
                    label = { Text("Client Email Address") },
                    placeholder = { Text("client@company.com") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("email_draft_to_input"),
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Message Body") },
                    minLines = 5,
                    maxLines = 9,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(toEmail.trim(), subject.trim(), body.trim()) },
                modifier = Modifier.testTag("confirm_send_email_draft_btn"),
            ) {
                Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open Email with PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaymentQrDialog(
    company: CompanySettings,
    invoice: Invoice,
    onDismiss: () -> Unit,
) {
    val qrOptions = remember(company) { PaymentQrGenerator.getAvailableQrOptions(company) }
    val defaultOpt = remember(company) { PaymentQrGenerator.resolveDefaultQrOption(company) }
    // Selection key: either a ResolvedQrOption.id, "generated_upi", or "generated_bank"
    var selectedKey by remember(company.defaultQrId) { mutableStateOf(defaultOpt.id) }
    val selectedOption = remember(qrOptions, selectedKey) {
        qrOptions.firstOrNull { it.id == selectedKey }
    }
    val selectedMode = when (selectedKey) {
        "generated_upi" -> PaymentQrMode.UPI
        "generated_bank" -> PaymentQrMode.BANK
        else -> null
    }
    val payload = remember(company, invoice, selectedMode) {
        selectedMode?.let { PaymentQrGenerator.buildPaymentPayload(company, invoice, it) }.orEmpty()
    }
    val generatedQrBitmap = remember(payload, selectedMode) {
        if (selectedMode != null) PaymentQrGenerator.generateQrBitmap(payload, sizePx = 440) else null
    }
    val customQrBitmap = remember(selectedOption) {
        if (selectedOption != null && !selectedOption.isBuiltInMeezan) {
            ImageEncodingUtils.decodeBase64ToBitmap(selectedOption.customEntry?.qrImageBase64.orEmpty())
        } else {
            null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Scan & Pay • ${invoice.invoiceNumber}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    qrOptions.forEach { opt ->
                        FilterChip(
                            selected = selectedKey == opt.id,
                            onClick = { selectedKey = opt.id },
                            label = { Text(opt.label) },
                        )
                    }
                    FilterChip(
                        selected = selectedKey == "generated_upi",
                        onClick = { selectedKey = "generated_upi" },
                        label = { Text("UPI Pay") },
                    )
                    FilterChip(
                        selected = selectedKey == "generated_bank",
                        onClick = { selectedKey = "generated_bank" },
                        label = { Text("Bank / IBAN") },
                    )
                }
                when {
                    selectedOption != null && selectedOption.isBuiltInMeezan -> {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                            shadowElevation = 2.dp,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.meezan_bank_qr),
                                contentDescription = "Meezan Bank QR Code for ${PaymentQrGenerator.MEEZAN_ACCOUNT_LABEL}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(228.dp)
                                    .testTag("payment_qr_image"),
                            )
                        }
                    }
                    customQrBitmap != null -> {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                            shadowElevation = 2.dp,
                        ) {
                            Image(
                                bitmap = customQrBitmap.asImageBitmap(),
                                contentDescription = "${selectedOption?.label} for ${invoice.invoiceNumber}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(228.dp)
                                    .testTag("payment_qr_image"),
                            )
                        }
                    }
                    generatedQrBitmap != null -> {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                            shadowElevation = 2.dp,
                        ) {
                            Image(
                                bitmap = generatedQrBitmap.asImageBitmap(),
                                contentDescription = "Payment QR Code for ${invoice.invoiceNumber}",
                                modifier = Modifier
                                    .padding(12.dp)
                                    .size(200.dp)
                                    .testTag("payment_qr_image"),
                            )
                        }
                    }
                }
                if (invoice.remainingDue > 0.01) {
                    Text(
                        text = "Payable: ${CurrencyFormatter.pkr(invoice.remainingDue)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                when {
                    selectedOption != null -> {
                        Text(
                            text = "${selectedOption.subtitle}\nScan directly with your banking or mobile wallet app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    selectedMode == PaymentQrMode.UPI && company.upiId.isBlank() -> {
                        Text(
                            text = "Tip: Configure your UPI ID in Company Settings for direct UPI deep-links. Showing structured bank reference QR.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    else -> {
                        Text(
                            text = if (selectedMode == PaymentQrMode.UPI) {
                                "UPI ID: ${company.upiId}"
                            } else {
                                "${company.bankName}\n${company.accountTitle} • IBAN: ${company.iban}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptPreviewSheet(
    receipt: PaymentReceipt,
    company: CompanySettings,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Receipt ${receipt.receiptNumber}", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val file = PdfGenerator.generateReceiptPdf(context, company, receipt)
                    PdfGenerator.openOrSharePdf(context, file, "Share ${receipt.receiptNumber}")
                }) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF")
                }
                OutlinedButton(onClick = {
                    val file = PdfGenerator.generateReceiptPdf(context, company, receipt)
                    PdfGenerator.printPdf(context, file, receipt.receiptNumber)
                }) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Print")
                }
                OutlinedButton(onClick = {
                    val file = PdfGenerator.generateReceiptPdf(context, company, receipt)
                    PdfGenerator.sharePdfViaWhatsApp(
                        context,
                        file,
                        "",
                        "Payment Receipt ${receipt.receiptNumber} for Invoice ${receipt.invoiceNumber}: ${CurrencyFormatter.pkr(receipt.amountPaid)} received.",
                    )
                }) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp")
                }
            }

            Surface(
                color = Color.White,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PAYMENT RECEIPT", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF64748B), letterSpacing = 1.sp)
                            Spacer(Modifier.height(2.dp))
                            CompanyTitleHeaderView(company)
                            Text(company.officeAddress, fontSize = 11.sp, color = Color(0xFF475569))
                        }
                        Spacer(Modifier.width(8.dp))
                        DocumentLogoView(company.logoBase64, company.companyName, size = 48.dp)
                    }
                    HorizontalDivider(color = Color(0xFFCBD5E1))
                    ReceiptRow("Receipt Number", receipt.receiptNumber)
                    ReceiptRow("Payment Date", PakistanTime.formatDisplayDate(receipt.paymentDate))
                    ReceiptRow("Customer", receipt.customerName)
                    ReceiptRow("Invoice Number", receipt.invoiceNumber)
                    ReceiptRow("Payment Method", receipt.paymentMethod)
                    ReceiptRow("Reference #", receipt.referenceNo.ifBlank { "-" })
                    ReceiptRow("Amount Paid", CurrencyFormatter.pkr(receipt.amountPaid), bold = true)
                    ReceiptRow("Remaining Balance", CurrencyFormatter.pkr(receipt.remainingBalance), bold = true)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ReceiptRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 12.sp, color = Color(0xFF64748B))
        Text(
            value,
            fontSize = 12.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = Color(0xFF0F172A),
        )
    }
}

private data class DocLineUi(
    val name: String,
    val description: String,
    val unit: String,
    val price: Double,
    val qty: Double,
    val amount: Double,
)

@Composable
private fun DatedAmountLedgerBox(
    title: String,
    entries: List<DatedAmountEntry>,
    emptyText: String,
    accentColor: Color,
    borderColor: Color,
    headerBgColor: Color,
    textPrimaryColor: Color,
    textMutedColor: Color,
    dataFont: FontFamily,
    cornerRadiusDp: Int,
    testTag: String,
) {
    val total = entries.sumOf { it.amount }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(0.8.dp, borderColor, RoundedCornerShape(cornerRadiusDp.dp))
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBgColor)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, fontFamily = dataFont, color = textMutedColor)
            Spacer(Modifier.width(4.dp))
            Text(
                CurrencyFormatter.pkr(total),
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = dataFont,
                color = if (total > 0.001) accentColor else textMutedColor,
                textAlign = TextAlign.End,
            )
        }
        HorizontalDivider(thickness = 0.6.dp, color = borderColor)
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (entries.isEmpty()) {
                Text(emptyText, fontSize = 8.sp, color = textMutedColor.copy(alpha = 0.7f))
            } else {
                for (entry in entries) {
                    val dateTxt = PakistanTime.formatDisplayDate(entry.date).ifBlank { entry.date }
                    val detailTxt = entry.note.ifBlank { entry.method }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dateTxt, fontSize = 8.sp, fontWeight = FontWeight.SemiBold, fontFamily = dataFont, color = textPrimaryColor)
                            if (detailTxt.isNotBlank()) {
                                Text(detailTxt, fontSize = 7.5.sp, color = textMutedColor)
                            }
                        }
                        Text(
                            CurrencyFormatter.pkr(entry.amount),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = dataFont,
                            color = textPrimaryColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExactDocumentPaperCard(
    docTitle: String,
    docNumberLabel: String,
    docNumber: String,
    dateLabel1: String,
    date1: String,
    dateLabel2: String,
    date2: String,
    statusText: String,
    company: CompanySettings,
    customerName: String,
    customerCompany: String,
    customerAddress: String,
    customerPhone: String,
    customerEmail: String,
    customerNtn: String,
    rows: List<DocLineUi>,
    summaryPairs: List<Pair<String, String>>,
    advanceEntries: List<DatedAmountEntry>,
    paidEntries: List<DatedAmountEntry>,
    showDatedPaymentBoxes: Boolean,
    termsText: String,
    notesText: String,
    signatureDate: String,
    paymentQrPayload: String? = null,
    paymentQrModeLabel: String = "",
    signatureOverrideBase64: String = "",
    signedByOverride: String = "",
    stampOverrideBase64: String = "",
    paymentProofBase64: String = "",
    transactionId: String = "",
    paymentProofProvider: String = "",
    onZoomProof: () -> Unit = {},
) {
    val style = InvoiceLayoutStyle.fromId(company.invoiceLayoutStyle)
    val palette = DocumentThemeUtils.resolve(company)
    val primary = palette.primary
    val accent = palette.accent
    val bgTint = palette.bgTint
    val textPrimary = if (palette.isDarkBg) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val textMuted = if (palette.isDarkBg) Color(0xFFCBD5E1) else palette.secondary
    val dividerColor = if (palette.isDarkBg) Color(0xFF475569) else Color(0xFFCBD5E1)
    val softAccentBg = accent.copy(alpha = if (palette.isDarkBg) 0.16f else 0.08f)
    val onPrimaryColor = DocumentThemeUtils.contrastComposeOn(palette.primaryInt)

    val isCompact = style == InvoiceLayoutStyle.COMPACT_DENSE
    val isTech = style == InvoiceLayoutStyle.MINIMAL_TECH_SLATE
    val isSidebar = style == InvoiceLayoutStyle.CREATIVE_DESIGNER
    val isHeaderBand = style == InvoiceLayoutStyle.CLASSIC_CORPORATE || style == InvoiceLayoutStyle.BOLD_EXECUTIVE
    val isFramed = style == InvoiceLayoutStyle.BORDERED_FRAME_ELEGANT
    val isSplitCards = style == InvoiceLayoutStyle.SPLIT_COLUMN_MODERN
    val isCorporateGrid = style == InvoiceLayoutStyle.CLASSIC_CORPORATE

    val dataFont = if (isTech) MonoFontFamily else FontFamily.SansSerif
    val paperCorner = when {
        isTech -> 0
        isFramed -> 10
        else -> 4
    }
    val innerCorner = if (isTech) 0 else 6
    val outerBorder = when {
        isFramed -> BorderStroke(2.dp, primary)
        isTech -> BorderStroke(1.2.dp, accent)
        else -> BorderStroke(1.dp, dividerColor)
    }
    val bodyPadding = when {
        isCompact -> 12.dp
        isFramed -> 16.dp
        else -> 18.dp
    }
    val rowVerticalPad = if (isCompact) 4.dp else 7.dp
    val tableHeaderBgColor = if (isHeaderBand || isTech) primary else softAccentBg
    val tableHeaderTextColor = if (isHeaderBand || isTech) onPrimaryColor else primary

    Surface(
        color = bgTint,
        shape = RoundedCornerShape(paperCorner.dp),
        border = outerBorder,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("document_paper_${style.id}"),
    ) {
        val innerBorderModifier = if (isFramed) {
            Modifier
                .padding(5.dp)
                .border(0.9.dp, accent, RoundedCornerShape(7.dp))
        } else {
            Modifier
        }

        Box(modifier = Modifier.fillMaxWidth().then(innerBorderModifier)) {
            // Centered 20% Opacity, 45-Degree Background Watermark (behind all content; non-interactive)
            DocumentWatermarkBackground(
                company = company,
                accentColor = accent,
                modifier = Modifier.matchParentSize(),
            )

            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                if (isSidebar) {
                    Box(
                        modifier = Modifier
                            .width(10.dp)
                            .fillMaxHeight()
                            .background(accent),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    // Style-specific top accent strip or dark header band
                    if (style == InvoiceLayoutStyle.MODERN_MINIMALIST || isTech) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(if (isTech) accent else primary),
                        )
                    }

                    // Header Block
                    if (isHeaderBand) {
                        Surface(
                            color = primary,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = bodyPadding, vertical = if (style == InvoiceLayoutStyle.BOLD_EXECUTIVE) 16.dp else 13.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    if (style == InvoiceLayoutStyle.BOLD_EXECUTIVE) {
                                        Surface(
                                            color = accent,
                                            shape = RoundedCornerShape(4.dp),
                                        ) {
                                            Text(
                                                text = docTitle,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = DocumentThemeUtils.contrastComposeOn(palette.accentInt),
                                                letterSpacing = 1.2.sp,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = docTitle,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = onPrimaryColor.copy(alpha = 0.85f),
                                            letterSpacing = 1.2.sp,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    CompanyTitleHeaderView(
                                        company = company,
                                        overrideColor = if (DocumentThemeUtils.isDarkColorInt(palette.primaryInt)) Color.White else null,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(company.officeAddress, fontSize = 9.5.sp, color = onPrimaryColor.copy(alpha = 0.9f))
                                    Text("${company.email} | ${company.phone}", fontSize = 9.5.sp, color = onPrimaryColor.copy(alpha = 0.9f))
                                    Text("NTN: ${company.ntn}", fontSize = 9.5.sp, color = onPrimaryColor.copy(alpha = 0.9f))
                                }
                                Spacer(Modifier.width(10.dp))
                                DocumentLogoView(company.logoBase64, company.companyName, size = 56.dp)
                            }
                        }
                    }

                    Column(modifier = Modifier.padding(bodyPadding)) {
                        if (!isHeaderBand) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    if (isSidebar) {
                                        Surface(color = accent, shape = RoundedCornerShape(12.dp)) {
                                            Text(
                                                text = docTitle,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = DocumentThemeUtils.contrastComposeOn(palette.accentInt),
                                                letterSpacing = 1.1.sp,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = docTitle,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = dataFont,
                                            color = accent,
                                            letterSpacing = 1.2.sp,
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    CompanyTitleHeaderView(company = company)
                                    Spacer(Modifier.height(4.dp))
                                    Text(company.officeAddress, fontSize = if (isCompact) 9.sp else 10.sp, color = textMuted)
                                    Text("${company.email} | ${company.phone}", fontSize = if (isCompact) 9.sp else 10.sp, color = textMuted)
                                    Text("NTN: ${company.ntn}", fontSize = if (isCompact) 9.sp else 10.sp, color = textMuted)
                                }
                                Spacer(Modifier.width(12.dp))
                                DocumentLogoView(company.logoBase64, company.companyName, size = if (isCompact) 48.dp else 58.dp)
                            }

                            Spacer(Modifier.height(if (isCompact) 8.dp else 12.dp))
                            HorizontalDivider(thickness = if (isTech) 1.2.dp else 0.8.dp, color = if (isTech) accent else dividerColor)
                            Spacer(Modifier.height(if (isCompact) 8.dp else 12.dp))
                        }

                        // Bill To (Left) & Document Metadata + Dated Advance & Paid Boxes (Top Right)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            val partyCardModifier = if (isSplitCards || isFramed) {
                                Modifier
                                    .weight(1f)
                                    .background(softAccentBg, RoundedCornerShape(innerCorner.dp))
                                    .border(0.8.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(innerCorner.dp))
                                    .padding(8.dp)
                            } else {
                                Modifier.weight(1f)
                            }
                            Column(modifier = partyCardModifier) {
                                Text("BILL TO", fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = dataFont, color = accent)
                                Spacer(Modifier.height(3.dp))
                                Text(customerName, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                                if (customerCompany.isNotBlank()) Text(customerCompany, fontSize = 10.sp, color = textMuted)
                                if (customerAddress.isNotBlank()) Text(customerAddress, fontSize = 10.sp, color = textMuted)
                                if (customerPhone.isNotBlank()) Text("Phone: $customerPhone", fontSize = 10.sp, color = textMuted)
                                if (customerEmail.isNotBlank()) Text("Email: $customerEmail", fontSize = 10.sp, color = textMuted)
                                if (customerNtn.isNotBlank()) Text("NTN: $customerNtn", fontSize = 10.sp, color = textMuted)
                            }

                            val metaCardModifier = if (isSplitCards || isFramed) {
                                Modifier
                                    .weight(1f)
                                    .background(softAccentBg, RoundedCornerShape(innerCorner.dp))
                                    .border(0.8.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(innerCorner.dp))
                                    .padding(8.dp)
                            } else {
                                Modifier.weight(1f)
                            }
                            Column(
                                modifier = metaCardModifier,
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(docNumberLabel, fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = dataFont, color = accent)
                                Text(docNumber, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = dataFont, color = textPrimary)
                                Text("$dateLabel1: $date1", fontSize = 9.5.sp, fontFamily = dataFont, color = textPrimary, textAlign = TextAlign.End)
                                Text("$dateLabel2: $date2", fontSize = 9.5.sp, fontFamily = dataFont, color = textPrimary, textAlign = TextAlign.End)
                                StatusBadge(statusText)
                            }
                        }

                        Spacer(Modifier.height(if (isCompact) 10.dp else 14.dp))

                        // Items Table Header: | ITEM | PRICE | QTY | AMOUNT |
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(tableHeaderBgColor, RoundedCornerShape(if (isTech) 0.dp else 3.dp))
                                .border(0.8.dp, if (isHeaderBand || isTech) primary else dividerColor)
                                .padding(horizontal = 8.dp, vertical = if (isCompact) 4.dp else 6.dp),
                        ) {
                            Text("ITEM", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = dataFont, color = tableHeaderTextColor, modifier = Modifier.weight(2.2f))
                            Text("PRICE", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = dataFont, color = tableHeaderTextColor, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                            Text("QTY", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = dataFont, color = tableHeaderTextColor, textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
                            Text("AMOUNT", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = dataFont, color = tableHeaderTextColor, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                        }

                        for ((index, row) in rows.withIndex()) {
                            val rowBg = if (isSidebar && index % 2 == 1) softAccentBg else Color.Transparent
                            val rowBorderMod = if (isCorporateGrid) {
                                Modifier.border(0.6.dp, dividerColor)
                            } else {
                                Modifier
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .then(rowBorderMod)
                                    .padding(horizontal = 8.dp, vertical = rowVerticalPad),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(2.2f)) {
                                    Text(row.name, fontSize = if (isCompact) 9.5.sp else 10.5.sp, fontWeight = FontWeight.SemiBold, color = textPrimary)
                                    if (row.description.isNotBlank()) {
                                        Text(row.description, fontSize = if (isCompact) 8.5.sp else 9.5.sp, color = textMuted)
                                    }
                                }
                                Text(CurrencyFormatter.numberOnly(row.price), fontSize = 10.sp, fontFamily = dataFont, color = textMuted, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                val qStr = if (row.qty % 1.0 == 0.0) "${row.qty.toInt()}" else "${row.qty}"
                                Text("$qStr ${row.unit}", fontSize = 10.sp, fontFamily = dataFont, color = textMuted, textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
                                Text(CurrencyFormatter.numberOnly(row.amount), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, fontFamily = dataFont, color = textPrimary, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                            }
                            if (!isCorporateGrid) {
                                HorizontalDivider(thickness = 0.6.dp, color = dividerColor.copy(alpha = 0.7f))
                            }
                        }

                        Spacer(Modifier.height(if (isCompact) 8.dp else 12.dp))

                        // Bottom-Left: Stacked Dated Advance & Paid Boxes | Bottom-Right: Financial Summary
                        val lastRowFilled = style == InvoiceLayoutStyle.BOLD_EXECUTIVE || isCorporateGrid
                        val lastRowBg = if (lastRowFilled) primary else softAccentBg
                        val lastRowText = if (lastRowFilled) onPrimaryColor else textPrimary

                        if (showDatedPaymentBoxes) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1.05f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    DatedAmountLedgerBox(
                                        title = "ADVANCE AMOUNT",
                                        entries = advanceEntries,
                                        emptyText = "No advance recorded",
                                        accentColor = accent,
                                        borderColor = dividerColor,
                                        headerBgColor = softAccentBg,
                                        textPrimaryColor = textPrimary,
                                        textMutedColor = textMuted,
                                        dataFont = dataFont,
                                        cornerRadiusDp = innerCorner,
                                        testTag = "invoice_advance_amount_box",
                                    )
                                    DatedAmountLedgerBox(
                                        title = "PAID AMOUNT",
                                        entries = paidEntries,
                                        emptyText = "No payments recorded",
                                        accentColor = EmeraldPaid,
                                        borderColor = dividerColor,
                                        headerBgColor = softAccentBg,
                                        textPrimaryColor = textPrimary,
                                        textMutedColor = textMuted,
                                        dataFont = dataFont,
                                        cornerRadiusDp = innerCorner,
                                        testTag = "invoice_paid_amount_box",
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    for ((idx, pair) in summaryPairs.withIndex()) {
                                        val isLast = idx == summaryPairs.lastIndex
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(
                                                    if (isLast) Modifier
                                                        .background(lastRowBg, RoundedCornerShape(if (isTech) 0.dp else 4.dp))
                                                        .border(0.8.dp, if (lastRowFilled) primary else dividerColor, RoundedCornerShape(if (isTech) 0.dp else 4.dp))
                                                        .padding(horizontal = 6.dp, vertical = 5.dp)
                                                    else Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                ),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                pair.first,
                                                fontSize = if (isLast) 9.5.sp else 9.sp,
                                                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                                                fontFamily = dataFont,
                                                color = if (isLast) lastRowText else textPrimary,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                pair.second,
                                                fontSize = if (isLast) 9.5.sp else 9.sp,
                                                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                                                fontFamily = dataFont,
                                                color = if (isLast) lastRowText else textPrimary,
                                                textAlign = TextAlign.End,
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.End,
                            ) {
                                for ((idx, pair) in summaryPairs.withIndex()) {
                                    val isLast = idx == summaryPairs.lastIndex
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth(if (isCompact) 0.78f else 0.75f)
                                            .then(
                                                if (isLast) Modifier
                                                    .background(lastRowBg, RoundedCornerShape(if (isTech) 0.dp else 4.dp))
                                                    .border(0.8.dp, if (lastRowFilled) primary else dividerColor, RoundedCornerShape(if (isTech) 0.dp else 4.dp))
                                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                                else Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            ),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            pair.first,
                                            fontSize = if (isLast) 11.sp else 10.sp,
                                            fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                                            fontFamily = dataFont,
                                            color = if (isLast) lastRowText else textPrimary,
                                        )
                                        Text(
                                            pair.second,
                                            fontSize = if (isLast) 11.sp else 10.sp,
                                            fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                                            fontFamily = dataFont,
                                            color = if (isLast) lastRowText else textPrimary,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(if (isCompact) 10.dp else 14.dp))
                        HorizontalDivider(thickness = 0.8.dp, color = dividerColor)
                        Spacer(Modifier.height(if (isCompact) 8.dp else 10.dp))

                        // Footer: Bank details, terms, agreement, optional Scan-to-Pay QR & signature
                        val showQrCard = showDatedPaymentBoxes && !paymentQrPayload.isNullOrBlank()
                        val defaultQrOption = remember(company) {
                            PaymentQrGenerator.resolveDefaultQrOption(company)
                        }
                        val useMeezanQrAsset = showQrCard && defaultQrOption.isBuiltInMeezan
                        val customQrBmp = remember(showQrCard, defaultQrOption) {
                            if (showQrCard && !defaultQrOption.isBuiltInMeezan) {
                                ImageEncodingUtils.decodeBase64ToBitmap(defaultQrOption.customEntry?.qrImageBase64.orEmpty())
                            } else {
                                null
                            }
                        }
                        val qrBitmap = remember(paymentQrPayload, useMeezanQrAsset, customQrBmp) {
                            if (showQrCard && !useMeezanQrAsset && customQrBmp == null) {
                                PaymentQrGenerator.generateQrBitmap(paymentQrPayload.orEmpty(), 220)
                            } else {
                                customQrBmp
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Column(modifier = Modifier.weight(1.25f)) {
                                Text("BANK DETAILS & PAYMENT TERMS", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, fontFamily = dataFont, color = accent)
                                Text("${company.bankName} (${company.branchName})", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = textPrimary)
                                Text("A/C Title: ${company.accountTitle} | No: ${company.accountNumber}", fontSize = 8.5.sp, fontFamily = dataFont, color = textMuted)
                                Text("IBAN: ${company.iban}", fontSize = 8.5.sp, fontFamily = dataFont, color = textMuted)
                                if (termsText.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(termsText, fontSize = 8.sp, color = textMuted)
                                }
                                if (notesText.isNotBlank()) {
                                    Spacer(Modifier.height(3.dp))
                                    Text("Note: $notesText", fontSize = 8.sp, color = textMuted)
                                }
                                if (company.agreementStatement.isNotBlank()) {
                                    Spacer(Modifier.height(3.dp))
                                    Text(company.agreementStatement, fontSize = 7.5.sp, color = textMuted.copy(alpha = 0.85f))
                                }
                            }
                            if (useMeezanQrAsset || qrBitmap != null) {
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(0.8.dp, dividerColor),
                                    modifier = Modifier.testTag("digital_invoice_qr_card"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(5.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = "SCAN TO PAY",
                                            fontSize = 6.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = dataFont,
                                            color = accent,
                                        )
                                        if (useMeezanQrAsset) {
                                            Image(
                                                painter = painterResource(R.drawable.meezan_bank_qr),
                                                contentDescription = "Meezan Bank Scan to Pay QR Code",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.size(68.dp),
                                            )
                                        } else if (qrBitmap != null) {
                                            Image(
                                                bitmap = qrBitmap.asImageBitmap(),
                                                contentDescription = "Scan to Pay ${defaultQrOption.label}",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.size(68.dp),
                                            )
                                        }
                                        Text(
                                            text = paymentQrModeLabel.ifBlank { defaultQrOption.label },
                                            fontSize = 6.2.sp,
                                            fontFamily = dataFont,
                                            color = Color(0xFF475569),
                                        )
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.weight(0.95f),
                                horizontalAlignment = Alignment.End,
                            ) {
                                val resolvedStamp = stampOverrideBase64.ifBlank {
                                    if (company.autoAttachStamp) company.stampBase64 else ""
                                }
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                                ) {
                                    if (resolvedStamp.isNotBlank()) {
                                        StampImageView(
                                            stampBase64 = resolvedStamp,
                                            size = 48.dp,
                                            modifier = Modifier.testTag("document_paper_stamp_image"),
                                        )
                                    }
                                    SignatureImageView(signatureOverrideBase64.ifBlank { company.signatureBase64 })
                                }
                                HorizontalDivider(thickness = 0.8.dp, color = textMuted, modifier = Modifier.width(120.dp))
                                Spacer(Modifier.height(3.dp))
                                Text(signedByOverride.ifBlank { company.authorizedPerson }, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                                Text(company.companyName, fontSize = 8.sp, color = textMuted)
                                Text("Date: $signatureDate", fontSize = 7.5.sp, fontFamily = dataFont, color = textMuted)
                            }
                        }

                        if (showDatedPaymentBoxes && (paymentProofBase64.isNotBlank() || transactionId.isNotBlank())) {
                            Spacer(Modifier.height(10.dp))
                            val proofImg = remember(paymentProofBase64) {
                                ImageEncodingUtils.decodeBase64ToImageBitmap(paymentProofBase64)
                            }
                            Surface(
                                color = softAccentBg,
                                shape = RoundedCornerShape(innerCorner.dp),
                                border = BorderStroke(0.8.dp, accent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = proofImg != null) { onZoomProof() }
                                    .testTag("document_paper_payment_proof_section"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (proofImg != null) {
                                        Surface(
                                            color = Color.White,
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(0.7.dp, dividerColor),
                                        ) {
                                            Image(
                                                bitmap = proofImg,
                                                contentDescription = "Attached payment screenshot",
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .padding(3.dp),
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "ONLINE PAYMENT PROOF ATTACHED",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = dataFont,
                                            color = accent,
                                        )
                                        Text(
                                            text = paymentProofProvider.ifBlank { "Online Payment" },
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = textPrimary,
                                        )
                                        if (transactionId.isNotBlank()) {
                                            Text(
                                                text = "TID: $transactionId",
                                                fontSize = 9.sp,
                                                fontFamily = MonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = textPrimary,
                                            )
                                        }
                                        if (proofImg != null) {
                                            Text(
                                                text = "Tap to view full screenshot • Included on Page 2 of PDF",
                                                fontSize = 7.5.sp,
                                                color = textMuted,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isTech) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(primary),
                        )
                    }
                }
            }
        }
    }
}

