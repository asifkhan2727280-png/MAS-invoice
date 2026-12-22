package com.example

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CompanySettings
import com.example.data.model.DatedAmountEntry
import com.example.data.model.Invoice
import com.example.data.model.LineItemDraft
import com.example.data.model.Quotation
import com.example.util.AppLanguage
import com.example.util.CurrencyFormatter
import com.example.util.DocumentBillingUtils
import com.example.util.DocumentThemeUtils
import com.example.util.ImageEncodingUtils
import com.example.util.InvoiceLayoutStyle
import com.example.util.PakistanTime
import com.example.util.PdfGenerator
import com.example.util.StringsProvider
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MasDocumentTest {

    @Test
    fun `currency formatter formats PKR accurately`() {
        assertEquals("PKR 125,000.50", CurrencyFormatter.pkr(125000.5))
        assertEquals("PKR 0.00", CurrencyFormatter.pkr(0.0))
        assertEquals("Rs. 45,000", CurrencyFormatter.pkrShort(45000.0))
        assertEquals("1,250.75", CurrencyFormatter.numberOnly(1250.75))
        assertEquals(123.46, CurrencyFormatter.round2(123.456), 0.0001)
    }

    @Test
    fun `pakistan time uses Asia Karachi timezone and formats ISO dates`() {
        assertEquals("Asia/Karachi", PakistanTime.zone.id)
        assertEquals("2026-05", PakistanTime.extractMonthKey("2026-05-14"))
        assertEquals("2026", PakistanTime.extractYearKey("2026-05-14"))
        assertEquals("14 May 2026", PakistanTime.formatDisplayDate("2026-05-14"))
        assertTrue(Regex("\\d{4}-\\d{2}-\\d{2}").matches(PakistanTime.todayIso()))
    }

    @Test
    fun `bilingual strings provide MAS Engineering title and Net Amount label`() {
        val en = StringsProvider.forLanguage(AppLanguage.EN)
        val ur = StringsProvider.forLanguage(AppLanguage.UR)
        assertEquals("MAS Engineering", en.companyName)
        assertEquals("Net Amount", en.subtotal)
        assertEquals("Payable Amount", en.netAmount)
        assertEquals("ایم اے ایس انجینئرنگ", ur.appTitle)
        assertEquals("MAS Engineering", ur.companyName)
        assertTrue(ur.dashboard.isNotBlank())
        assertTrue(ur.remainingDue.isNotBlank())
        assertTrue(ur.convertToInvoice.isNotBlank())
    }

    @Test
    fun `company settings defaults use single S MAS Engineering and bold prominent title styling`() {
        val defaults = CompanySettings()
        assertEquals("MAS Engineering", defaults.companyName)
        assertEquals(22.0, defaults.titleFontSize, 0.001)
        assertEquals("Bold", defaults.titleFontWeight)
        assertEquals("SansSerif", defaults.titleFontFamily)
    }

    @Test
    fun `document billing utils replaces Subtotal with Net Amount and hides zero discount and tax`() {
        val invoiceNoTaxOrDiscount = Invoice(
            subtotal = 50000.0,
            discount = 0.0,
            taxAmount = 0.0,
            netAmount = 50000.0,
            totalAmount = 50000.0,
            remainingDue = 50000.0,
        )
        val rows = DocumentBillingUtils.buildInvoiceSummaryRows(invoiceNoTaxOrDiscount)
        val labels = rows.map { it.first }
        assertTrue(labels.contains("Net Amount"))
        assertFalse(labels.contains("Subtotal"))
        assertFalse(labels.contains("Discount"))
        assertFalse(labels.contains("Tax"))
        assertFalse(labels.contains("Payable Amount"))

        val invoiceWithTaxAndDiscount = Invoice(
            subtotal = 50000.0,
            discount = 2500.0,
            taxAmount = 8500.0,
            netAmount = 56000.0,
            totalAmount = 56000.0,
            remainingDue = 56000.0,
        )
        val rowsWithExtras = DocumentBillingUtils.buildInvoiceSummaryRows(invoiceWithTaxAndDiscount)
        val labelsWithExtras = rowsWithExtras.map { it.first }
        assertTrue(labelsWithExtras.contains("Net Amount"))
        assertTrue(labelsWithExtras.contains("Discount"))
        assertTrue(labelsWithExtras.contains("Tax"))
        assertTrue(labelsWithExtras.contains("Payable Amount"))

        val quotationNoExtras = Quotation(subtotal = 30000.0, discount = 0.0, taxAmount = 0.0, grandTotal = 30000.0)
        val qLabels = DocumentBillingUtils.buildQuotationSummaryRows(quotationNoExtras).map { it.first }
        assertEquals(listOf("Net Amount", "Grand Total"), qLabels)
    }

    @Test
    fun `resolveAdvanceEntries preserves multiple dated advances and falls back for legacy single advance`() {
        val multiAdvanceInvoice = Invoice(
            issueDate = "2026-11-10",
            advancePayment = 35000.0,
            advanceEntries = listOf(
                DatedAmountEntry(amount = 15000.0, date = "2026-11-10", method = "Cash", note = "1st advance"),
                DatedAmountEntry(amount = 20000.0, date = "2026-11-14", method = "Bank Transfer", note = "2nd advance"),
            ),
        )
        val resolvedMulti = DocumentBillingUtils.resolveAdvanceEntries(multiAdvanceInvoice)
        assertEquals(2, resolvedMulti.size)
        assertEquals(15000.0, resolvedMulti[0].amount, 0.001)
        assertEquals("2026-11-14", resolvedMulti[1].date)

        val legacyInvoice = Invoice(
            issueDate = "2026-11-01",
            advancePayment = 10000.0,
            paymentMethod = "Bank Transfer",
            advanceEntries = emptyList(),
        )
        val resolvedLegacy = DocumentBillingUtils.resolveAdvanceEntries(legacyInvoice)
        assertEquals(1, resolvedLegacy.size)
        assertEquals("2026-11-01", resolvedLegacy[0].date)
        assertEquals(10000.0, resolvedLegacy[0].amount, 0.001)
    }

    @Test
    fun `line item draft calculates line total accurately`() {
        val item = LineItemDraft(
            localKey = "item-1",
            itemName = "Industrial Gear Fabrication",
            description = "Hardened alloy steel",
            unit = "pcs",
            unitPrice = 18500.0,
            quantity = 3.0,
        )
        assertEquals(55500.0, item.lineAmount, 0.001)
    }

    @Test
    fun `image encoding utils decodes valid base64 and ignores blank strings`() {
        assertNull(ImageEncodingUtils.decodeBase64ToBitmap(""))
        assertNull(ImageEncodingUtils.decodeBase64ToBitmap("   "))

        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val stream = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, stream)
        val encoded = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)

        val decoded = ImageEncodingUtils.decodeBase64ToBitmap(encoded)
        assertNotNull(decoded)
        assertEquals(16, decoded?.width)
        assertEquals(16, decoded?.height)
    }

    @Test
    fun `file provider generates valid content URI for cached document`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val docsDir = File(context.cacheDir, "docs").apply { mkdirs() }
        val samplePdf = File(docsDir, "INV-2026-0001.pdf").apply { writeText("pdf-stub") }
        val uri = PdfGenerator.uriForFile(context, samplePdf)
        assertEquals("content", uri.scheme)
        assertTrue(uri.authority?.endsWith(".fileprovider") == true)
    }

    @Test
    fun `invoice layout styles expose all 8 distinct layouts with safe fallback`() {
        assertEquals(8, InvoiceLayoutStyle.entries.size)
        val expectedIds = setOf(
            "MODERN_MINIMALIST",
            "CLASSIC_CORPORATE",
            "BOLD_EXECUTIVE",
            "CREATIVE_DESIGNER",
            "COMPACT_DENSE",
            "SPLIT_COLUMN_MODERN",
            "BORDERED_FRAME_ELEGANT",
            "MINIMAL_TECH_SLATE",
        )
        assertEquals(expectedIds, InvoiceLayoutStyle.entries.map { it.id }.toSet())
        assertEquals(InvoiceLayoutStyle.BOLD_EXECUTIVE, InvoiceLayoutStyle.fromId("bold_executive"))
        assertEquals(InvoiceLayoutStyle.MODERN_MINIMALIST, InvoiceLayoutStyle.fromId("unknown_style"))
        assertEquals(InvoiceLayoutStyle.MODERN_MINIMALIST, InvoiceLayoutStyle.fromId(null))
    }

    @Test
    fun `document theme utils enforces exact watermark properties and dynamic contrast`() {
        assertEquals(0.2f, DocumentThemeUtils.WATERMARK_OPACITY, 0.0001f)
        assertEquals(45f, DocumentThemeUtils.WATERMARK_ANGLE_DEGREES, 0.0001f)
        assertTrue(DocumentThemeUtils.presets.size >= 7)

        val defaults = CompanySettings()
        assertEquals("MODERN_MINIMALIST", defaults.invoiceLayoutStyle)
        assertEquals("#0F2942", defaults.invoicePrimaryColorHex)
        assertEquals("#334155", defaults.invoiceSecondaryColorHex)
        assertEquals("#0284C7", defaults.invoiceAccentColorHex)
        assertEquals("#FFFFFF", defaults.invoiceBgTintHex)
        assertTrue(defaults.watermarkEnabled)

        val darkSlatePalette = DocumentThemeUtils.resolve(
            defaults.copy(
                invoicePrimaryColorHex = "#0F172A",
                invoiceBgTintHex = "#1E293B",
            )
        )
        assertTrue(darkSlatePalette.isDarkBg)
        assertEquals(android.graphics.Color.WHITE, DocumentThemeUtils.contrastOn(darkSlatePalette.primaryInt))

        val lightPalette = DocumentThemeUtils.resolve(
            defaults.copy(invoiceBgTintHex = "#FFFFFF")
        )
        assertFalse(lightPalette.isDarkBg)
    }

    @Test
    fun `payment qr generator produces valid UPI and Bank payloads and renders crisp bitmap`() {
        val company = CompanySettings(
            companyName = "MAS Engineering",
            bankName = "Meezan Bank Limited",
            accountTitle = "MAS Engineering",
            accountNumber = "0102030405",
            iban = "PK00MEZN0102030405",
            upiId = "mas@okaxis",
        )
        val invoice = Invoice(
            invoiceNumber = "INV-2026-0042",
            remainingDue = 25000.5,
        )

        val upiPayload = com.example.util.PaymentQrGenerator.buildPaymentPayload(
            company,
            invoice,
            com.example.util.PaymentQrMode.UPI,
        )
        assertTrue(upiPayload.startsWith("upi://pay?"))
        assertTrue(upiPayload.contains("pa=mas%40okaxis"))
        assertTrue(upiPayload.contains("am=25000.50"))

        val bankPayload = com.example.util.PaymentQrGenerator.buildPaymentPayload(
            company,
            invoice,
            com.example.util.PaymentQrMode.BANK,
        )
        assertTrue(bankPayload.contains("PAYEE:MAS Engineering"))
        assertTrue(bankPayload.contains("IBAN:PK00MEZN0102030405"))
        assertTrue(bankPayload.contains("REF:INV-2026-0042"))
        assertTrue(bankPayload.contains("CUR:PKR"))

        val qrBmp = com.example.util.PaymentQrGenerator.generateQrBitmap(upiPayload, sizePx = 180)
        assertNotNull(qrBmp)
        assertEquals(180, qrBmp?.width)
        assertEquals(180, qrBmp?.height)

        assertEquals(
            com.example.util.PaymentQrMode.MEEZAN,
            com.example.util.PaymentQrGenerator.defaultMode(company),
        )
        assertEquals(
            "MUHAMMAD HANIF-1968",
            com.example.util.PaymentQrGenerator.MEEZAN_ACCOUNT_LABEL,
        )
        val context = ApplicationProvider.getApplicationContext<Context>()
        val meezanBmp = com.example.util.PaymentQrGenerator.loadMeezanQrBitmap(context)
        assertNotNull(meezanBmp)
        assertTrue((meezanBmp?.width ?: 0) > 0)
        assertTrue((meezanBmp?.height ?: 0) > 0)
    }

    @Test
    fun `app preferences default to light theme and remember me enabled`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = com.example.util.AppPreferences(context)
        assertFalse(prefs.isDarkTheme())
        assertTrue(prefs.isRememberMe())

        prefs.setDarkTheme(true)
        assertTrue(prefs.isDarkTheme())
        prefs.setDarkTheme(false)
        assertFalse(prefs.isDarkTheme())

        prefs.setRememberedEmail("billing@masengineering.pk")
        assertEquals("billing@masengineering.pk", prefs.getRememberedEmail())
    }

    @Test
    fun `pakistan time daysBetweenIso computes exact signed day offsets`() {
        assertEquals(0L, PakistanTime.daysBetweenIso("2026-11-15", "2026-11-15"))
        assertEquals(3L, PakistanTime.daysBetweenIso("2026-11-15", "2026-11-18"))
        assertEquals(-4L, PakistanTime.daysBetweenIso("2026-11-15", "2026-11-11"))
        assertEquals(0L, PakistanTime.daysBetweenIso("bad-date", "2026-11-15"))
    }

    @Test
    fun `payment reminder engine classifies stages, orders overdue first, and suppresses sent flags`() {
        val company = CompanySettings(
            companyName = "MAS Engineering",
            remindersEnabled = true,
            reminderDaysBefore = 3L,
            reminderDaysAfter = 7L,
        )
        val customers = listOf(
            com.example.data.model.Customer(
                id = "c1",
                customerName = "Apex Steel",
                email = "accounts@apex.pk",
                whatsappNumber = "+923001112233",
            ),
        )
        val invoices = listOf(
            Invoice(id = "inv_paid", invoiceNumber = "INV-01", customerId = "c1", customerName = "Apex Steel", dueDate = "2026-11-10", remainingDue = 0.0, paymentStatus = "paid"),
            Invoice(id = "inv_far", invoiceNumber = "INV-02", customerId = "c1", customerName = "Apex Steel", dueDate = "2026-11-30", remainingDue = 10000.0, paymentStatus = "unpaid"),
            Invoice(id = "inv_soon", invoiceNumber = "INV-03", customerId = "c1", customerName = "Apex Steel", dueDate = "2026-11-17", remainingDue = 25000.0, paymentStatus = "unpaid"),
            Invoice(id = "inv_today", invoiceNumber = "INV-04", customerId = "c1", customerName = "Apex Steel", dueDate = "2026-11-15", remainingDue = 15000.0, paymentStatus = "partial"),
            Invoice(id = "inv_over", invoiceNumber = "INV-05", customerId = "c1", customerName = "Apex Steel", dueDate = "2026-11-12", remainingDue = 40000.0, paymentStatus = "overdue"),
        )
        val logs = listOf(
            com.example.data.model.PaymentReminderLog(
                invoiceId = "inv_today",
                channel = "email",
                triggerStage = "on_due",
                reminderDate = "2026-11-15",
                status = "sent",
            ),
        )

        val reminders = com.example.util.PaymentReminderEngine.computeReminders(
            invoices = invoices,
            customers = customers,
            company = company,
            logs = logs,
            todayIso = "2026-11-15",
        )
        assertEquals(3, reminders.size)
        assertEquals("INV-05", reminders[0].invoice.invoiceNumber)
        assertEquals(com.example.util.ReminderStage.OVERDUE, reminders[0].stage)
        assertEquals(-3L, reminders[0].daysUntilDue)
        assertTrue(reminders[0].whatsappMessage.contains("INV-05"))
        assertTrue(reminders[0].whatsappMessage.contains("PKR 40,000.00"))
        assertTrue(reminders[0].emailBody.contains("MAS Engineering"))

        assertEquals("INV-04", reminders[1].invoice.invoiceNumber)
        assertEquals(com.example.util.ReminderStage.ON_DUE, reminders[1].stage)
        assertTrue(reminders[1].emailAlreadySentTodayOrStage)
        assertFalse(reminders[1].whatsappAlreadySentTodayOrStage)

        assertEquals("INV-03", reminders[2].invoice.invoiceNumber)
        assertEquals(com.example.util.ReminderStage.BEFORE_DUE, reminders[2].stage)
        assertEquals(2L, reminders[2].daysUntilDue)

        val disabled = com.example.util.PaymentReminderEngine.computeReminders(
            invoices = invoices,
            customers = customers,
            company = company.copy(remindersEnabled = false),
            logs = logs,
            todayIso = "2026-11-15",
        )
        assertTrue(disabled.isEmpty())
    }

    @Test
    fun `signature encoder renders strokes to decodable PNG base64`() {
        val strokes = listOf(
            com.example.ui.components.SignatureStroke(
                listOf(
                    com.example.ui.components.SignaturePoint(10f, 80f),
                    com.example.ui.components.SignaturePoint(120f, 40f),
                    com.example.ui.components.SignaturePoint(240f, 90f),
                ),
            ),
            com.example.ui.components.SignatureStroke(
                listOf(com.example.ui.components.SignaturePoint(270f, 85f)),
            ),
        )
        val encoded = com.example.ui.components.SignatureEncoder.encodeStrokesToBase64(
            strokes = strokes,
            sourceWidth = 300f,
            sourceHeight = 150f,
        )
        assertTrue(encoded.isNotBlank())
        val decoded = ImageEncodingUtils.decodeBase64ToBitmap(encoded)
        assertNotNull(decoded)
        assertEquals(420, decoded?.width)
        assertEquals(150, decoded?.height)
    }

    @Test
    fun `payment screenshot encoder compresses image URI and invoice preserves TID and signature`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sampleBmp = Bitmap.createBitmap(1200, 1800, Bitmap.Config.ARGB_8888)
        sampleBmp.eraseColor(android.graphics.Color.rgb(15, 157, 88))
        val tmpFile = File(context.cacheDir, "sample_easypaisa_proof.jpg")
        java.io.FileOutputStream(tmpFile).use { fos ->
            sampleBmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        val uri = android.net.Uri.fromFile(tmpFile)

        val proofB64 = ImageEncodingUtils.encodeScreenshotToBase64(context, uri, maxDim = 780, maxBytes = 240_000)
        assertNotNull(proofB64)
        assertTrue(proofB64!!.isNotBlank())
        assertTrue(proofB64.length < 360_000)

        val decodedProof = ImageEncodingUtils.decodeBase64ToBitmap(proofB64)
        assertNotNull(decodedProof)
        assertTrue((decodedProof?.height ?: 0) <= 780)

        val sigB64 = com.example.ui.components.SignatureEncoder.encodeStrokesToBase64(
            strokes = listOf(
                com.example.ui.components.SignatureStroke(
                    listOf(
                        com.example.ui.components.SignaturePoint(20f, 70f),
                        com.example.ui.components.SignaturePoint(180f, 50f),
                    ),
                ),
            ),
            sourceWidth = 300f,
            sourceHeight = 120f,
        )

        val invoice = Invoice(
            id = "inv_proof_test",
            invoiceNumber = "INV-2026-0777",
            signatureBase64 = sigB64,
            signedBy = "Engr. Asif",
            signedAt = "20 Dec 2026",
            paymentProofBase64 = proofB64,
            transactionId = "EP-987654321",
            paymentProofProvider = "Easypaisa",
        )
        assertEquals("EP-987654321", invoice.transactionId)
        assertEquals("Easypaisa", invoice.paymentProofProvider)
        assertTrue(invoice.paymentProofBase64.isNotBlank())
        assertTrue(invoice.signatureBase64.isNotBlank())
    }

    @Test
    fun `stamp cleaner removes white background, enhances ink, auto-crops margins, and encodes PNG`() {
        val src = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        src.eraseColor(android.graphics.Color.WHITE)
        val inkColor = android.graphics.Color.rgb(22, 58, 138)
        for (y in 30..70) {
            for (x in 30..70) {
                src.setPixel(x, y, inkColor)
            }
        }

        val uncropped = ImageEncodingUtils.cleanStampBitmap(
            source = src,
            removeBackground = true,
            threshold = 205,
            enhanceInk = true,
            trimMargins = false,
        )
        assertEquals(100, uncropped.width)
        assertEquals(100, uncropped.height)
        assertEquals(0, android.graphics.Color.alpha(uncropped.getPixel(0, 0)))
        assertEquals(0, android.graphics.Color.alpha(uncropped.getPixel(99, 99)))
        assertEquals(255, android.graphics.Color.alpha(uncropped.getPixel(50, 50)))

        val cropped = ImageEncodingUtils.cleanStampBitmap(
            source = src,
            removeBackground = true,
            threshold = 205,
            enhanceInk = true,
            trimMargins = true,
        )
        assertTrue(cropped.width < 100)
        assertTrue(cropped.height < 100)
        assertEquals(0, android.graphics.Color.alpha(cropped.getPixel(0, 0)))
        val centerPixel = cropped.getPixel(cropped.width / 2, cropped.height / 2)
        assertEquals(255, android.graphics.Color.alpha(centerPixel))

        val encoded = ImageEncodingUtils.encodeBitmapToPngBase64(cropped)
        assertTrue(encoded.isNotBlank())
        val decoded = ImageEncodingUtils.decodeBase64ToBitmap(encoded)
        assertNotNull(decoded)
        assertEquals(cropped.width, decoded?.width)
        assertEquals(cropped.height, decoded?.height)

        val settings = CompanySettings()
        assertTrue(settings.autoAttachStamp)
        assertEquals("", settings.stampBase64)

        val invoice = Invoice(id = "inv_stamp", stampBase64 = encoded)
        assertEquals(encoded, invoice.stampBase64)
    }

    @Test
    fun `custom payment QR options support Easypaisa JazzCash banks and default fallback to Meezan`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val qrBmp = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888)
        qrBmp.eraseColor(android.graphics.Color.WHITE)
        for (y in 120..520) {
            for (x in 120..520) {
                if (((x / 40) + (y / 40)) % 2 == 0) {
                    qrBmp.setPixel(x, y, android.graphics.Color.BLACK)
                }
            }
        }
        val tmpFile = File(context.cacheDir, "easypaisa_qr_test.png")
        java.io.FileOutputStream(tmpFile).use { fos ->
            qrBmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        val qrB64 = ImageEncodingUtils.encodeQrImageToBase64(context, android.net.Uri.fromFile(tmpFile))
        assertNotNull(qrB64)
        assertTrue(qrB64!!.isNotBlank())

        val ep = com.example.data.model.PaymentQrEntry(
            id = "qr_ep",
            providerName = "Easypaisa",
            accountTitle = "MAS Engineering",
            accountNumber = "0300-1122334",
            qrImageBase64 = qrB64,
            isActive = true,
        )
        val jc = com.example.data.model.PaymentQrEntry(
            id = "qr_jc",
            providerName = "JazzCash",
            accountTitle = "MAS Engineering",
            accountNumber = "0301-5566778",
            qrImageBase64 = qrB64,
            isActive = true,
        )
        val settings = CompanySettings(
            customQrCodes = listOf(ep, jc),
            defaultQrId = "qr_ep",
        )
        val options = com.example.util.PaymentQrGenerator.getAvailableQrOptions(settings)
        assertEquals(3, options.size)
        assertTrue(options[0].isBuiltInMeezan)
        assertEquals("Easypaisa QR", options[1].label)
        assertEquals("JazzCash QR", options[2].label)

        val resolvedDefault = com.example.util.PaymentQrGenerator.resolveDefaultQrOption(settings)
        assertEquals("qr_ep", resolvedDefault.id)
        assertNotNull(com.example.util.PaymentQrGenerator.resolveQrBitmap(context, resolvedDefault))

        val missingDefault = com.example.util.PaymentQrGenerator.resolveDefaultQrOption(
            settings.copy(defaultQrId = "deleted_qr_id"),
        )
        assertEquals(com.example.util.PaymentQrGenerator.MEEZAN_BUILTIN_ID, missingDefault.id)
        assertTrue(missingDefault.isBuiltInMeezan)
    }
}
