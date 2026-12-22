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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogItem
import com.example.data.model.Category
import com.example.data.model.Customer
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchBarField
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CrimsonUnpaid
import com.example.ui.theme.EmeraldPaid
import com.example.ui.viewmodel.MasWorkspaceData
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import com.example.util.PakistanTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(
    state: MasWorkspaceData,
    strings: AppStrings,
    onSaveCustomer: (Customer) -> Unit,
    onDeleteCustomer: (Customer) -> Unit,
    onCreateInvoiceForClient: (Customer) -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("all") } // all, recurring, balance
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var confirmDelete by remember { mutableStateOf<Customer?>(null) }

    val filtered = remember(state.customers, query, filterMode) {
        state.customers.filter { c ->
            val matchesFilter = when (filterMode) {
                "recurring" -> c.recurring
                "balance" -> c.previousBalance > 0.01
                else -> true
            }
            val matchesQuery = query.isBlank() ||
                c.customerName.contains(query, ignoreCase = true) ||
                c.companyName.contains(query, ignoreCase = true) ||
                c.customerCode.contains(query, ignoreCase = true) ||
                c.ntn.contains(query, ignoreCase = true) ||
                c.address.contains(query, ignoreCase = true) ||
                c.mobileNumber.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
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
            Text("${strings.customers} (${state.customers.size})", style = MaterialTheme.typography.titleLarge)
            if (state.activeRole.canManageCustomers) {
                Button(
                    onClick = {
                        editingCustomer = null
                        showForm = true
                    },
                    modifier = Modifier.testTag("add_customer_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Client")
                }
            }
        }

        SearchBarField(
            query = query,
            onQueryChange = { query = it },
            placeholder = "Search client name, address, Tax ID / NTN, or phone...",
            testTag = "customers_search_input",
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = filterMode == "all",
                onClick = { filterMode = "all" },
                label = { Text("All (${state.customers.size})") },
            )
            FilterChip(
                selected = filterMode == "recurring",
                onClick = { filterMode = "recurring" },
                label = { Text("Recurring (${state.customers.count { it.recurring }})") },
            )
            FilterChip(
                selected = filterMode == "balance",
                onClick = { filterMode = "balance" },
                label = { Text("With Balance (${state.customers.count { it.previousBalance > 0.01 }})") },
            )
        }

        if (filtered.isEmpty()) {
            EmptyStateCard(
                title = "No Clients Found",
                subtitle = "Save recurring clients with their billing address and Tax ID / NTN for instant invoice creation.",
                icon = Icons.Default.People,
                actionLabel = if (state.activeRole.canManageCustomers) "Add Client" else null,
                onAction = if (state.activeRole.canManageCustomers) {
                    { editingCustomer = null; showForm = true }
                } else null,
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filtered, key = { it.id }) { cust ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedCustomer = cust }
                            .testTag("customer_card_${cust.customerCode}"),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(cust.customerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        if (cust.recurring) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(6.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                ) {
                                                    Icon(Icons.Default.Repeat, contentDescription = null, modifier = Modifier.size(11.dp), tint = MaterialTheme.colorScheme.primary)
                                                    Text("RECURRING", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                    val sub = listOfNotNull(
                                        cust.customerCode.takeIf { it.isNotBlank() },
                                        cust.companyName.takeIf { it.isNotBlank() },
                                    ).joinToString(" • ")
                                    if (sub.isNotBlank()) {
                                        Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (state.activeRole.canManageCustomers) {
                                    Row {
                                        IconButton(onClick = { editingCustomer = cust; showForm = true }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit client")
                                        }
                                        IconButton(onClick = { confirmDelete = cust }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete client", tint = CrimsonUnpaid)
                                        }
                                    }
                                }
                            }
                            if (cust.address.isNotBlank()) {
                                Text(
                                    "Address: ${cust.address}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                listOfNotNull(
                                    "Tax ID / NTN: ${cust.ntn.ifBlank { "-" }}",
                                    cust.mobileNumber.takeIf { it.isNotBlank() },
                                    "Invoices: ${cust.totalInvoices}",
                                ).joinToString("  •  "),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        "Paid: ${CurrencyFormatter.pkr(cust.totalPayments)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldPaid,
                                    )
                                    Text(
                                        "Balance: ${CurrencyFormatter.pkr(cust.previousBalance)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (cust.previousBalance > 0.01) CrimsonUnpaid else EmeraldPaid,
                                    )
                                }
                                if (state.activeRole.canManageInvoices) {
                                    OutlinedButton(
                                        onClick = { onCreateInvoiceForClient(cust) },
                                        modifier = Modifier.testTag("new_invoice_for_${cust.customerCode}"),
                                    ) {
                                        Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Invoice")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        CustomerFormDialog(
            initial = editingCustomer,
            onSave = {
                onSaveCustomer(it)
                showForm = false
            },
            onDismiss = { showForm = false },
        )
    }

    selectedCustomer?.let { cust ->
        CustomerDetailSheet(
            customer = cust,
            state = state,
            onDismiss = { selectedCustomer = null },
        )
    }

    confirmDelete?.let { cust ->
        ConfirmationDialog(
            title = "Delete Customer?",
            message = "Remove ${cust.customerName} (${cust.customerCode})?",
            onConfirm = {
                onDeleteCustomer(cust)
                confirmDelete = null
            },
            onDismiss = { confirmDelete = null },
        )
    }
}

@Composable
private fun CustomerFormDialog(
    initial: Customer?,
    onSave: (Customer) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.customerName ?: "") }
    var company by remember { mutableStateOf(initial?.companyName ?: "") }
    var contactPerson by remember { mutableStateOf(initial?.contactPerson ?: "") }
    var mobile by remember { mutableStateOf(initial?.mobileNumber ?: "") }
    var whatsapp by remember { mutableStateOf(initial?.whatsappNumber ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var ntn by remember { mutableStateOf(initial?.ntn ?: "") }
    var recurring by remember { mutableStateOf(initial?.recurring ?: true) }
    var prevBalStr by remember { mutableStateOf((initial?.previousBalance ?: 0.0).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Client" else "Edit ${initial.customerCode}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Client Name *") }, singleLine = true, modifier = Modifier.testTag("customer_name_input"))
                OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company Name") }, singleLine = true)
                OutlinedTextField(value = contactPerson, onValueChange = { contactPerson = it }, label = { Text("Contact Person") }, singleLine = true)
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile Number") }, singleLine = true, modifier = Modifier.testTag("customer_mobile_input"))
                OutlinedTextField(value = whatsapp, onValueChange = { whatsapp = it }, label = { Text("WhatsApp Number") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Address") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Billing Address") })
                OutlinedTextField(value = ntn, onValueChange = { ntn = it }, label = { Text("Tax ID / NTN") }, singleLine = true, modifier = Modifier.testTag("customer_tax_id_input"))
                OutlinedTextField(
                    value = prevBalStr,
                    onValueChange = { prevBalStr = it },
                    label = { Text("Previous / Opening Balance (PKR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Recurring Client", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Highlight in invoice client picker", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = recurring, onCheckedChange = { recurring = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            (initial ?: Customer()).copy(
                                customerName = name.trim(),
                                companyName = company.trim(),
                                contactPerson = contactPerson.trim(),
                                mobileNumber = mobile.trim(),
                                whatsappNumber = whatsapp.trim().ifBlank { mobile.trim() },
                                email = email.trim(),
                                address = address.trim(),
                                ntn = ntn.trim(),
                                recurring = recurring,
                                previousBalance = prevBalStr.toDoubleOrNull() ?: 0.0,
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_customer_button"),
            ) { Text("Save Client") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerDetailSheet(
    customer: Customer,
    state: MasWorkspaceData,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by remember { mutableIntStateOf(0) }
    val custInvoices = remember(state.invoices, customer.id) { state.invoices.filter { it.customerId == customer.id } }
    val custQuotes = remember(state.quotations, customer.id) { state.quotations.filter { it.customerId == customer.id } }
    val custPayments = remember(state.payments, customer.id) { state.payments.filter { it.customerId == customer.id } }
    val custLedger = remember(state.ledgerEntries, customer.id) { state.ledgerEntries.filter { it.customerId == customer.id } }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(customer.customerName, style = MaterialTheme.typography.titleLarge)
                    Text("${customer.customerCode} • ${customer.companyName.ifBlank { customer.mobileNumber }}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close") }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(10.dp)) {
                        Text("Total Invoices", style = MaterialTheme.typography.labelSmall)
                        Text("${custInvoices.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(10.dp)) {
                        Text("Balance", style = MaterialTheme.typography.labelSmall)
                        Text(CurrencyFormatter.pkr(customer.previousBalance), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }

            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Ledger (${custLedger.size})") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Invoices (${custInvoices.size})") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Quotes (${custQuotes.size})") })
                Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("Payments (${custPayments.size})") })
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (tab) {
                    0 -> items(custLedger, key = { it.id }) { entry ->
                        Card(shape = RoundedCornerShape(10.dp)) {
                            Column(Modifier.padding(10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(entry.referenceNumber, fontWeight = FontWeight.Bold)
                                    Text(PakistanTime.formatDisplayDate(entry.entryDate), style = MaterialTheme.typography.labelSmall)
                                }
                                Text(entry.description, style = MaterialTheme.typography.bodyMedium)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Dr: ${CurrencyFormatter.pkr(entry.debitAmount)} | Cr: ${CurrencyFormatter.pkr(entry.creditAmount)}", style = MaterialTheme.typography.labelSmall)
                                    Text("Bal: ${CurrencyFormatter.pkr(entry.runningBalance)}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    1 -> items(custInvoices, key = { it.id }) { inv ->
                        Card(shape = RoundedCornerShape(10.dp)) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(inv.invoiceNumber, fontWeight = FontWeight.Bold)
                                    Text("${inv.issueDate} • Total: ${CurrencyFormatter.pkr(inv.totalAmount)}", style = MaterialTheme.typography.bodyMedium)
                                }
                                StatusBadge(inv.paymentStatus)
                            }
                        }
                    }
                    2 -> items(custQuotes, key = { it.id }) { q ->
                        Card(shape = RoundedCornerShape(10.dp)) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(q.quotationNumber, fontWeight = FontWeight.Bold)
                                    Text("${q.quotationDate} • ${CurrencyFormatter.pkr(q.grandTotal)}", style = MaterialTheme.typography.bodyMedium)
                                }
                                StatusBadge(q.status)
                            }
                        }
                    }
                    3 -> items(custPayments, key = { it.id }) { p ->
                        Card(shape = RoundedCornerShape(10.dp)) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(p.receiptNumber, fontWeight = FontWeight.Bold)
                                    Text("${p.paymentDate} • ${p.paymentMethod} (${p.invoiceNumber})", style = MaterialTheme.typography.bodyMedium)
                                }
                                Text(CurrencyFormatter.pkr(p.amount), fontWeight = FontWeight.Bold, color = EmeraldPaid)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun CatalogScreen(
    state: MasWorkspaceData,
    strings: AppStrings,
    onSaveCategory: (Category) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onSaveItem: (CatalogItem) -> Unit,
    onDeleteItem: (CatalogItem) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf("all") }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<CatalogItem?>(null) }
    var showItemDialog by remember { mutableStateOf(false) }
    var confirmDeleteItem by remember { mutableStateOf<CatalogItem?>(null) }

    val filteredItems = remember(state.items, query, selectedCategoryId) {
        state.items.filter { item ->
            val matchQuery = query.isBlank() ||
                item.itemName.contains(query, ignoreCase = true) ||
                item.itemCode.contains(query, ignoreCase = true) ||
                item.description.contains(query, ignoreCase = true)
            val matchCat = selectedCategoryId == "all" || item.categoryId == selectedCategoryId
            matchQuery && matchCat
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
            Text(strings.itemsAndServices, style = MaterialTheme.typography.titleLarge)
            if (state.activeRole.canManageItems) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { showCategoryDialog = true }) {
                        Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Categories")
                    }
                    Button(
                        onClick = { editingItem = null; showItemDialog = true },
                        modifier = Modifier.testTag("add_catalog_item_btn"),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }
        }

        SearchBarField(
            query = query,
            onQueryChange = { query = it },
            placeholder = "Search item code, name, or service...",
            testTag = "catalog_search_input",
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selectedCategoryId == "all",
                onClick = { selectedCategoryId = "all" },
                label = { Text("All (${state.items.size})") },
            )
            state.categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategoryId == cat.id,
                    onClick = { selectedCategoryId = cat.id },
                    label = { Text(cat.name) },
                )
            }
        }

        if (filteredItems.isEmpty()) {
            EmptyStateCard(
                title = "No Items or Services",
                subtitle = "Create categories and engineering items/services to auto-populate invoices and quotations.",
                icon = Icons.Default.Inventory2,
                actionLabel = if (state.activeRole.canManageItems) "Add Item / Service" else null,
                onAction = if (state.activeRole.canManageItems) {
                    { editingItem = null; showItemDialog = true }
                } else null,
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filteredItems, key = { it.id }) { item ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${item.itemName} (${item.itemCode})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${item.categoryName.ifBlank { "General" }} • Unit: ${item.unit} • Tax: ${item.taxPercentage}%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusBadge(if (item.isActive) "Active" else "Inactive")
                            }
                            if (item.description.isNotBlank()) {
                                Text(item.description, style = MaterialTheme.typography.bodyMedium)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Sale: ${CurrencyFormatter.pkr(item.salePrice)}  |  Cost: ${CurrencyFormatter.pkr(item.purchasePrice)}",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                if (state.activeRole.canManageItems) {
                                    Row {
                                        IconButton(onClick = { editingItem = item; showItemDialog = true }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit item")
                                        }
                                        IconButton(onClick = { confirmDeleteItem = item }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete item", tint = CrimsonUnpaid)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCategoryDialog) {
        CategoriesManagerDialog(
            categories = state.categories,
            onSave = onSaveCategory,
            onDelete = onDeleteCategory,
            onDismiss = { showCategoryDialog = false },
        )
    }

    if (showItemDialog) {
        CatalogItemDialog(
            initial = editingItem,
            categories = state.categories,
            onSave = {
                onSaveItem(it)
                showItemDialog = false
            },
            onDismiss = { showItemDialog = false },
        )
    }

    confirmDeleteItem?.let { item ->
        ConfirmationDialog(
            title = "Delete Item?",
            message = "Delete ${item.itemName} (${item.itemCode}) from catalog?",
            onConfirm = {
                onDeleteItem(item)
                confirmDeleteItem = null
            },
            onDismiss = { confirmDeleteItem = null },
        )
    }
}

@Composable
private fun CategoriesManagerDialog(
    categories: List<Category>,
    onSave: (Category) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var catName by remember { mutableStateOf("") }
    var catDesc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage Categories") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = catName, onValueChange = { catName = it }, label = { Text("Category Name") }, singleLine = true)
                OutlinedTextField(value = catDesc, onValueChange = { catDesc = it }, label = { Text("Description") }, singleLine = true)
                Button(
                    onClick = {
                        if (catName.isNotBlank()) {
                            onSave(Category(name = catName.trim(), description = catDesc.trim()))
                            catName = ""
                            catDesc = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Create Category") }
                HorizontalDivider()
                LazyColumn(modifier = Modifier.height(180.dp)) {
                    items(categories, key = { it.id }) { cat ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(cat.name, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onDelete(cat.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete category", tint = CrimsonUnpaid)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogItemDialog(
    initial: CatalogItem?,
    categories: List<Category>,
    onSave: (CatalogItem) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.itemName ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var selectedCat by remember { mutableStateOf(categories.firstOrNull { it.id == initial?.categoryId }) }
    var catExpanded by remember { mutableStateOf(false) }
    var unit by remember { mutableStateOf(initial?.unit ?: "pcs") }
    var purchaseStr by remember { mutableStateOf((initial?.purchasePrice ?: 0.0).toString()) }
    var saleStr by remember { mutableStateOf((initial?.salePrice ?: 0.0).toString()) }
    var taxStr by remember { mutableStateOf((initial?.taxPercentage ?: 0.0).toString()) }
    var isActive by remember { mutableStateOf(initial?.isActive ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Item / Service" else "Edit ${initial.itemCode}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Item / Service Name *") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                    OutlinedTextField(
                        value = selectedCat?.name ?: initial?.categoryName?.ifBlank { "General" } ?: "General",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(text = { Text(cat.name) }, onClick = { selectedCat = cat; catExpanded = false })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        value = taxStr,
                        onValueChange = { taxStr = it },
                        label = { Text("Tax %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = purchaseStr,
                        onValueChange = { purchaseStr = it },
                        label = { Text("Purchase Price") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = saleStr,
                        onValueChange = { saleStr = it },
                        label = { Text("Sale Price") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Active in Catalog")
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            (initial ?: CatalogItem()).copy(
                                itemName = name.trim(),
                                description = desc.trim(),
                                categoryId = selectedCat?.id ?: initial?.categoryId ?: "",
                                categoryName = selectedCat?.name ?: initial?.categoryName ?: "General",
                                unit = unit.trim().ifBlank { "pcs" },
                                purchasePrice = purchaseStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                salePrice = saleStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                taxPercentage = taxStr.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0,
                                isActive = isActive,
                            )
                        )
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
