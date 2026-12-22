package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.model.Invoice
import com.example.data.model.Quotation
import com.example.data.repository.MasRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.CompanySettingsScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InvoiceFormScreen
import com.example.ui.screens.InvoicesListScreen
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.QuotationFormScreen
import com.example.ui.screens.QuotationsListScreen
import com.example.ui.screens.ReceiptsScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.UserManagementScreen
import com.example.ui.theme.NavyPrimary
import com.example.ui.viewmodel.DemoWorkspaceController
import com.example.ui.viewmodel.MasSessionActions
import com.example.ui.viewmodel.MasViewModel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.PaymentReminderEngine
import com.example.util.ReminderNotificationHelper
import com.example.util.ReminderStage
import com.example.util.StringsProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class AppSection(val route: String, val icon: ImageVector) {
    DASHBOARD("dashboard", Icons.Default.Dashboard),
    NEW_INVOICE("new_invoice", Icons.Default.AddCircle),
    ALL_INVOICES("all_invoices", Icons.AutoMirrored.Filled.ReceiptLong),
    NEW_QUOTATION("new_quotation", Icons.Default.RequestQuote),
    ALL_QUOTATIONS("all_quotations", Icons.Default.Description),
    CUSTOMERS("customers", Icons.Default.People),
    ITEMS("items", Icons.Default.Inventory2),
    PAYMENTS("payments", Icons.Default.Payments),
    REMINDERS("reminders", Icons.Default.NotificationsActive),
    RECEIPTS("receipts", Icons.Default.Receipt),
    REPORTS("reports", Icons.Default.Assessment),
    COMPANY_SETTINGS("company_settings", Icons.Default.Business),
    USER_MANAGEMENT("user_management", Icons.Default.Security),
    BACKUP_RESTORE("backup_restore", Icons.Default.Backup);

    fun title(strings: AppStrings): String = when (this) {
        DASHBOARD -> strings.dashboard
        NEW_INVOICE -> strings.newInvoice
        ALL_INVOICES -> strings.allInvoices
        NEW_QUOTATION -> strings.newQuotation
        ALL_QUOTATIONS -> strings.allQuotations
        CUSTOMERS -> strings.customers
        ITEMS -> strings.itemsAndServices
        PAYMENTS -> strings.payments
        REMINDERS -> strings.reminders
        RECEIPTS -> strings.receipts
        REPORTS -> strings.reports
        COMPANY_SETTINGS -> strings.companySettings
        USER_MANAGEMENT -> strings.userManagement
        BACKUP_RESTORE -> strings.backupRestore
    }
}

