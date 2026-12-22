package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CompanySettings
import com.example.data.model.Invoice
import com.example.data.model.Quotation
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InvoiceDocumentPreviewSheet
import com.example.ui.components.PaginationFooter
import com.example.ui.components.QuotationDocumentPreviewSheet
import com.example.ui.components.SearchBarField
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CrimsonUnpaid
import com.example.ui.components.PaymentProofMiniBadge
import com.example.ui.theme.EmeraldPaid
import com.example.ui.viewmodel.MasWorkspaceData
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import com.example.util.PakistanTime

@Composable
fun InvoicesListScreen(
    state: MasWorkspaceData,
    strings: AppStrings,
    onCreateNew: () -> Unit,
    onRecordPaymentForInvoice: (Invoice) -> Unit,
    onRecordAdvance: (Invoice, Double, String, String, String) -> Unit,
    onSaveCompanySettings: (CompanySettings) -> Unit,
    onDeleteInvoice: (Invoice) -> Unit,
    onSaveInvoiceSignature: (Invoice, String, String, String) -> Unit = { _, _, _, _ -> },
    onSaveInvoiceStamp: (Invoice, String) -> Unit = { _, _ -> },
    onSaveInvoicePaymentProof: (Invoice, String, String, String) -> Unit = { _, _, _, _ -> },
    onOpenReminders: () -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("all") }
    var pageLimit by remember { mutableIntStateOf(15) }
    var previewInvoice by remember { mutableStateOf<Invoice?>(null) }
    var confirmDelete by remember { mutableStateOf<Invoice?>(null) }

    val filtered = remember(state.invoices, query, statusFilter) {
        state.invoices.filter { inv ->
            val matchesQuery = query.isBlank() ||
                inv.invoiceNumber.contains(query, ignoreCase = true) ||
                inv.customerName.contains(query, ignoreCase = true) ||
                inv.customerCompany.contains(query, ignoreCase = true)
            val matchesStatus = statusFilter == "all" || inv.paymentStatus.equals(statusFilter, ignoreCase = true)
            matchesQuery && matchesStatus
        }
    }
    val paged = filtered.take(pageLimit)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.allInvoices, style = MaterialTheme.typography.titleLarge)
            if (state.activeRole.canManageInvoices) {
                Button(onClick = onCreateNew, modifier = Modifier.testTag("list_new_invoice_btn")) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.newInvoice)
                }
            }
        }

        SearchBarField(
            query = query,
            onQueryChange = { query = it },
            placeholder = strings.searchPlaceholder,
            testTag = "invoices_search_input",
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("all" to "All", "paid" to "Paid", "partial" to "Partial", "unpaid" to "Unpaid", "overdue" to "Overdue").forEach { (key, label) ->
                FilterChip(
                    selected = statusFilter == key,
                    onClick = { statusFilter = key },
                    label = { Text(label) },
                )
            }
        }

        if (paged.isEmpty()) {
            EmptyStateCard(
                title = "No Invoices Found",
                subtitle = "Create a new MAS Engineering invoice or convert an accepted quotation.",
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                actionLabel = if (state.activeRole.canManageInvoices) strings.newInvoice else null,
                onAction = if (state.activeRole.canManageInvoices) onCreateNew else null,
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(paged, key = { it.id }) { inv ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { previewInvoice = inv }
                            .testTag("invoice_card_${inv.invoiceNumber}"),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(inv.invoiceNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(inv.customerName, style = MaterialTheme.typography.bodyLarge)
                                }
                                StatusBadge(inv.paymentStatus)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "Issued ${PakistanTime.formatDisplayDate(inv.issueDate)} • Due ${PakistanTime.formatDisplayDate(inv.dueDate)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (inv.paymentProofBase64.isNotBlank() || inv.transactionId.isNotBlank()) {
                                PaymentProofMiniBadge(
                                    provider = inv.paymentProofProvider,
                                    transactionId = inv.transactionId,
                                    hasScreenshot = inv.paymentProofBase64.isNotBlank(),
                                    modifier = Modifier.testTag("invoice_proof_badge_${inv.invoiceNumber}"),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("Total: ${CurrencyFormatter.pkr(inv.totalAmount)}", style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        "Due: ${CurrencyFormatter.pkr(inv.remainingDue)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (inv.remainingDue > 0.01) CrimsonUnpaid else EmeraldPaid,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (inv.remainingDue > 0.01) {
                                        IconButton(
                                            onClick = onOpenReminders,
                                            modifier = Modifier.testTag("remind_invoice_${inv.invoiceNumber}"),
                                        ) {
                                            Icon(
                                                Icons.Default.NotificationsActive,
                                                contentDescription = "Send payment reminder",
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    if (state.activeRole.canManagePayments && inv.remainingDue > 0.01) {
                                        OutlinedButton(onClick = { onRecordPaymentForInvoice(inv) }) {
                                            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Pay")
                                        }
                                    }
                                    if (state.activeRole.canManageInvoices) {
                                        IconButton(onClick = { confirmDelete = inv }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete invoice", tint = CrimsonUnpaid)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    PaginationFooter(paged.size, filtered.size) { pageLimit += 15 }
                }
            }
        }
    }

    previewInvoice?.let { selectedInv ->
        val inv = state.invoices.firstOrNull { it.id == selectedInv.id } ?: selectedInv
        val items = state.invoiceItems.filter { it.invoiceId == inv.id }
        InvoiceDocumentPreviewSheet(
            invoice = inv,
            items = items,
            payments = state.payments,
            company = state.companySettings,
            strings = strings,
            canManagePayments = state.activeRole.canManagePayments,
            onRecordPayment = {
                previewInvoice = null
                onRecordPaymentForInvoice(inv)
            },
            onRecordAdvance = { amt, date, method, note ->
                onRecordAdvance(inv, amt, date, method, note)
            },
            onDismiss = { previewInvoice = null },
            canManageSettings = state.activeRole.canManageSettings,
            onSaveCompanyTheme = onSaveCompanySettings,
            customers = state.customers,
            onSaveInvoiceSignature = { b64, signer, ts ->
                onSaveInvoiceSignature(inv, b64, signer, ts)
            },
            onSaveInvoiceStamp = { b64 ->
                onSaveInvoiceStamp(inv, b64)
            },
            onSaveInvoicePaymentProof = { b64, tid, prov ->
                onSaveInvoicePaymentProof(inv, b64, tid, prov)
            },
        )
    }

    confirmDelete?.let { inv ->
        ConfirmationDialog(
            title = "Delete Invoice?",
            message = "Delete ${inv.invoiceNumber} for ${inv.customerName}? This action cannot be undone.",
            onConfirm = {
                onDeleteInvoice(inv)
                confirmDelete = null
            },
            onDismiss = { confirmDelete = null },
        )
    }
}

@Composable
fun QuotationsListScreen(
    state: MasWorkspaceData,
    strings: AppStrings,
    onCreateNew: () -> Unit,
    onEditQuotation: (Quotation) -> Unit,
    onConvertToInvoice: (Quotation) -> Unit,
    onUpdateStatus: (Quotation, String) -> Unit,
    onSaveCompanySettings: (CompanySettings) -> Unit,
    onDeleteQuotation: (Quotation) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("all") }
    var pageLimit by remember { mutableIntStateOf(15) }
    var previewQuotation by remember { mutableStateOf<Quotation?>(null) }
    var confirmDelete by remember { mutableStateOf<Quotation?>(null) }

    val filtered = remember(state.quotations, query, statusFilter) {
        state.quotations.filter { q ->
            val matchesQuery = query.isBlank() ||
                q.quotationNumber.contains(query, ignoreCase = true) ||
                q.customerName.contains(query, ignoreCase = true) ||
                q.customerCompany.contains(query, ignoreCase = true)
            val matchesStatus = statusFilter == "all" || q.status.equals(statusFilter, ignoreCase = true)
            matchesQuery && matchesStatus
        }
    }
    val paged = filtered.take(pageLimit)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.allQuotations, style = MaterialTheme.typography.titleLarge)
            if (state.activeRole.canManageQuotations) {
                Button(onClick = onCreateNew, modifier = Modifier.testTag("list_new_quotation_btn")) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.newQuotation)
                }
            }
        }

        SearchBarField(
            query = query,
            onQueryChange = { query = it },
            placeholder = strings.searchPlaceholder,
            testTag = "quotations_search_input",
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("all" to "All", "draft" to "Draft", "sent" to "Sent", "accepted" to "Accepted", "rejected" to "Rejected", "converted" to "Converted").forEach { (key, label) ->
                FilterChip(
                    selected = statusFilter == key,
                    onClick = { statusFilter = key },
                    label = { Text(label) },
                )
            }
        }

        if (paged.isEmpty()) {
            EmptyStateCard(
                title = "No Quotations Found",
                subtitle = "Create a quotation and convert it directly into an invoice with one tap.",
                icon = Icons.Default.RequestQuote,
                actionLabel = if (state.activeRole.canManageQuotations) strings.newQuotation else null,
                onAction = if (state.activeRole.canManageQuotations) onCreateNew else null,
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(paged, key = { it.id }) { q ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { previewQuotation = q }
                            .testTag("quotation_card_${q.quotationNumber}"),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(q.quotationNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(q.customerName, style = MaterialTheme.typography.bodyLarge)
                                }
                                StatusBadge(q.status)
                            }
                            Text(
                                "Date: ${PakistanTime.formatDisplayDate(q.quotationDate)} • Valid Until: ${PakistanTime.formatDisplayDate(q.validUntil)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    CurrencyFormatter.pkr(q.grandTotal),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (state.activeRole.canManageQuotations && q.status != "converted") {
                                        IconButton(onClick = { onEditQuotation(q) }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit quotation")
                                        }
                                        OutlinedButton(onClick = { onConvertToInvoice(q) }) {
                                            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Convert")
                                        }
                                        IconButton(onClick = { confirmDelete = q }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete quotation", tint = CrimsonUnpaid)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    PaginationFooter(paged.size, filtered.size) { pageLimit += 15 }
                }
            }
        }
    }

    previewQuotation?.let { selectedQ ->
        val q = state.quotations.firstOrNull { it.id == selectedQ.id } ?: selectedQ
        val items = state.quotationItems.filter { it.quotationId == q.id }
        QuotationDocumentPreviewSheet(
            quotation = q,
            items = items,
            company = state.companySettings,
            strings = strings,
            canEdit = state.activeRole.canManageQuotations,
            onEdit = {
                previewQuotation = null
                onEditQuotation(q)
            },
            onConvertToInvoice = {
                previewQuotation = null
                onConvertToInvoice(q)
            },
            onUpdateStatus = { newStatus ->
                onUpdateStatus(q, newStatus)
                previewQuotation = q.copy(status = newStatus)
            },
            onDismiss = { previewQuotation = null },
            canManageSettings = state.activeRole.canManageSettings,
            onSaveCompanyTheme = onSaveCompanySettings,
            customers = state.customers,
        )
    }

    confirmDelete?.let { q ->
        ConfirmationDialog(
            title = "Delete Quotation?",
            message = "Delete ${q.quotationNumber} for ${q.customerName}?",
            onConfirm = {
                onDeleteQuotation(q)
                confirmDelete = null
            },
            onDismiss = { confirmDelete = null },
        )
    }
}
