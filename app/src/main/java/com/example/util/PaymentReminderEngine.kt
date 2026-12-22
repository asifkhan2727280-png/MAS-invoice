package com.example.util

import com.example.data.model.CompanySettings
import com.example.data.model.Customer
import com.example.data.model.Invoice
import com.example.data.model.PaymentReminderLog

enum class ReminderStage(val key: String, val label: String) {
    BEFORE_DUE("before_due", "Upcoming"),
    ON_DUE("on_due", "Due Today"),
    OVERDUE("overdue", "Overdue"),
}

data class PendingPaymentReminder(
    val invoice: Invoice,
    val customer: Customer?,
    val stage: ReminderStage,
    val daysUntilDue: Long, // positive = before due, 0 = due today, negative = days overdue
    val emailRecipient: String,
    val whatsappRecipient: String,
    val emailSubject: String,
    val emailBody: String,
    val whatsappMessage: String,
    val emailAlreadySentTodayOrStage: Boolean,
    val whatsappAlreadySentTodayOrStage: Boolean,
) {
    val isActionable: Boolean
        get() = !emailAlreadySentTodayOrStage || !whatsappAlreadySentTodayOrStage

    val statusText: String
        get() = when (stage) {
            ReminderStage.BEFORE_DUE -> "Due in $daysUntilDue day${if (daysUntilDue == 1L) "" else "s"}"
            ReminderStage.ON_DUE -> "Due today"
            ReminderStage.OVERDUE -> {
                val overdueDays = -daysUntilDue
                "Overdue by $overdueDays day${if (overdueDays == 1L) "" else "s"}"
            }
        }
}

object PaymentReminderEngine {

    fun computeReminders(
        invoices: List<Invoice>,
        customers: List<Customer>,
        company: CompanySettings,
        logs: List<PaymentReminderLog>,
        todayIso: String = PakistanTime.todayIso(),
    ): List<PendingPaymentReminder> {
        if (!company.remindersEnabled) return emptyList()

        val daysBefore = company.reminderDaysBefore.coerceIn(0L, 60L)
        val daysAfter = company.reminderDaysAfter.coerceIn(0L, 90L)
        val customerById = customers.associateBy { it.id }

        val result = mutableListOf<PendingPaymentReminder>()
        for (invoice in invoices) {
            if (invoice.remainingDue <= 0.01 || invoice.paymentStatus.equals("paid", ignoreCase = true)) {
                continue
            }
            if (invoice.dueDate.isBlank()) continue

            // positive => due date is in the future; negative => overdue
            val daysUntilDue = PakistanTime.daysBetweenIso(todayIso, invoice.dueDate)
            val stage = when {
                daysUntilDue == 0L -> ReminderStage.ON_DUE
                daysUntilDue in 1L..daysBefore -> ReminderStage.BEFORE_DUE
                daysUntilDue < 0L -> {
                    val overdueDays = -daysUntilDue
                    // Always surface overdue invoices once past due (up to window, and keep showing urgent overdue invoices)
                    if (overdueDays >= 1L && (daysAfter == 0L || overdueDays <= maxOf(daysAfter, 365L))) {
                        ReminderStage.OVERDUE
                    } else {
                        continue
                    }
                }
                else -> continue
            }

            val customer = customerById[invoice.customerId]
            val emailTo = invoice.customerEmail.ifBlank { customer?.email.orEmpty() }.trim()
            val waTo = customer?.whatsappNumber?.ifBlank { customer.mobileNumber }.orEmpty()
                .ifBlank { invoice.customerPhone }
                .trim()

            val statusLabel = when (stage) {
                ReminderStage.BEFORE_DUE -> "due in $daysUntilDue day${if (daysUntilDue == 1L) "" else "s"}"
                ReminderStage.ON_DUE -> "due today"
                ReminderStage.OVERDUE -> {
                    val od = -daysUntilDue
                    "overdue by $od day${if (od == 1L) "" else "s"}"
                }
            }

            val emailBody = interpolateTemplate(
                template = company.reminderEmailTemplate.ifBlank { DEFAULT_EMAIL_TEMPLATE },
                invoice = invoice,
                company = company,
                statusLabel = statusLabel,
                daysUntilDue = daysUntilDue,
            )
            val waBody = interpolateTemplate(
                template = company.reminderWhatsappTemplate.ifBlank { DEFAULT_WHATSAPP_TEMPLATE },
                invoice = invoice,
                company = company,
                statusLabel = statusLabel,
                daysUntilDue = daysUntilDue,
            )
            val emailSubject = when (stage) {
                ReminderStage.BEFORE_DUE -> "Friendly Reminder: Invoice ${invoice.invoiceNumber} Due Soon (${CurrencyFormatter.pkr(invoice.remainingDue)})"
                ReminderStage.ON_DUE -> "Payment Due Today: Invoice ${invoice.invoiceNumber} (${CurrencyFormatter.pkr(invoice.remainingDue)})"
                ReminderStage.OVERDUE -> "Overdue Payment Reminder: Invoice ${invoice.invoiceNumber} (${CurrencyFormatter.pkr(invoice.remainingDue)})"
            }

            val emailSent = logs.any {
                it.invoiceId == invoice.id &&
                    it.channel == "email" &&
                    (it.reminderDate == todayIso || it.triggerStage == stage.key && stage != ReminderStage.OVERDUE)
            }
            val waSent = logs.any {
                it.invoiceId == invoice.id &&
                    it.channel == "whatsapp" &&
                    (it.reminderDate == todayIso || it.triggerStage == stage.key && stage != ReminderStage.OVERDUE)
            }

            result.add(
                PendingPaymentReminder(
                    invoice = invoice,
                    customer = customer,
                    stage = stage,
                    daysUntilDue = daysUntilDue,
                    emailRecipient = emailTo,
                    whatsappRecipient = waTo,
                    emailSubject = emailSubject,
                    emailBody = emailBody,
                    whatsappMessage = waBody,
                    emailAlreadySentTodayOrStage = emailSent,
                    whatsappAlreadySentTodayOrStage = waSent,
                )
            )
        }

        // Most overdue first, then due today, then upcoming soonest
        return result.sortedWith(
            compareBy<PendingPaymentReminder> { it.daysUntilDue }
                .thenByDescending { it.invoice.remainingDue }
        )
    }

    fun interpolateTemplate(
        template: String,
        invoice: Invoice,
        company: CompanySettings,
        statusLabel: String,
        daysUntilDue: Long,
    ): String {
        val absDays = kotlin.math.abs(daysUntilDue).toString()
        return template
            .replace("{customer}", invoice.customerName.ifBlank { "Valued Client" })
            .replace("{invoice}", invoice.invoiceNumber)
            .replace("{amount}", CurrencyFormatter.pkr(invoice.remainingDue))
            .replace("{dueDate}", PakistanTime.formatDisplayDate(invoice.dueDate).ifBlank { invoice.dueDate })
            .replace("{status}", statusLabel)
            .replace("{days}", absDays)
            .replace("{company}", company.companyName.ifBlank { "MAS Engineering" })
    }

    const val DEFAULT_EMAIL_TEMPLATE =
        "Dear {customer},\n\nThis is a friendly reminder regarding Invoice {invoice} for {amount}, due on {dueDate} ({status}).\n\nPlease arrange payment at your earliest convenience. Thank you!\n\nRegards,\n{company}"

    const val DEFAULT_WHATSAPP_TEMPLATE =
        "Assalam-o-Alaikum {customer}, reminder from {company}: Invoice {invoice} ({amount}) is {status} (Due: {dueDate}). Please share payment confirmation once sent. Thank you!"
}
