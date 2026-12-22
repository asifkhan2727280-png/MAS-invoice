package com.example.util

import com.example.data.model.DatedAmountEntry
import com.example.data.model.Invoice
import com.example.data.model.Quotation
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

object PakistanTime {
    val zone: TimeZone = TimeZone.getTimeZone("Asia/Karachi")

    fun todayIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = zone
        return sdf.format(Date())
    }

    fun addDaysIso(days: Int): String {
        val cal = Calendar.getInstance(zone)
        cal.add(Calendar.DAY_OF_YEAR, days)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = zone
        return sdf.format(cal.time)
    }

    fun currentYear(): String {
        val sdf = SimpleDateFormat("yyyy", Locale.US)
        sdf.timeZone = zone
        return sdf.format(Date())
    }

    fun currentMonthKey(): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        sdf.timeZone = zone
        return sdf.format(Date())
    }

    fun nowReadable(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm 'PKT'", Locale.US)
        sdf.timeZone = zone
        return sdf.format(Date())
    }

    fun extractMonthKey(isoDate: String): String {
        return if (isoDate.length >= 7) isoDate.substring(0, 7) else currentMonthKey()
    }

    fun extractYearKey(isoDate: String): String {
        return if (isoDate.length >= 4) isoDate.substring(0, 4) else currentYear()
    }

    fun formatDisplayDate(isoDate: String): String {
        if (isoDate.isBlank()) return ""
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = zone }
            val formatter = SimpleDateFormat("dd MMM yyyy", Locale.US).apply { timeZone = zone }
            val parsed = parser.parse(isoDate)
            if (parsed != null) formatter.format(parsed) else isoDate
        } catch (_: Exception) {
            isoDate
        }
    }

    fun daysBetweenIso(fromIso: String, toIso: String): Long {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = zone }
            val d1 = parser.parse(fromIso.take(10)) ?: return 0L
            val d2 = parser.parse(toIso.take(10)) ?: return 0L
            val diffMs = d2.time - d1.time
            kotlin.math.round(diffMs.toDouble() / 86_400_000.0).toLong()
        } catch (_: Exception) {
            0L
        }
    }
}

object CurrencyFormatter {
    private val symbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = ','
        decimalSeparator = '.'
    }
    private val decimalFormat = DecimalFormat("#,##0.00", symbols)
    private val compactFormat = DecimalFormat("#,##0", symbols)

    fun pkr(amount: Double): String {
        val rounded = (amount * 100.0).roundToLong() / 100.0
        return "PKR ${decimalFormat.format(rounded)}"
    }

    fun pkrShort(amount: Double): String {
        val rounded = (amount * 100.0).roundToLong() / 100.0
        return "Rs. ${compactFormat.format(rounded)}"
    }

    fun numberOnly(amount: Double): String {
        val rounded = (amount * 100.0).roundToLong() / 100.0
        return decimalFormat.format(rounded)
    }

    fun round2(value: Double): Double {
        return (value * 100.0).roundToLong() / 100.0
    }
}

object DocumentBillingUtils {
    fun resolveAdvanceEntries(invoice: Invoice): List<DatedAmountEntry> {
        if (invoice.advanceEntries.isNotEmpty()) {
            return invoice.advanceEntries.filter { it.amount > 0.001 }
        }
        if (invoice.advancePayment > 0.001) {
            return listOf(
                DatedAmountEntry(
                    amount = invoice.advancePayment,
                    date = invoice.issueDate,
                    method = invoice.paymentMethod,
                    note = "Advance",
                )
            )
        }
        return emptyList()
    }

    fun buildInvoiceSummaryRows(invoice: Invoice): List<Pair<String, String>> {
        val rows = mutableListOf<Pair<String, String>>()
        rows.add("Net Amount" to CurrencyFormatter.pkr(invoice.subtotal))
        if (invoice.discount > 0.001) {
            rows.add("Discount" to "- ${CurrencyFormatter.pkr(invoice.discount)}")
        }
        if (invoice.taxAmount > 0.001) {
            rows.add("Tax" to CurrencyFormatter.pkr(invoice.taxAmount))
        }
        if (invoice.discount > 0.001 || invoice.taxAmount > 0.001) {
            rows.add("Payable Amount" to CurrencyFormatter.pkr(invoice.netAmount))
        }
        if (invoice.previousBalance > 0.001 || invoice.previousBalance < -0.001) {
            rows.add("Previous Balance" to CurrencyFormatter.pkr(invoice.previousBalance))
            rows.add("Total" to CurrencyFormatter.pkr(invoice.totalAmount))
        }
        if (invoice.advancePayment > 0.001) {
            rows.add("Advance Amount" to CurrencyFormatter.pkr(invoice.advancePayment))
        }
        val installmentPaid = CurrencyFormatter.round2((invoice.amountPaid - invoice.advancePayment).coerceAtLeast(0.0))
        if (installmentPaid > 0.001) {
            rows.add("Paid Amount" to CurrencyFormatter.pkr(installmentPaid))
        }
        rows.add("Remaining Amount Due" to CurrencyFormatter.pkr(invoice.remainingDue))
        return rows
    }

    fun buildQuotationSummaryRows(quotation: Quotation): List<Pair<String, String>> {
        val rows = mutableListOf<Pair<String, String>>()
        rows.add("Net Amount" to CurrencyFormatter.pkr(quotation.subtotal))
        if (quotation.discount > 0.001) {
            rows.add("Discount" to "- ${CurrencyFormatter.pkr(quotation.discount)}")
        }
        if (quotation.taxAmount > 0.001) {
            rows.add("Tax" to CurrencyFormatter.pkr(quotation.taxAmount))
        }
        rows.add("Grand Total" to CurrencyFormatter.pkr(quotation.grandTotal))
        return rows
    }
}