@Composable
fun MasAppRoot(
    isDarkTheme: Boolean = false,
    onToggleTheme: (Boolean) -> Unit = {},
    auth: FirebaseAuth = Firebase.auth,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var isDemoMode by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    LaunchedEffect(currentUser) {
        if (currentUser != null) {
            isDemoMode = false
        }
    }

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                val uid = user.uid
                val viewModel: MasViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            MasViewModel(
                                repository = MasRepository(db),
                                currentUserId = uid,
                                userEmail = user.email ?: "",
                                userDisplayName = user.displayName ?: "Owner",
                            )
                        }
                    },
                )
                MasWorkspaceShell(
                    actions = viewModel,
                    accountEmail = user.email ?: "",
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme,
                    onExitSession = {
                        signOut(credentialManager, scope)
                    },
                )
            }
        }
        isDemoMode -> {
            val demoController = remember { DemoWorkspaceController() }
            MasWorkspaceShell(
                actions = demoController,
                accountEmail = "Guest / Demo Mode",
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                onExitSession = { isDemoMode = false },
            )
        }
        else -> {
            AuthScreen(
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                onAuthSuccess = { isDemoMode = false },
                onContinueAsGuest = { isDemoMode = true },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MasWorkspaceShell(
    actions: MasSessionActions,
    accountEmail: String,
    isDarkTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onExitSession: () -> Unit,
) {
    val state by actions.uiState.collectAsStateWithLifecycle()
    val isBusy by actions.isBusy.collectAsStateWithLifecycle()
    val feedback by actions.feedbackMessage.collectAsStateWithLifecycle()

    val strings = remember(state.language) { StringsProvider.forLanguage(state.language) }
    val layoutDir = if (state.language == AppLanguage.UR) LayoutDirection.Rtl else LayoutDirection.Ltr

    val context = LocalContext.current
    var currentSection by remember { mutableStateOf(AppSection.DASHBOARD) }
    var editingQuotation by remember { mutableStateOf<Quotation?>(null) }
    var paymentTargetInvoice by remember { mutableStateOf<Invoice?>(null) }
    var preselectedClientId by remember { mutableStateOf<String?>(null) }
    var notifiedThisSession by remember { mutableStateOf(false) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.isLoading, state.companySettings.remindersEnabled, state.invoices.size) {
        if (!state.isLoading && !notifiedThisSession && state.companySettings.remindersEnabled && state.invoices.isNotEmpty()) {
            val pending = PaymentReminderEngine.computeReminders(
                invoices = state.invoices,
                customers = state.customers,
                company = state.companySettings,
                logs = state.paymentReminders,
            )
            if (pending.isNotEmpty() && ReminderNotificationHelper.hasNotificationPermission(context)) {
                val upcoming = pending.count { it.stage == ReminderStage.BEFORE_DUE }
                val today = pending.count { it.stage == ReminderStage.ON_DUE }
                val overdue = pending.count { it.stage == ReminderStage.OVERDUE }
                ReminderNotificationHelper.postReminderSummary(
                    context = context,
                    upcomingCount = upcoming,
                    dueTodayCount = today,
                    overdueCount = overdue,
                )
            }
            notifiedThisSession = true
        }
    }

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            actions.clearFeedback()
        }
    }

    if (currentSection != AppSection.DASHBOARD) {
        BackHandler {
            editingQuotation = null
            preselectedClientId = null
            currentSection = AppSection.DASHBOARD
        }
    }

    val primaryTabs = listOf(
        AppSection.DASHBOARD,
        AppSection.ALL_INVOICES,
        AppSection.ALL_QUOTATIONS,
        AppSection.CUSTOMERS,
        AppSection.PAYMENTS,
    )

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(modifier = Modifier.width(290.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    ) {
                        Surface(
                            color = NavyPrimary,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = state.companySettings.companyName.ifBlank { "MAS Engineering" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = accountEmail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFBAE6FD),
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        AppSection.entries.forEach { section ->
                            NavigationDrawerItem(
                                label = { Text(section.title(strings)) },
                                icon = { Icon(section.icon, contentDescription = null) },
                                selected = currentSection == section,
                                onClick = {
                                    if (section != AppSection.NEW_QUOTATION) editingQuotation = null
                                    currentSection = section
                                    scope.launch { drawerState.close() }
                                },
                                modifier = Modifier.testTag("drawer_item_${section.route}"),
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        NavigationDrawerItem(
                            label = { Text(if (state.isDemoMode) "Exit Demo / Sign In" else strings.signOut) },
                            icon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null) },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                onExitSession()
                            },
                        )
                    }
                }
            },
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 700.dp

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(currentSection.title(strings), style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${state.companySettings.companyName} • PKT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_drawer_button"),
                                ) {
                                    Icon(Icons.Default.Menu, contentDescription = "Open Menu")
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { onToggleTheme(!isDarkTheme) },
                                    modifier = Modifier.testTag("topbar_theme_toggle"),
                                ) {
                                    Icon(
                                        imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                        contentDescription = if (isDarkTheme) "Switch to Light Theme" else "Switch to Dark Theme",
                                    )
                                }
                                TextButton(
                                    onClick = { actions.toggleLanguage() },
                                    modifier = Modifier.testTag("language_toggle_button"),
                                ) {
                                    Icon(Icons.Default.Translate, contentDescription = "Switch Language", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.languageLabel)
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                        )
                    },
                    bottomBar = {
                        if (!isWide) {
                            NavigationBar {
                                primaryTabs.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentSection == tab,
                                        onClick = { currentSection = tab },
                                        icon = { Icon(tab.icon, contentDescription = tab.title(strings)) },
                                        label = { Text(tab.title(strings), maxLines = 1) },
                                        modifier = Modifier.testTag("bottom_tab_${tab.route}"),
                                    )
                                }
                            }
                        }
                    },
                    contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (isWide) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ) {
                                primaryTabs.forEach { tab ->
                                    NavigationRailItem(
                                        selected = currentSection == tab,
                                        onClick = { currentSection = tab },
                                        icon = { Icon(tab.icon, contentDescription = tab.title(strings)) },
                                        label = { Text(tab.title(strings)) },
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                if (state.isDemoMode) {
                                    Surface(
                                        color = Color(0xFFE0F2FE),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "Guest Demo Mode (Local Preview)",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = NavyPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            TextButton(onClick = onExitSession) {
                                                Text("Sign In to Sync", color = Color(0xFF0284C7), fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                                if (isBusy) {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                                if (state.isLoading) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator()
                                    }
                                } else {
                                    when (currentSection) {
                                        AppSection.DASHBOARD -> DashboardScreen(
                                            state = state,
                                            strings = strings,
                                            onNavigateNewInvoice = { currentSection = AppSection.NEW_INVOICE },
                                            onNavigateNewQuotation = {
                                                editingQuotation = null
                                                currentSection = AppSection.NEW_QUOTATION
                                            },
                                            onNavigateAllInvoices = { currentSection = AppSection.ALL_INVOICES },
                                            onNavigateAllQuotations = { currentSection = AppSection.ALL_QUOTATIONS },
                                            onNavigateCustomers = { currentSection = AppSection.CUSTOMERS },
                                            onNavigatePayments = { currentSection = AppSection.PAYMENTS },
                                        )

                                        AppSection.NEW_INVOICE -> InvoiceFormScreen(
                                            state = state,
                                            strings = strings,
                                            preselectedCustomerId = preselectedClientId,
                                            onQuickAddCustomer = { cust, cb -> actions.saveCustomer(cust, cb) },
                                            onSubmitInvoice = { cust, issue, due, items, disc, tax, advEntries, method, notes, sigB64, signedBy, signedAt, stampB64, proofB64, tid, proofProvider ->
                                                actions.createInvoice(
                                                    customer = cust,
                                                    issueDate = issue,
                                                    dueDate = due,
                                                    items = items,
                                                    discount = disc,
                                                    taxAmount = tax,
                                                    advanceEntries = advEntries,
                                                    paymentMethod = method,
                                                    notes = notes,
                                                    signatureBase64 = sigB64,
                                                    signedBy = signedBy,
                                                    signedAt = signedAt,
                                                    stampBase64 = stampB64,
                                                    paymentProofBase64 = proofB64,
                                                    transactionId = tid,
                                                    paymentProofProvider = proofProvider,
                                                ) {
                                                    preselectedClientId = null
                                                    currentSection = AppSection.ALL_INVOICES
                                                }
                                            },
                                            onSaveDefaultSignature = { b64, signer ->
                                                actions.saveCompanySettings(
                                                    state.companySettings.copy(
                                                        signatureBase64 = b64,
                                                        authorizedPerson = signer,
                                                    ),
                                                )
                                            },
                                            onSaveDefaultStamp = { b64 ->
                                                actions.saveCompanySettings(
                                                    state.companySettings.copy(
                                                        stampBase64 = b64,
                                                        autoAttachStamp = true,
                                                    ),
                                                )
                                            },
                                            onCancel = {
                                                preselectedClientId = null
                                                currentSection = AppSection.ALL_INVOICES
                                            },
                                        )

                                        AppSection.ALL_INVOICES -> InvoicesListScreen(
                                            state = state,
                                            strings = strings,
                                            onCreateNew = {
                                                preselectedClientId = null
                                                currentSection = AppSection.NEW_INVOICE
                                            },
                                            onRecordPaymentForInvoice = { inv ->
                                                paymentTargetInvoice = inv
                                                currentSection = AppSection.PAYMENTS
                                            },
                                            onRecordAdvance = { inv, amt, advDate, method, note ->
                                                actions.recordAdvance(inv.id, amt, advDate, method, note)
                                            },
                                            onSaveInvoiceSignature = { inv, b64, signer, ts ->
                                                actions.updateInvoiceSignature(inv.id, b64, signer, ts)
                                            },
                                            onSaveInvoiceStamp = { inv, b64 ->
                                                actions.updateInvoiceStamp(inv.id, b64)
                                            },
                                            onSaveInvoicePaymentProof = { inv, b64, tid, prov ->
                                                actions.updateInvoicePaymentProof(inv.id, b64, tid, prov)
                                            },
                                            onOpenReminders = {
                                                currentSection = AppSection.REMINDERS
                                            },
                                            onSaveCompanySettings = { actions.saveCompanySettings(it) },
                                            onDeleteInvoice = { actions.deleteInvoice(it) },
                                        )

                                        AppSection.NEW_QUOTATION -> {
                                            val editQ = editingQuotation
                                            val editItems = if (editQ != null) {
                                                state.quotationItems.filter { it.quotationId == editQ.id }
                                            } else {
                                                emptyList()
                                            }
                                            QuotationFormScreen(
                                                state = state,
                                                strings = strings,
                                                editingQuotation = editQ,
                                                editingItems = editItems,
                                                onQuickAddCustomer = { cust, cb -> actions.saveCustomer(cust, cb) },
                                                onSubmitQuotation = { existing, cust, qDate, vDate, items, disc, tax, status, terms, notes ->
                                                    actions.saveQuotation(existing, cust, qDate, vDate, items, disc, tax, status, terms, notes) {
                                                        editingQuotation = null
                                                        currentSection = AppSection.ALL_QUOTATIONS
                                                    }
                                                },
                                                onCancel = {
                                                    editingQuotation = null
                                                    currentSection = AppSection.ALL_QUOTATIONS
                                                },
                                            )
                                        }

                                        AppSection.ALL_QUOTATIONS -> QuotationsListScreen(
                                            state = state,
                                            strings = strings,
                                            onCreateNew = {
                                                editingQuotation = null
                                                currentSection = AppSection.NEW_QUOTATION
                                            },
                                            onEditQuotation = { q ->
                                                editingQuotation = q
                                                currentSection = AppSection.NEW_QUOTATION
                                            },
                                            onConvertToInvoice = { q ->
                                                actions.convertQuotationToInvoice(q) {
                                                    currentSection = AppSection.ALL_INVOICES
                                                }
                                            },
                                            onUpdateStatus = { q, st -> actions.updateQuotationStatus(q, st) },
                                            onSaveCompanySettings = { actions.saveCompanySettings(it) },
                                            onDeleteQuotation = { actions.deleteQuotation(it) },
                                        )

                                        AppSection.CUSTOMERS -> CustomersScreen(
                                            state = state,
                                            strings = strings,
                                            onSaveCustomer = { actions.saveCustomer(it) },
                                            onDeleteCustomer = { actions.deleteCustomer(it) },
                                            onCreateInvoiceForClient = { cust ->
                                                preselectedClientId = cust.id
                                                currentSection = AppSection.NEW_INVOICE
                                            },
                                        )

                                        AppSection.ITEMS -> CatalogScreen(
                                            state = state,
                                            strings = strings,
                                            onSaveCategory = { actions.saveCategory(it) },
                                            onDeleteCategory = { actions.deleteCategory(it) },
                                            onSaveItem = { actions.saveCatalogItem(it) },
                                            onDeleteItem = { actions.deleteCatalogItem(it) },
                                        )

                                        AppSection.PAYMENTS -> PaymentsScreen(
                                            state = state,
                                            strings = strings,
                                            preselectedInvoice = paymentTargetInvoice,
                                            onClearPreselectedInvoice = { paymentTargetInvoice = null },
                                            onRecordPayment = { invId, amt, method, date, refNo, notes ->
                                                actions.recordPayment(invId, amt, method, date, refNo, notes)
                                            },
                                        )

                                        AppSection.REMINDERS -> RemindersScreen(
                                            state = state,
                                            strings = strings,
                                            onSaveReminderSettings = { enabled, daysBefore, daysAfter, emailEnabled, whatsappEnabled, emailTpl, waTpl ->
                                                actions.saveReminderSettings(
                                                    enabled = enabled,
                                                    daysBefore = daysBefore,
                                                    daysAfter = daysAfter,
                                                    emailEnabled = emailEnabled,
                                                    whatsappEnabled = whatsappEnabled,
                                                    emailTemplate = emailTpl,
                                                    whatsappTemplate = waTpl,
                                                )
                                            },
                                            onRecordReminderLog = { actions.recordReminderLog(it) },
                                            onDeleteReminderLog = { actions.deleteReminderLog(it) },
                                        )

                                        AppSection.RECEIPTS -> ReceiptsScreen(
                                            state = state,
                                            strings = strings,
                                        )

                                        AppSection.REPORTS -> ReportsScreen(
                                            state = state,
                                            strings = strings,
                                        )

                                        AppSection.COMPANY_SETTINGS -> CompanySettingsScreen(
                                            state = state,
                                            strings = strings,
                                            onSaveSettings = { actions.saveCompanySettings(it) },
                                        )

                                        AppSection.USER_MANAGEMENT -> UserManagementScreen(
                                            state = state,
                                            strings = strings,
                                            onSwitchRolePreview = { actions.switchActiveRolePreview(it) },
                                            onSaveRole = { actions.saveRole(it) },
                                            onDeleteRole = { actions.deleteRole(it) },
                                        )

                                        AppSection.BACKUP_RESTORE -> BackupRestoreScreen(
                                            state = state,
                                            strings = strings,
                                            onSaveCloudBackupConfig = { enabled, freq, days ->
                                                actions.updateCloudBackupConfig(enabled, freq, days)
                                            },
                                            onTriggerCloudBackup = { actions.triggerCloudBackup("manual_cloud") },
                                            onRestoreCloudBackup = { actions.restoreCloudBackup(it) },
                                            onDeleteCloudBackup = { actions.deleteCloudBackup(it) },
                                            onExportBackup = { cb -> actions.exportBackup(cb) },
                                            onRestoreBackup = { json -> actions.restoreBackup(json) },
                                        )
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
