package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PaymentReminderLog
import com.example.ui.theme.AmberPartial
import com.example.ui.theme.AmberPartialBg
import com.example.ui.theme.CrimsonUnpaid
import com.example.ui.theme.CrimsonUnpaidBg
import com.example.ui.theme.CyanHighlight
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.EmeraldPaidBg
import com.example.ui.viewmodel.MasWorkspaceData
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import com.example.util.PakistanTime
import com.example.util.PaymentReminderEngine
import com.example.util.PdfGenerator
import com.example.util.PendingPaymentReminder
import com.example.util.ReminderNotificationHelper
import com.example.util.ReminderStage

private enum class ReminderTab(val label: String, val tag: String) {
    ALL("All Due", "reminder_tab_all"),
    BEFORE_DUE("Before Due", "reminder_tab_before"),
    ON_DUE("Due Today", "reminder_tab_today"),
    OVERDUE("Overdue", "reminder_tab_overdue"),
    HISTORY("Sent History", "reminder_tab_history"),
}

@Composable
fun RemindersScreen(
    state: MasWorkspaceData,
    strings: AppStrings,
    onSaveReminderSettings: (
        enabled: Boolean,
        daysBefore: Long,
        daysAfter: Long,
        emailEnabled: Boolean,
        whatsappEnabled: Boolean,
        emailTemplate: String,
        whatsappTemplate: String,
    ) -> Unit,
    onRecordReminderLog: (PaymentReminderLog) -> Unit,
    onDeleteReminderLog: (String) -> Unit,
) {
    val context = LocalContext.current
    val company = state.companySettings
    val todayIso = remember { PakistanTime.todayIso() }

    var hasNotifPermission by remember {
        mutableStateOf(ReminderNotificationHelper.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPermission = granted
        val msg = if (granted) {
            "Device payment reminder alerts enabled"
        } else {
            "Notification permission denied — reminders remain visible here"
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    var selectedTab by remember { mutableStateOf(ReminderTab.ALL) }
    var settingsExpanded by remember { mutableStateOf(false) }

    // Local editable state synced when settings load/change
    var enabled by remember(company.remindersEnabled) { mutableStateOf(company.remindersEnabled) }
    var daysBeforeText by remember(company.reminderDaysBefore) { mutableStateOf(company.reminderDaysBefore.toString()) }
    var daysAfterText by remember(company.reminderDaysAfter) { mutableStateOf(company.reminderDaysAfter.toString()) }
    var emailEnabled by remember(company.reminderEmailEnabled) { mutableStateOf(company.reminderEmailEnabled) }
    var whatsappEnabled by remember(company.reminderWhatsappEnabled) { mutableStateOf(company.reminderWhatsappEnabled) }
    var emailTemplate by remember(company.reminderEmailTemplate) {
        mutableStateOf(company.reminderEmailTemplate.ifBlank { PaymentReminderEngine.DEFAULT_EMAIL_TEMPLATE })
    }
    var whatsappTemplate by remember(company.reminderWhatsappTemplate) {
        mutableStateOf(company.reminderWhatsappTemplate.ifBlank { PaymentReminderEngine.DEFAULT_WHATSAPP_TEMPLATE })
    }

    val allReminders = remember(state.invoices, state.customers, company, state.paymentReminders, todayIso) {
        PaymentReminderEngine.computeReminders(
            invoices = state.invoices,
            customers = state.customers,
            company = company,
            logs = state.paymentReminders,
            todayIso = todayIso,
        )
    }

    val dismissedTodayInvoiceIds = remember(state.paymentReminders, todayIso) {
        state.paymentReminders
            .filter { it.status == "dismissed" && it.reminderDate == todayIso }
            .map { it.invoiceId }
            .toSet()
    }

    val activeReminders = remember(allReminders, dismissedTodayInvoiceIds) {
        allReminders.filterNot { it.invoice.id in dismissedTodayInvoiceIds }
    }

    val overdueCount = activeReminders.count { it.stage == ReminderStage.OVERDUE }
    val dueTodayCount = activeReminders.count { it.stage == ReminderStage.ON_DUE }
    val upcomingCount = activeReminders.count { it.stage == ReminderStage.BEFORE_DUE }
    val sentTodayCount = state.paymentReminders.count { it.reminderDate == todayIso && it.status == "sent" }

    val filteredReminders = remember(activeReminders, selectedTab) {
        when (selectedTab) {
            ReminderTab.ALL -> activeReminders
            ReminderTab.BEFORE_DUE -> activeReminders.filter { it.stage == ReminderStage.BEFORE_DUE }
            ReminderTab.ON_DUE -> activeReminders.filter { it.stage == ReminderStage.ON_DUE }
            ReminderTab.OVERDUE -> activeReminders.filter { it.stage == ReminderStage.OVERDUE }
            ReminderTab.HISTORY -> emptyList()
        }
    }

    val sortedHistory = remember(state.paymentReminders) {
        state.paymentReminders.sortedWith(
            compareByDescending<PaymentReminderLog> { it.reminderDate }
                .thenByDescending { it.createdAt?.seconds ?: 0L },
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Summary strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReminderStatTile(
                        label = "Overdue",
                        count = overdueCount,
                        accentColor = CrimsonUnpaid,
                        bgColor = CrimsonUnpaidBg,
                        modifier = Modifier.weight(1f),
                    )
                    ReminderStatTile(
                        label = "Due Today",
                        count = dueTodayCount,
                        accentColor = AmberPartial,
                        bgColor = AmberPartialBg,
                        modifier = Modifier.weight(1f),
                    )
                    ReminderStatTile(
                        label = "Upcoming",
                        count = upcomingCount,
                        accentColor = CyanHighlight,
                        bgColor = Color(0xFFE0F2FE),
                        modifier = Modifier.weight(1f),
                    )
                    ReminderStatTile(
                        label = "Sent Today",
                        count = sentTodayCount,
                        accentColor = EmeraldPaid,
                        bgColor = EmeraldPaidBg,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Device notification status banner
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (hasNotifPermission) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    } else {
                        AmberPartialBg.copy(alpha = 0.7f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (hasNotifPermission) MaterialTheme.colorScheme.outlineVariant else AmberPartial.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (hasNotifPermission) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                                contentDescription = null,
                                tint = if (hasNotifPermission) MaterialTheme.colorScheme.primary else AmberPartial,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (hasNotifPermission) "Device Alerts Active" else "Enable Payment Alert Notifications",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasNotifPermission) MaterialTheme.colorScheme.onSurface else Color(0xFF78350F),
                                )
                                Text(
                                    text = if (hasNotifPermission) {
                                        "Upcoming and overdue invoices are checked automatically when you open the app."
                                    } else {
                                        "Allow notifications to receive alerts before and after invoice due dates."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (hasNotifPermission) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFF92400E),
                                )
                            }
                            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Button(
                                    onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    modifier = Modifier.testTag("enable_reminder_alerts_button"),
                                ) {
                                    Text("Enable")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        val posted = ReminderNotificationHelper.postReminderSummary(
                                            context = context,
                                            upcomingCount = upcomingCount,
                                            dueTodayCount = dueTodayCount,
                                            overdueCount = overdueCount,
                                        )
                                        val feedback = if (posted) {
                                            "Reminder summary alert posted"
                                        } else {
                                            "No pending reminders to notify right now"
                                        }
                                        Toast.makeText(context, feedback, Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.testTag("test_reminder_alert_button"),
                                ) {
                                    Text("Test Alert")
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Reminders are detected automatically on-device and open your Email or WhatsApp app prefilled with the PDF invoice ready for you to send.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Expandable automation rules card
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column {
                                    Text(
                                        text = "Reminder Schedule & Templates",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "${company.reminderDaysBefore}d before • ${company.reminderDaysAfter}d after • " +
                                            if (company.remindersEnabled) "Active" else "Paused",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            TextButton(
                                onClick = { settingsExpanded = !settingsExpanded },
                                modifier = Modifier.testTag("toggle_reminder_settings_button"),
                            ) {
                                Text(if (settingsExpanded) "Hide" else "Configure")
                                Icon(
                                    imageVector = if (settingsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                )
                            }
                        }

                        AnimatedVisibility(visible = settingsExpanded) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                HorizontalDivider()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Enable Automatic Reminder Detection", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = enabled,
                                        onCheckedChange = { enabled = it },
                                        modifier = Modifier.testTag("reminder_enabled_switch"),
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OutlinedTextField(
                                        value = daysBeforeText,
                                        onValueChange = { daysBeforeText = it.filter(Char::isDigit).take(2) },
                                        label = { Text("Days Before Due") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("reminder_days_before_input"),
                                    )
                                    OutlinedTextField(
                                        value = daysAfterText,
                                        onValueChange = { daysAfterText = it.filter(Char::isDigit).take(2) },
                                        label = { Text("Follow-up Days After") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("reminder_days_after_input"),
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text("Email Channel", style = MaterialTheme.typography.bodyMedium)
                                        Switch(
                                            checked = emailEnabled,
                                            onCheckedChange = { emailEnabled = it },
                                            modifier = Modifier.testTag("reminder_email_switch"),
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text("WhatsApp", style = MaterialTheme.typography.bodyMedium)
                                        Switch(
                                            checked = whatsappEnabled,
                                            onCheckedChange = { whatsappEnabled = it },
                                            modifier = Modifier.testTag("reminder_whatsapp_switch"),
                                        )
                                    }
                                }

                                Text(
                                    text = "Placeholders: {customer}, {invoice}, {amount}, {dueDate}, {status}, {days}, {company}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )

                                OutlinedTextField(
                                    value = emailTemplate,
                                    onValueChange = { emailTemplate = it },
                                    label = { Text("Email Message Template") },
                                    minLines = 3,
                                    maxLines = 6,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("reminder_email_template_input"),
                                )

                                OutlinedTextField(
                                    value = whatsappTemplate,
                                    onValueChange = { whatsappTemplate = it },
                                    label = { Text("WhatsApp Message Template") },
                                    minLines = 2,
                                    maxLines = 5,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("reminder_whatsapp_template_input"),
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(
                                        onClick = {
                                            emailTemplate = PaymentReminderEngine.DEFAULT_EMAIL_TEMPLATE
                                            whatsappTemplate = PaymentReminderEngine.DEFAULT_WHATSAPP_TEMPLATE
                                        },
                                    ) {
                                        Text("Reset Templates")
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            val before = daysBeforeText.toLongOrNull()?.coerceIn(0L, 60L) ?: 3L
                                            val after = daysAfterText.toLongOrNull()?.coerceIn(0L, 90L) ?: 3L
                                            onSaveReminderSettings(
                                                enabled,
                                                before,
                                                after,
                                                emailEnabled,
                                                whatsappEnabled,
                                                emailTemplate.trim().ifBlank { PaymentReminderEngine.DEFAULT_EMAIL_TEMPLATE },
                                                whatsappTemplate.trim().ifBlank { PaymentReminderEngine.DEFAULT_WHATSAPP_TEMPLATE },
                                            )
                                            settingsExpanded = false
                                        },
                                        modifier = Modifier.testTag("save_reminder_settings_button"),
                                    ) {
                                        Text("Save Rules")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Filter chip row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReminderTab.entries.forEach { tab ->
                        val count = when (tab) {
                            ReminderTab.ALL -> activeReminders.size
                            ReminderTab.BEFORE_DUE -> upcomingCount
                            ReminderTab.ON_DUE -> dueTodayCount
                            ReminderTab.OVERDUE -> overdueCount
                            ReminderTab.HISTORY -> sortedHistory.size
                        }
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text("${tab.label} ($count)") },
                            modifier = Modifier.testTag(tab.tag),
                        )
                    }
                }
            }

            if (selectedTab == ReminderTab.HISTORY) {
                if (sortedHistory.isEmpty()) {
                    item {
                        EmptyReminderPlaceholder(
                            icon = Icons.Default.History,
                            title = "No reminders logged yet",
                            subtitle = "Reminders you send via Email or WhatsApp will be logged here for audit and duplicate protection.",
                        )
                    }
                } else {
                    items(sortedHistory, key = { it.id.ifBlank { "${it.invoiceId}_${it.channel}_${it.reminderDate}_${it.status}" } }) { log ->
                        ReminderHistoryCard(
                            log = log,
                            onDelete = { if (log.id.isNotBlank()) onDeleteReminderLog(log.id) },
                        )
                    }
                }
            } else {
                if (!company.remindersEnabled) {
                    item {
                        EmptyReminderPlaceholder(
                            icon = Icons.Default.NotificationsOff,
                            title = "Payment reminders are paused",
                            subtitle = "Tap Configure above to turn on reminder detection for upcoming and overdue invoices.",
                        )
                    }
                } else if (filteredReminders.isEmpty()) {
                    item {
                        EmptyReminderPlaceholder(
                            icon = Icons.Default.CheckCircle,
                            title = "All caught up!",
                            subtitle = "No pending reminders match this filter right now.",
                        )
                    }
                } else {
                    items(filteredReminders, key = { it.invoice.id }) { reminder ->
                        PendingReminderCard(
                            reminder = reminder,
                            emailChannelEnabled = company.reminderEmailEnabled,
                            whatsappChannelEnabled = company.reminderWhatsappEnabled,
                            onSendEmail = {
                                val inv = reminder.invoice
                                val items = state.invoiceItems.filter { it.invoiceId == inv.id }
                                val payments = state.payments.filter { it.invoiceId == inv.id }
                                try {
                                    val pdf = PdfGenerator.generateInvoicePdf(context, company, inv, items, payments)
                                    PdfGenerator.sharePdfViaEmail(
                                        context = context,
                                        file = pdf,
                                        recipientEmail = reminder.emailRecipient,
                                        subject = reminder.emailSubject,
                                        body = reminder.emailBody,
                                    )
                                    onRecordReminderLog(
                                        PaymentReminderLog(
                                            invoiceId = inv.id,
                                            invoiceNumber = inv.invoiceNumber,
                                            customerId = inv.customerId,
                                            customerName = inv.customerName,
                                            channel = "email",
                                            triggerStage = reminder.stage.key,
                                            daysOffset = reminder.daysUntilDue,
                                            recipient = reminder.emailRecipient.ifBlank { "(manual email)" },
                                            messagePreview = reminder.emailBody.take(280),
                                            status = "sent",
                                            reminderDate = todayIso,
                                        ),
                                    )
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Could not prepare PDF email: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            },
                            onSendWhatsApp = {
                                val inv = reminder.invoice
                                val items = state.invoiceItems.filter { it.invoiceId == inv.id }
                                val payments = state.payments.filter { it.invoiceId == inv.id }
                                try {
                                    val pdf = PdfGenerator.generateInvoicePdf(context, company, inv, items, payments)
                                    PdfGenerator.sharePdfViaWhatsApp(
                                        context = context,
                                        file = pdf,
                                        phone = reminder.whatsappRecipient,
                                        message = reminder.whatsappMessage,
                                    )
                                    onRecordReminderLog(
                                        PaymentReminderLog(
                                            invoiceId = inv.id,
                                            invoiceNumber = inv.invoiceNumber,
                                            customerId = inv.customerId,
                                            customerName = inv.customerName,
                                            channel = "whatsapp",
                                            triggerStage = reminder.stage.key,
                                            daysOffset = reminder.daysUntilDue,
                                            recipient = reminder.whatsappRecipient.ifBlank { "(manual WhatsApp)" },
                                            messagePreview = reminder.whatsappMessage.take(280),
                                            status = "sent",
                                            reminderDate = todayIso,
                                        ),
                                    )
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Could not prepare WhatsApp PDF: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            },
                            onDismissToday = {
                                val inv = reminder.invoice
                                onRecordReminderLog(
                                    PaymentReminderLog(
                                        invoiceId = inv.id,
                                        invoiceNumber = inv.invoiceNumber,
                                        customerId = inv.customerId,
                                        customerName = inv.customerName,
                                        channel = "local_alert",
                                        triggerStage = reminder.stage.key,
                                        daysOffset = reminder.daysUntilDue,
                                        recipient = inv.customerName,
                                        messagePreview = "Dismissed for $todayIso",
                                        status = "dismissed",
                                        reminderDate = todayIso,
                                    ),
                                )
                            },
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ReminderStatTile(
    label: String,
    count: Int,
    accentColor: Color,
    bgColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accentColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PendingReminderCard(
    reminder: PendingPaymentReminder,
    emailChannelEnabled: Boolean,
    whatsappChannelEnabled: Boolean,
    onSendEmail: () -> Unit,
    onSendWhatsApp: () -> Unit,
    onDismissToday: () -> Unit,
) {
    var previewExpanded by remember { mutableStateOf(false) }

    val (stageBg, stageFg, stageIcon) = when (reminder.stage) {
        ReminderStage.OVERDUE -> Triple(CrimsonUnpaidBg, CrimsonUnpaid, Icons.Default.Warning)
        ReminderStage.ON_DUE -> Triple(AmberPartialBg, AmberPartial, Icons.Default.NotificationsActive)
        ReminderStage.BEFORE_DUE -> Triple(Color(0xFFE0F2FE), CyanHighlight, Icons.Default.Schedule)
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, stageFg.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reminder_card_${reminder.invoice.invoiceNumber}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = reminder.invoice.invoiceNumber,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Surface(
                            color = stageBg,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = stageIcon,
                                    contentDescription = null,
                                    tint = stageFg,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = reminder.statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = stageFg,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = reminder.invoice.customerName.ifBlank { "Unnamed Client" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "Due: ${PakistanTime.formatDisplayDate(reminder.invoice.dueDate).ifBlank { reminder.invoice.dueDate }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CurrencyFormatter.pkr(reminder.invoice.remainingDue),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = stageFg,
                    )
                    Text(
                        text = "Remaining Due",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Recipients row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = null,
                        tint = if (reminder.emailRecipient.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = reminder.emailRecipient.ifBlank { "No email saved" },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (reminder.emailRecipient.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.Chat,
                        contentDescription = null,
                        tint = if (reminder.whatsappRecipient.isNotBlank()) EmeraldPaid else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = reminder.whatsappRecipient.ifBlank { "No WhatsApp saved" },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (reminder.whatsappRecipient.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (reminder.emailAlreadySentTodayOrStage || reminder.whatsappAlreadySentTodayOrStage) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (reminder.emailAlreadySentTodayOrStage) {
                        SentMiniBadge("Email Sent")
                    }
                    if (reminder.whatsappAlreadySentTodayOrStage) {
                        SentMiniBadge("WhatsApp Sent")
                    }
                }
            }

            // Message preview toggle
            TextButton(
                onClick = { previewExpanded = !previewExpanded },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
            ) {
                Text(if (previewExpanded) "Hide Message Preview" else "Preview Reminder Message")
                Icon(
                    imageVector = if (previewExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            AnimatedVisibility(visible = previewExpanded) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Email Subject: ${reminder.emailSubject}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = reminder.whatsappMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Action Buttons (min 48.dp height for accessibility)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (emailChannelEnabled) {
                    Button(
                        onClick = onSendEmail,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("send_email_reminder_${reminder.invoice.invoiceNumber}"),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Email PDF", maxLines = 1)
                    }
                }
                if (whatsappChannelEnabled) {
                    Button(
                        onClick = onSendWhatsApp,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPaid, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("send_whatsapp_reminder_${reminder.invoice.invoiceNumber}"),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp", maxLines = 1)
                    }
                }
                IconButton(
                    onClick = onDismissToday,
                    modifier = Modifier.testTag("dismiss_reminder_${reminder.invoice.invoiceNumber}"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss reminder for today",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SentMiniBadge(label: String) {
    Surface(
        color = EmeraldPaidBg,
        shape = RoundedCornerShape(6.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPaid, modifier = Modifier.size(12.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = EmeraldPaid, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ReminderHistoryCard(
    log: PaymentReminderLog,
    onDelete: () -> Unit,
) {
    val isSent = log.status == "sent"
    val channelColor = when (log.channel) {
        "whatsapp" -> EmeraldPaid
        "email" -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val channelLabel = when (log.channel) {
        "whatsapp" -> "WhatsApp"
        "email" -> "Email"
        else -> "Dismissed"
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(channelColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when (log.channel) {
                        "whatsapp" -> Icons.Default.Chat
                        "email" -> Icons.Default.Email
                        else -> Icons.Default.Close
                    },
                    contentDescription = channelLabel,
                    tint = channelColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${log.invoiceNumber} • ${log.customerName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Surface(
                        color = if (isSent) EmeraldPaidBg else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = if (isSent) channelLabel else "Dismissed",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSent) EmeraldPaid else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = "${PakistanTime.formatDisplayDate(log.reminderDate).ifBlank { log.reminderDate }} • ${log.recipient}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (log.messagePreview.isNotBlank()) {
                    Text(
                        text = log.messagePreview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_reminder_log_${log.id}"),
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete reminder log",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyReminderPlaceholder(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
