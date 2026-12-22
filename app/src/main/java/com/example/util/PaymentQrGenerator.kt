package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.example.R
import com.example.data.model.CompanySettings
import com.example.data.model.Invoice
import com.example.data.model.PaymentQrEntry
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.net.URLEncoder
import java.util.Locale

enum class PaymentQrMode(val label: String) {
    MEEZAN("Meezan Bank QR"),
    UPI("UPI Instant Pay"),
    BANK("Bank / IBAN Transfer"),
}

data class ResolvedQrOption(
    val id: String,
    val label: String,
    val subtitle: String,
    val isBuiltInMeezan: Boolean,
    val customEntry: PaymentQrEntry? = null,
)

object PaymentQrGenerator {

    const val MEEZAN_BUILTIN_ID = "meezan_builtin"
    const val MEEZAN_ACCOUNT_LABEL = "MUHAMMAD HANIF-1968"
    const val MEEZAN_QR_CAPTION = "Meezan Bank QR"
    const val MAX_CUSTOM_QR_CODES = 6

    val QUICK_QR_PROVIDERS = listOf(
        "Easypaisa",
        "JazzCash",
        "HBL",
        "UBL",
        "Bank Alfalah",
        "MCB",
        "SadaPay",
        "NayaPay",
        "Allied Bank",
    )

    fun defaultMode(@Suppress("UNUSED_PARAMETER") company: CompanySettings): PaymentQrMode =
        PaymentQrMode.MEEZAN

    fun getAvailableQrOptions(company: CompanySettings): List<ResolvedQrOption> {
        val list = mutableListOf(
            ResolvedQrOption(
                id = MEEZAN_BUILTIN_ID,
                label = MEEZAN_QR_CAPTION,
                subtitle = "Meezan Bank • $MEEZAN_ACCOUNT_LABEL",
                isBuiltInMeezan = true,
            ),
        )
        company.customQrCodes
            .filter { it.isActive && it.providerName.isNotBlank() && it.qrImageBase64.isNotBlank() }
            .forEach { entry ->
                val shortLabel = if (entry.providerName.trim().endsWith("QR", ignoreCase = true)) {
                    entry.providerName.trim()
                } else {
                    "${entry.providerName.trim()} QR"
                }
                val sub = listOfNotNull(
                    entry.accountTitle.trim().takeIf { it.isNotBlank() },
                    entry.accountNumber.trim().takeIf { it.isNotBlank() },
                ).joinToString(" • ").ifBlank { entry.providerName.trim() }
                list += ResolvedQrOption(
                    id = entry.id.ifBlank { entry.providerName.trim().lowercase(Locale.ROOT) },
                    label = shortLabel,
                    subtitle = sub,
                    isBuiltInMeezan = false,
                    customEntry = entry,
                )
            }
        return list
    }

    fun resolveDefaultQrOption(company: CompanySettings): ResolvedQrOption {
        val all = getAvailableQrOptions(company)
        return all.firstOrNull { it.id == company.defaultQrId } ?: all.first()
    }

    fun loadMeezanQrBitmap(context: Context): Bitmap? =
        try {
            BitmapFactory.decodeResource(context.resources, R.drawable.meezan_bank_qr)
        } catch (_: Exception) {
            null
        }

    fun resolveQrBitmap(context: Context, option: ResolvedQrOption): Bitmap? =
        if (option.isBuiltInMeezan) {
            loadMeezanQrBitmap(context)
        } else {
            ImageEncodingUtils.decodeBase64ToBitmap(option.customEntry?.qrImageBase64.orEmpty())
        }

    fun buildPaymentPayload(
        company: CompanySettings,
        invoice: Invoice,
        mode: PaymentQrMode = defaultMode(company),
    ): String {
        val payable = invoice.remainingDue.coerceAtLeast(0.0)
        val amountFormatted = String.format(Locale.US, "%.2f", payable)
        val payeeName = company.accountTitle.ifBlank { company.companyName.ifBlank { "MAS Engineering" } }
        val note = "Invoice ${invoice.invoiceNumber}"

        if (mode == PaymentQrMode.UPI && company.upiId.isNotBlank()) {
            val pa = encode(company.upiId.trim())
            val pn = encode(payeeName)
            val tn = encode(note)
            return "upi://pay?pa=$pa&pn=$pn&am=$amountFormatted&cu=INR&tn=$tn"
        }

        // Structured Bank / IBAN / Raast QR payload for instant mobile banking reference & scanning
        val handle = company.upiId.trim().ifBlank { company.iban.trim() }
        return buildString {
            append("PAYEE:").append(payeeName)
            append("|BANK:").append(company.bankName.trim())
            append("|AC:").append(company.accountNumber.trim())
            append("|IBAN:").append(company.iban.trim())
            if (handle.isNotBlank() && handle != company.iban.trim()) {
                append("|ID:").append(handle)
            }
            append("|REF:").append(invoice.invoiceNumber)
            append("|AMT:").append(amountFormatted)
            append("|CUR:PKR")
        }
    }

    fun generateQrBitmap(
        payload: String,
        sizePx: Int = 360,
        foregroundColor: Int = Color.BLACK,
        backgroundColor: Int = Color.WHITE,
    ): Bitmap? {
        if (payload.isBlank() || sizePx <= 0) return null
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8",
            )
            val bitMatrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = bitMatrix.width
            val height = bitMatrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (bitMatrix[x, y]) foregroundColor else backgroundColor
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun encode(value: String): String =
        try {
            URLEncoder.encode(value, "UTF-8")
        } catch (_: Exception) {
            value
        }
}
