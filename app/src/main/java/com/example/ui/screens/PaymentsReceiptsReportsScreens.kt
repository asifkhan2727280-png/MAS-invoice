package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Invoice
import com.example.data.model.PaymentReceipt
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ReceiptPreviewSheet
import com.example.ui.components.SearchBarField
import com.example.ui.theme.CrimsonUnpaid
import com.example.ui.theme.EmeraldPaid
import com.example.ui.viewmodel.MasWorkspaceData
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import com.example.util.PakistanTime
import com.example.util.PdfGenerator

@Composable
fun PaymentsScreen(
    state: MasWorkspaceData,
    strings: AppStrings,
    preselectedInvoice: Invoice?,
    onClearPreselectedInvoice: () -> Unit,
    onRecordPayment: (
        invoiceId: String,
        amount: Double,
        method: String,
        date: String,
        referenceNo: String,
        notes: String,
    ) -> Unit,
) {
    var showRecordDialog by remember(preselectedInvoice) { mutableStateOf(preselectedInvoice != null) }
    var targetInvoice by remember(preselectedInvoice) {
        mutableStateOf(preselectedInvoice ?: state.invoices.firstOrNull { it.remainingDue > 0.01 })
    }
    var query by remember { mutableStateOf("") }

    val filtered = remember(state.payments, query) {
        state.payments.filter { p ->
            query.isBlank() ||
                p.invoiceNumber.contains(query, ignoreCase = true) ||
                p.customerName.contains(query, ignoreCase = true) ||
                p.receiptNumber.contains(query, ignoreCase = true)
        }
    }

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
            Text(strings.payments, style = MaterialTheme.typography.titleLarge)
            if (state.activeRole.canManagePayments) {
                Button(
                    onClick = {
                        targetInvoice = state.invoices.firstOrNull { it.remainingDue > 0.01 }
                        showRecordDialog = true
                    },
                    modifier = Modifier.testTag("open_record_payment_btn"),
                ) {
                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.recordPayment)
                }
            }
        }

        SearchBarField(
            query = query,
            onQueryChange = { query = it },
            placeholder = "Search by invoice #, receipt #, or customer...",
        )

        if (filtered.isEmpty()) {
            EmptyStateCard(
                title = "No Payments Recorded",
                subtitle = "Record partial or full payments against invoices. Each payment automatically generates a receipt and customer ledger entry.",
                icon = Icons.Default.Payments,
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filtered, key = { it.id }) { p ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(p.receiptNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(CurrencyFormatter.pkr(p.amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EmeraldPaid)
                            }
                            Text("${p.customerName} • Invoice: ${p.invoiceNumber}", style = MaterialTheme.typography.bodyLarge)
                            Text("${p.paymentMethod} • ${PakistanTime.formatDisplayDate(p.paymentDate)}${if (p.referenceNo.isNotBlank()) " • Ref: ${p.referenceNo}" else ""}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showRecordDialog) {
        val openInvoices = state.invoices.filter { it.remainingDue > 0.01 }
        RecordPaymentDialog(
            openInvoices = openInvoices,
            initialInvoice = targetInvoice ?: openInvoices.firstOrNull(),
            onSubmit = { invId, amt, method, date, refNo, notes ->
                onRecordPayment(invId, amt, method, date, refNo, notes)
                showRecordDialog = false
                onClearPreselectedInvoice()
            },
            onDismiss = {
                showRecordDialog = false
                onClearPreselectedInvoice()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordPaymentDialog(
    openInvoices: List<Invoice>,
    initialInvoice: Invoice?,
    onSubmit: (String, Double, String, String, String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedInv by remember { mutableStateOf(initialInvoice) }
    var invExpanded by remember { mutableStateOf(false) }
    var amountStr by remember { mutableStateOf((initialInvoice?.remainingDue ?: 0.0).toString()) }
    var method by remember { mutableStateOf("Bank Transfer") }
    var methodExpanded by remember { mutableStateOf(false) }
    var date by remember { mutableStateOf(PakistanTime.todayIso()) }
    var refNo by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Invoice Payment") },
        text = {
            if (openInvoices.isEmpty()) {
                Text("All invoices are fully paid! Create a new invoice first.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(expanded = invExpanded, onExpandedChange = { invExpanded = !invExpanded }) {
                        OutlinedTextField(
                            value = selectedInv?.let { "${it.invoiceNumber} (${CurrencyFormatter.pkr(it.remainingDue)} due)" } ?: "Select Invoice",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Invoice") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = invExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(expanded = invExpanded, onDismissRequest = { invExpanded = false }) {
                            openInvoices.forEach { inv ->
                                DropdownMenuItem(
                                    text = { Text("${inv.invoiceNumber} - ${inv.customerName} (${CurrencyFormatter.pkr(inv.remainingDue)})") },
                                    onClick = {
                                        selectedInv = inv
                                        amountStr = inv.remainingDue.toString()
                                        invExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("Amount Paid (PKR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.testTag("payment_amount_input"),
                    )

                    ExposedDropdownMenuBox(expanded = methodExpanded, onExpandedChange = { methodExpanded = !methodExpanded }) {
                        OutlinedTextField(
                            value = method,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Payment Method") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = methodExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(expanded = methodExpanded, onDismissRequest = { methodExpanded = false }) {
                            listOf("Cash", "Bank Transfer", "Cheque", "Online Payment", "Other").forEach { m ->
                                DropdownMenuItem(text = { Text(m) }, onClick = { method = m; methodExpanded = false })
                            }
                        }
                    }

                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Payment Date") }, singleLine = true)
                    OutlinedTextField(value = refNo, onValueChange = { refNo = it }, label = { Text("Cheque / Transaction Reference") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
                }
            }
        },
        confirmButton = {
            if (openInvoices.isNotEmpty()) {
                Button(
                    onClick = {
                        val inv = selectedInv ?: return@Button
                        val amt = amountStr.toDoubleOrNull() ?: 0.0
                        if (amt > 0.0) {
                            onSubmit(inv.id, amt, method, date, refNo, notes)
                        }
                    },
                    modifier = Modifier.testTag("confirm_record_payment_btn"),
                ) { Text("Record & Issue Receipt") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ReceiptsScreen(
    state: MasWorkspaceData,
    strings: AppStrings,
) {
    var query by remember { mutableStateOf("") }
    var previewReceipt by remember { mutableStateOf<PaymentReceipt?>(null) }

    val filtered = remember(state.receipts, query) {
        state.receipts.filter { r ->
            query.isBlank() ||
                r.receiptNumber.contains(query, ignoreCase = true) ||
                r.invoiceNumber.contains(query, ignoreCase = true) ||
                r.customerName.contains(query, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("${strings.receipts} (${state.receipts.size})", style = MaterialTheme.typography.titleLarge)
        SearchBarField(query = query, onQueryChange = { query = it }, placeholder = "Search receipts...")

        if (filtered.isEmpty()) {
            EmptyStateCard(
                title = "No Payment Receipts Yet",
                subtitle = "Receipts are automatically generated whenever a payment is recorded.",
                icon = Icons.Default.Receipt,
            )
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { r ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { previewReceipt = r },
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(r.receiptNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(CurrencyFormatter.pkr(r.amountPaid), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EmeraldPaid)
                            }
                            Text("${r.customerName} • Inv ${r.invoiceNumber}", style = MaterialTheme.typography.bodyLarge)
                            Text("Remaining: ${CurrencyFormatter.pkr(r.remainingBalance)} • ${r.paymentMethod} • ${PakistanTime.formatDisplayDate(r.paymentDate)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    previewReceipt?.let { r ->
        ReceiptPreviewSheet(
            receipt = r,
            company = state.companySettings,
            onDismiss = { previewReceipt = null },
        )
    }
}

@Composable
fun ReportsScreen(
    state: MasWorkspaceData,
    strings: AppStrings,
) {
    val context = LocalContext.current
    val stats = state.stats

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(strings.reports, style = MaterialTheme.typography.titleLarge)
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val file = PdfGenerator.generateReportPdf(context, state.companySettings, stats, state.invoices)
                        PdfGenerator.openOrSharePdf(context, file, "Export Financial Report PDF")
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export PDF")
                }
                OutlinedButton(
                    onClick = {
                        val sb = StringBuilder("InvoiceNumber,Customer,IssueDate,DueDate,NetAmount,Paid,Remaining,Status\n")
                        state.invoices.forEach { inv ->
                            sb.append("\"${inv.invoiceNumber}\",\"${inv.customerName}\",\"${inv.issueDate}\",\"${inv.dueDate}\",${inv.netAmount},${inv.amountPaid},${inv.remainingDue},\"${inv.paymentStatus}\"\n")
                        }
                        PdfGenerator.writeCsvAndShare(context, "MAS_Sales_Report_${PakistanTime.todayIso()}.csv", sb.toString(), "Export Excel CSV Report")
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export Excel CSV")
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Monthly Revenue Summary", style = MaterialTheme.typography.titleMedium)
                    HorizontalDivider()
                    if (stats.monthlyStats.isEmpty()) {
                        Text("No invoice data available yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        stats.monthlyStats.forEach { m ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${m.monthKey} (${m.invoiceCount} inv)", fontWeight = FontWeight.SemiBold)
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Sales: ${CurrencyFormatter.pkr(m.totalSales)}", style = MaterialTheme.typography.bodyMedium)
                                    Text("Recv: ${CurrencyFormatter.pkr(m.totalReceived)}", style = MaterialTheme.typography.bodyMedium, color = EmeraldPaid)
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Customer Outstanding Balances", style = MaterialTheme.typography.titleMedium)
                    HorizontalDivider()
                    val debtors = state.customers.filter { it.previousBalance > 0.01 }.sortedByDescending { it.previousBalance }
                    if (debtors.isEmpty()) {
                        Text("No outstanding customer balances.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        debtors.forEach { c ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(c.customerName, modifier = Modifier.weight(1f))
                                Text(CurrencyFormatter.pkr(c.previousBalance), fontWeight = FontWeight.Bold, color = CrimsonUnpaid)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
