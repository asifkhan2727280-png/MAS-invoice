package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Repeat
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogItem
import com.example.data.model.Customer
import com.example.data.model.DatedAmountEntry
import com.example.data.model.LineItemDraft
import com.example.data.model.Quotation
import com.example.data.model.QuotationItem
import androidx.compose.runtime.LaunchedEffect
import com.example.ui.components.InvoiceSignatureCard
import com.example.ui.components.InvoiceStampCard
import com.example.ui.components.PaymentProofCard
import com.example.ui.theme.CrimsonUnpaid
import com.example.ui.viewmodel.MasWorkspaceData
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import com.example.util.PakistanTime
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceFormScreen(
    state: MasWorkspaceData,
    strings: AppStrings,
    preselectedCustomerId: String? = null,
    onQuickAddCustomer: (Customer, (String) -> Unit) -> Unit,
    onSubmitInvoice: (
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
    ) -> Unit,
    onCancel: () -> Unit,
    onSaveDefaultSignature: (base64: String, signer: String) -> Unit = { _, _ -> },
    onSaveDefaultStamp: (base64: String) -> Unit = {},
) {
    var selectedCustomer by remember(state.customers, preselectedCustomerId) {
        mutableStateOf(
            if (!preselectedCustomerId.isNullOrBlank()) {
                state.customers.firstOrNull { it.id == preselectedCustomerId } ?: state.customers.firstOrNull()
            } else {
                state.customers.firstOrNull()
            }
        )
    }
    var customerDropdownExpanded by remember { mutableStateOf(false) }
    var showQuickCustomerDialog by remember { mutableStateOf(false) }

    var issueDate by remember { mutableStateOf(PakistanTime.todayIso()) }
    var dueDate by remember { mutableStateOf(PakistanTime.addDaysIso(15)) }
    var discountStr by remember { mutableStateOf("0") }
    var taxStr by remember { mutableStateOf("0") }
    var advanceAmountStr by remember { mutableStateOf("") }
    var advanceDate by remember { mutableStateOf(PakistanTime.todayIso()) }
    var advanceNote by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("Bank Transfer") }
    var methodExpanded by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }
    var signatureBase64 by remember { mutableStateOf(state.companySettings.signatureBase64) }
    var signedBy by remember { mutableStateOf(state.companySettings.authorizedPerson.ifBlank { "Authorized Signatory" }) }
    var signedAt by remember { mutableStateOf(if (state.companySettings.signatureBase64.isNotBlank()) PakistanTime.nowReadable() else "") }
    var signatureClearedByUser by remember { mutableStateOf(false) }
    var stampBase64 by remember { mutableStateOf(if (state.companySettings.autoAttachStamp) state.companySettings.stampBase64 else "") }
    var stampClearedByUser by remember { mutableStateOf(false) }
    var paymentProofBase64 by remember { mutableStateOf("") }
    var transactionId by remember { mutableStateOf("") }
    var paymentProofProvider by remember { mutableStateOf("Easypaisa") }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.companySettings.signatureBase64) {
        if (!signatureClearedByUser && signatureBase64.isBlank() && state.companySettings.signatureBase64.isNotBlank()) {
            signatureBase64 = state.companySettings.signatureBase64
            signedBy = state.companySettings.authorizedPerson.ifBlank { "Authorized Signatory" }
            signedAt = PakistanTime.nowReadable()
        }
    }

    LaunchedEffect(state.companySettings.stampBase64, state.companySettings.autoAttachStamp) {
        if (!stampClearedByUser && stampBase64.isBlank() && state.companySettings.autoAttachStamp && state.companySettings.stampBase64.isNotBlank()) {
            stampBase64 = state.companySettings.stampBase64
        }
    }

    val advanceEntries = remember { mutableStateListOf<DatedAmountEntry>() }
    val lineItems = remember {
        mutableStateListOf(
            LineItemDraft(localKey = UUID.randomUUID().toString(), itemName = "", description = "", unit = "pcs", unitPrice = 0.0, quantity = 1.0)
        )
    }

    val subtotal = lineItems.sumOf { it.lineAmount }
    val discount = discountStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val tax = taxStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val netAmount = (subtotal - discount + tax).coerceAtLeast(0.0)
    val prevBal = selectedCustomer?.previousBalance ?: 0.0
    val total = netAmount + prevBal
    val pendingAdvance = advanceAmountStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val totalAdvance = CurrencyFormatter.round2(advanceEntries.sumOf { it.amount } + pendingAdvance)
    val remaining = (total - totalAdvance).coerceAtLeast(0.0)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(strings.newInvoice, style = MaterialTheme.typography.titleLarge)
                    Text("Number auto-assigned on save (INV-${PakistanTime.currentYear()}-XXXX)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onCancel) { Text(strings.cancel) }
            }
        }

        // Customer Selector
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(strings.billTo, style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { showQuickCustomerDialog = true }) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Quick Add")
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = customerDropdownExpanded,
                        onExpandedChange = { customerDropdownExpanded = !customerDropdownExpanded },
                    ) {
                        OutlinedTextField(
                            value = selectedCustomer?.let { "${it.customerName} (${it.customerCode})" } ?: "Select Client",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Client") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerDropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("invoice_customer_picker"),
                        )
                        ExposedDropdownMenu(
                            expanded = customerDropdownExpanded,
                            onDismissRequest = { customerDropdownExpanded = false },
                        ) {
                            state.customers.forEach { cust ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                "${cust.customerName}${if (cust.recurring) " ★" else ""}",
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            val meta = listOfNotNull(
                                                cust.ntn.takeIf { it.isNotBlank() }?.let { "Tax ID: $it" },
                                                cust.mobileNumber.takeIf { it.isNotBlank() },
                                            ).joinToString(" • ")
                                            if (meta.isNotBlank()) {
                                                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    },
                                    onClick = {
                                        selectedCustomer = cust
                                        customerDropdownExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    selectedCustomer?.let { cust ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = cust.companyName.ifBlank { cust.customerName },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (cust.recurring) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                                            Text("Recurring Client", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                                if (cust.address.isNotBlank()) {
                                    Text("Address: ${cust.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                val contactLine = listOfNotNull(
                                    cust.ntn.takeIf { it.isNotBlank() }?.let { "Tax ID / NTN: $it" },
                                    cust.email.takeIf { it.isNotBlank() },
                                ).joinToString("  •  ")
                                if (contactLine.isNotBlank()) {
                                    Text(contactLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = issueDate,
                            onValueChange = { issueDate = it },
                            label = { Text(strings.issueDate) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = dueDate,
                            onValueChange = { dueDate = it },
                            label = { Text(strings.dueDate) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Line Items Builder
        item {
            LineItemsBuilderSection(
                lineItems = lineItems,
                catalogItems = state.items.filter { it.isActive },
                onTaxSuggested = { suggestedTax ->
                    if (taxStr == "0" || taxStr.isBlank()) {
                        taxStr = CurrencyFormatter.round2(suggestedTax).toString()
                    }
                },
            )
        }

        // Financials & Multiple Dated Advance Payments
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Financial Summary & Advance Payments", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = discountStr,
                            onValueChange = { discountStr = it },
                            label = { Text("${strings.discount} (PKR)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = taxStr,
                            onValueChange = { taxStr = it },
                            label = { Text("${strings.tax} (PKR)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    HorizontalDivider()
                    Text("Advance Amount Entries (with Dates)", style = MaterialTheme.typography.labelLarge)
                    if (advanceEntries.isNotEmpty()) {
                        advanceEntries.forEachIndexed { idx, entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${CurrencyFormatter.pkr(entry.amount)} on ${PakistanTime.formatDisplayDate(entry.date)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    val details = listOfNotNull(
                                        entry.method.takeIf { it.isNotBlank() },
                                        entry.note.takeIf { it.isNotBlank() },
                                    ).joinToString(" • ")
                                    if (details.isNotBlank()) {
                                        Text(details, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                IconButton(onClick = { advanceEntries.removeAt(idx) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove advance entry", tint = CrimsonUnpaid)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = advanceAmountStr,
                            onValueChange = { advanceAmountStr = it },
                            label = { Text("Advance (PKR)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("invoice_advance_amount_input"),
                        )
                        OutlinedTextField(
                            value = advanceDate,
                            onValueChange = { advanceDate = it },
                            label = { Text("Advance Date") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        ExposedDropdownMenuBox(
                            expanded = methodExpanded,
                            onExpandedChange = { methodExpanded = !methodExpanded },
                            modifier = Modifier.weight(1f),
                        ) {
                            OutlinedTextField(
                                value = paymentMethod,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Method") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = methodExpanded) },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            )
                            ExposedDropdownMenu(expanded = methodExpanded, onDismissRequest = { methodExpanded = false }) {
                                listOf("Cash", "Bank Transfer", "Cheque", "Online Payment", "Other").forEach { m ->
                                    DropdownMenuItem(text = { Text(m) }, onClick = { paymentMethod = m; methodExpanded = false })
                                }
                            }
                        }
                        OutlinedTextField(
                            value = advanceNote,
                            onValueChange = { advanceNote = it },
                            label = { Text("Advance Note") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val amt = advanceAmountStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                            if (amt > 0.001) {
                                advanceEntries.add(
                                    DatedAmountEntry(
                                        amount = CurrencyFormatter.round2(amt),
                                        date = advanceDate.ifBlank { PakistanTime.todayIso() },
                                        method = paymentMethod,
                                        note = advanceNote.trim(),
                                    )
                                )
                                advanceAmountStr = ""
                                advanceNote = ""
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_advance_entry_btn"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Advance Entry")
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    HorizontalDivider()
                    SummaryLineRow(strings.subtotal, CurrencyFormatter.pkr(subtotal))
                    if (discount > 0.001) {
                        SummaryLineRow(strings.discount, "- ${CurrencyFormatter.pkr(discount)}")
                    }
                    if (tax > 0.001) {
                        SummaryLineRow(strings.tax, CurrencyFormatter.pkr(tax))
                    }
                    if (discount > 0.001 || tax > 0.001) {
                        SummaryLineRow(strings.netAmount, CurrencyFormatter.pkr(netAmount))
                    }
                    if (prevBal > 0.001 || prevBal < -0.001) {
                        SummaryLineRow(strings.previousBalance, CurrencyFormatter.pkr(prevBal))
                        SummaryLineRow(strings.total, CurrencyFormatter.pkr(total), bold = true)
                    }
                    if (totalAdvance > 0.001) {
                        SummaryLineRow(strings.advancePayment, CurrencyFormatter.pkr(totalAdvance))
                    }
                    SummaryLineRow(strings.remainingDue, CurrencyFormatter.pkr(remaining), bold = true)
                }
            }
        }

        // Online Payment Screenshot & Transaction ID (TID)
        item {
            PaymentProofCard(
                proofBase64 = paymentProofBase64,
                transactionId = transactionId,
                provider = paymentProofProvider,
                onProofChanged = { b64, tid, prov ->
                    paymentProofBase64 = b64
                    transactionId = tid
                    paymentProofProvider = prov
                },
            )
        }

        // On-Screen Digital Signature Capture before finalizing & sending
        item {
            InvoiceSignatureCard(
                signatureBase64 = signatureBase64,
                signedBy = signedBy,
                signedAt = signedAt,
                savedCompanySignature = state.companySettings.signatureBase64,
                defaultSignerName = state.companySettings.authorizedPerson.ifBlank { "Authorized Signatory" },
                onSignatureChanged = { b64, signer, timestamp ->
                    signatureBase64 = b64
                    signedBy = signer
                    signedAt = timestamp
                    signatureClearedByUser = b64.isBlank()
                },
                onSaveAsDefault = onSaveDefaultSignature,
            )
        }

        // Official Company Stamp (Scan & Clean Background)
        item {
            InvoiceStampCard(
                stampBase64 = stampBase64,
                savedCompanyStamp = state.companySettings.stampBase64,
                onStampChanged = { b64 ->
                    stampBase64 = b64
                    stampClearedByUser = b64.isBlank()
                },
                onSaveAsDefault = onSaveDefaultStamp,
            )
        }

        if (validationError != null) {
            item {
                Text(validationError ?: "", color = CrimsonUnpaid, style = MaterialTheme.typography.bodyMedium)
            }
        }

        item {
            Button(
                onClick = {
                    val cust = selectedCustomer
                    val validLines = lineItems.filter { it.itemName.isNotBlank() && it.quantity > 0.0 }
                    val finalAdvances = buildList {
                        addAll(advanceEntries)
                        if (pendingAdvance > 0.001) {
                            add(
                                DatedAmountEntry(
                                    amount = CurrencyFormatter.round2(pendingAdvance),
                                    date = advanceDate.ifBlank { PakistanTime.todayIso() },
                                    method = paymentMethod,
                                    note = advanceNote.trim(),
                                )
                            )
                        }
                    }
                    when {
                        cust == null -> validationError = "Please select or add a client first."
                        validLines.isEmpty() -> validationError = "Please add at least one item with a name and quantity."
                        else -> {
                            validationError = null
                            onSubmitInvoice(
                                cust,
                                issueDate,
                                dueDate,
                                validLines,
                                discount,
                                tax,
                                finalAdvances,
                                paymentMethod,
                                notes,
                                signatureBase64,
                                signedBy,
                                signedAt,
                                stampBase64,
                                paymentProofBase64,
                                transactionId,
                                if (paymentProofBase64.isNotBlank() || transactionId.isNotBlank()) paymentProofProvider else "",
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_invoice_button"),
            ) {
                Text("Save Invoice")
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showQuickCustomerDialog) {
        QuickCustomerDialog(
            onSave = { cust ->
                onQuickAddCustomer(cust) { newId ->
                    selectedCustomer = cust.copy(id = newId)
                }
                showQuickCustomerDialog = false
            },
            onDismiss = { showQuickCustomerDialog = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuotationFormScreen(
    state: MasWorkspaceData,
    strings: AppStrings,
    editingQuotation: Quotation?,
    editingItems: List<QuotationItem>,
    onQuickAddCustomer: (Customer, (String) -> Unit) -> Unit,
    onSubmitQuotation: (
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
    ) -> Unit,
    onCancel: () -> Unit,
) {
    var selectedCustomer by remember(state.customers, editingQuotation) {
        mutableStateOf(
            if (editingQuotation != null) {
                state.customers.firstOrNull { it.id == editingQuotation.customerId } ?: state.customers.firstOrNull()
            } else {
                state.customers.firstOrNull()
            }
        )
    }
    var customerDropdownExpanded by remember { mutableStateOf(false) }
    var showQuickCustomerDialog by remember { mutableStateOf(false) }

    var quotationDate by remember(editingQuotation) { mutableStateOf(editingQuotation?.quotationDate ?: PakistanTime.todayIso()) }
    var validUntil by remember(editingQuotation) { mutableStateOf(editingQuotation?.validUntil ?: PakistanTime.addDaysIso(30)) }
    var discountStr by remember(editingQuotation) { mutableStateOf(editingQuotation?.discount?.toString() ?: "0") }
    var taxStr by remember(editingQuotation) { mutableStateOf(editingQuotation?.taxAmount?.toString() ?: "0") }
    var status by remember(editingQuotation) { mutableStateOf(editingQuotation?.status ?: "draft") }
    var statusExpanded by remember { mutableStateOf(false) }
    var terms by remember(editingQuotation, state.companySettings) {
        mutableStateOf(editingQuotation?.termsAndConditions?.ifBlank { state.companySettings.termsAndConditions } ?: state.companySettings.termsAndConditions)
    }
    var notes by remember(editingQuotation) { mutableStateOf(editingQuotation?.notes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val lineItems = remember(editingQuotation, editingItems) {
        mutableStateListOf<LineItemDraft>().apply {
            if (editingItems.isNotEmpty()) {
                addAll(editingItems.sortedBy { it.sortOrder }.map {
                    LineItemDraft(it.id, it.catalogItemId, it.itemName, it.description, it.unit, it.unitPrice, it.quantity)
                })
            } else {
                add(LineItemDraft(localKey = UUID.randomUUID().toString(), itemName = "", description = "", unit = "pcs", unitPrice = 0.0, quantity = 1.0))
            }
        }
    }

    val subtotal = lineItems.sumOf { it.lineAmount }
    val discount = discountStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val tax = taxStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val grandTotal = (subtotal - discount + tax).coerceAtLeast(0.0)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(if (editingQuotation == null) strings.newQuotation else "Edit ${editingQuotation.quotationNumber}", style = MaterialTheme.typography.titleLarge)
                    Text("Number auto-assigned (QUO-${PakistanTime.currentYear()}-XXXX)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onCancel) { Text(strings.cancel) }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(strings.billTo, style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { showQuickCustomerDialog = true }) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Quick Add")
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = customerDropdownExpanded,
                        onExpandedChange = { customerDropdownExpanded = !customerDropdownExpanded },
                    ) {
                        OutlinedTextField(
                            value = selectedCustomer?.let { "${it.customerName} (${it.customerCode})" } ?: "Select Customer",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Customer") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerDropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(expanded = customerDropdownExpanded, onDismissRequest = { customerDropdownExpanded = false }) {
                            state.customers.forEach { cust ->
                                DropdownMenuItem(
                                    text = { Text("${cust.customerName} — ${cust.mobileNumber}") },
                                    onClick = {
                                        selectedCustomer = cust
                                        customerDropdownExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = quotationDate,
                            onValueChange = { quotationDate = it },
                            label = { Text("Quotation Date") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = validUntil,
                            onValueChange = { validUntil = it },
                            label = { Text(strings.validUntil) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item {
            LineItemsBuilderSection(
                lineItems = lineItems,
                catalogItems = state.items.filter { it.isActive },
                onTaxSuggested = { suggestedTax ->
                    if (taxStr == "0" || taxStr.isBlank()) {
                        taxStr = CurrencyFormatter.round2(suggestedTax).toString()
                    }
                },
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = discountStr,
                            onValueChange = { discountStr = it },
                            label = { Text("${strings.discount} (PKR)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = taxStr,
                            onValueChange = { taxStr = it },
                            label = { Text("${strings.tax} (PKR)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    ExposedDropdownMenuBox(
                        expanded = statusExpanded,
                        onExpandedChange = { statusExpanded = !statusExpanded },
                    ) {
                        OutlinedTextField(
                            value = status.uppercase(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Quotation Status") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(expanded = statusExpanded, onDismissRequest = { statusExpanded = false }) {
                            listOf("draft", "sent", "pending", "accepted", "rejected").forEach { st ->
                                DropdownMenuItem(text = { Text(st.uppercase()) }, onClick = { status = st; statusExpanded = false })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = terms,
                        onValueChange = { terms = it },
                        label = { Text("Terms & Conditions") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    HorizontalDivider()
                    SummaryLineRow(strings.subtotal, CurrencyFormatter.pkr(subtotal))
                    if (discount > 0.001) {
                        SummaryLineRow(strings.discount, "- ${CurrencyFormatter.pkr(discount)}")
                    }
                    if (tax > 0.001) {
                        SummaryLineRow(strings.tax, CurrencyFormatter.pkr(tax))
                    }
                    SummaryLineRow(strings.grandTotal, CurrencyFormatter.pkr(grandTotal), bold = true)
                }
            }
        }

        if (validationError != null) {
            item { Text(validationError ?: "", color = CrimsonUnpaid) }
        }

        item {
            Button(
                onClick = {
                    val cust = selectedCustomer
                    val validLines = lineItems.filter { it.itemName.isNotBlank() && it.quantity > 0.0 }
                    when {
                        cust == null -> validationError = "Please select or add a customer."
                        validLines.isEmpty() -> validationError = "Please add at least one item."
                        else -> {
                            validationError = null
                            onSubmitQuotation(editingQuotation, cust, quotationDate, validUntil, validLines, discount, tax, status, terms, notes)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_quotation_button"),
            ) {
                Text(if (editingQuotation == null) "Save Quotation" else "Update Quotation")
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showQuickCustomerDialog) {
        QuickCustomerDialog(
            onSave = { cust ->
                onQuickAddCustomer(cust) { newId ->
                    selectedCustomer = cust.copy(id = newId)
                }
                showQuickCustomerDialog = false
            },
            onDismiss = { showQuickCustomerDialog = false },
        )
    }
}

@Composable
private fun LineItemsBuilderSection(
    lineItems: MutableList<LineItemDraft>,
    catalogItems: List<CatalogItem>,
    onTaxSuggested: (Double) -> Unit,
) {
    var pickingForIndex by remember { mutableStateOf<Int?>(null) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Line Items (${lineItems.size})", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    onClick = {
                        lineItems.add(
                            LineItemDraft(localKey = UUID.randomUUID().toString(), itemName = "", description = "", unit = "pcs", unitPrice = 0.0, quantity = 1.0)
                        )
                    },
                    modifier = Modifier.testTag("add_line_item_btn"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Item")
                }
            }

            lineItems.forEachIndexed { index, draft ->
                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Item #${index + 1}", style = MaterialTheme.typography.labelLarge)
                            Row {
                                if (catalogItems.isNotEmpty()) {
                                    TextButton(onClick = { pickingForIndex = index }) {
                                        Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("From Catalog")
                                    }
                                }
                                if (lineItems.size > 1) {
                                    IconButton(onClick = { lineItems.removeAt(index) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove item", tint = CrimsonUnpaid)
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = draft.itemName,
                            onValueChange = { lineItems[index] = draft.copy(itemName = it) },
                            label = { Text("Item Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = draft.description,
                            onValueChange = { lineItems[index] = draft.copy(description = it) },
                            label = { Text("Description") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = if (draft.unitPrice == 0.0) "" else draft.unitPrice.toString(),
                                onValueChange = {
                                    val p = it.toDoubleOrNull() ?: 0.0
                                    lineItems[index] = draft.copy(unitPrice = p)
                                },
                                label = { Text("Price") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = draft.quantity.toString(),
                                onValueChange = {
                                    val q = it.toDoubleOrNull() ?: 1.0
                                    lineItems[index] = draft.copy(quantity = q)
                                },
                                label = { Text("Qty") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(0.7f),
                            )
                            OutlinedTextField(
                                value = draft.unit,
                                onValueChange = { lineItems[index] = draft.copy(unit = it) },
                                label = { Text("Unit") },
                                singleLine = true,
                                modifier = Modifier.weight(0.6f),
                            )
                        }
                        Text(
                            text = "Line Amount: ${CurrencyFormatter.pkr(draft.lineAmount)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    pickingForIndex?.let { idx ->
        AlertDialog(
            onDismissRequest = { pickingForIndex = null },
            title = { Text("Select Item / Service") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(catalogItems.size) { i ->
                        val catItem = catalogItems[i]
                        OutlinedButton(
                            onClick = {
                                lineItems[idx] = lineItems[idx].copy(
                                    catalogItemId = catItem.id,
                                    itemName = catItem.itemName,
                                    description = catItem.description,
                                    unit = catItem.unit,
                                    unitPrice = catItem.salePrice,
                                )
                                if (catItem.taxPercentage > 0.0) {
                                    onTaxSuggested(catItem.salePrice * lineItems[idx].quantity * (catItem.taxPercentage / 100.0))
                                }
                                pickingForIndex = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text("${catItem.itemName} (${catItem.itemCode})", fontWeight = FontWeight.Bold)
                                Text("${CurrencyFormatter.pkr(catItem.salePrice)} / ${catItem.unit}", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickingForIndex = null }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun SummaryLineRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun QuickCustomerDialog(
    onSave: (Customer) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var company by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var taxId by remember { mutableStateOf("") }
    var recurring by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick Add Client") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Client Name *") }, singleLine = true)
                OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company Name") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Mobile / WhatsApp") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Address") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Billing Address") })
                OutlinedTextField(value = taxId, onValueChange = { taxId = it }, label = { Text("Tax ID / NTN") }, singleLine = true)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Save as Recurring Client", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = recurring, onCheckedChange = { recurring = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            Customer(
                                customerName = name.trim(),
                                companyName = company.trim(),
                                mobileNumber = phone.trim(),
                                whatsappNumber = phone.trim(),
                                email = email.trim(),
                                address = address.trim(),
                                ntn = taxId.trim(),
                                recurring = recurring,
                            )
                        )
                    }
                },
            ) { Text("Add Client") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
