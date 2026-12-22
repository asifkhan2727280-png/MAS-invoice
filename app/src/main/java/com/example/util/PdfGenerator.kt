package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.CompanySettings
import com.example.data.model.DashboardStats
import com.example.data.model.DatedAmountEntry
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.Payment
import com.example.data.model.PaymentReceipt
import com.example.data.model.Quotation
import com.example.data.model.QuotationItem
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfGenerator {
    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = A4_WIDTH - (MARGIN * 2f)

    private fun docsDir(context: Context): File {
        val dir = File(context.cacheDir, "docs")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun generateInvoicePdf(
        context: Context,
        company: CompanySettings,
        invoice: Invoice,
        items: List<InvoiceItem>,
        payments: List<Payment> = emptyList(),
    ): File {
        val file = File(docsDir(context), "${invoice.invoiceNumber.replace("/", "_")}.pdf")
        val doc = PdfDocument()
        val lineItems = items.sortedBy { it.sortOrder }.map {
            PdfLineRow(it.itemName, it.description, it.unit, it.unitPrice, it.quantity, it.lineAmount)
        }
        val advanceEntries = DocumentBillingUtils.resolveAdvanceEntries(invoice)
        val paidEntries = payments.filter { it.invoiceId == invoice.id && it.amount > 0.001 }
            .sortedBy { it.paymentDate }
            .map { p ->
                val detail = listOfNotNull(
                    p.paymentMethod.takeIf { it.isNotBlank() },
                    p.referenceNo.takeIf { it.isNotBlank() },
                    p.receiptNumber.takeIf { it.isNotBlank() },
                ).joinToString(" • ")
                DatedAmountEntry(
                    amount = p.amount,
                    date = p.paymentDate,
                    method = p.paymentMethod,
                    note = detail,
                )
            }
        val qrPayload = if (company.paymentQrEnabled && invoice.remainingDue > 0.01) {
            PaymentQrGenerator.buildPaymentPayload(company, invoice)
        } else {
            null
        }
        drawBusinessDocument(
            context = context,
            doc = doc,
            docTypeTitle = "INVOICE",
            docNumberLabel = "INVOICE NUMBER",
            docNumber = invoice.invoiceNumber,
            dateLabel1 = "ISSUE DATE",
            date1 = PakistanTime.formatDisplayDate(invoice.issueDate),
            dateLabel2 = "DUE DATE",
            date2 = PakistanTime.formatDisplayDate(invoice.dueDate),
            statusText = invoice.paymentStatus.uppercase(),
            company = company,
            customerName = invoice.customerName,
            customerCompany = invoice.customerCompany,
            customerAddress = invoice.customerAddress,
            customerPhone = invoice.customerPhone,
            customerEmail = invoice.customerEmail,
            customerNtn = invoice.customerNtn,
            items = lineItems,
            summaryRows = DocumentBillingUtils.buildInvoiceSummaryRows(invoice),
            advanceEntries = advanceEntries,
            paidEntries = paidEntries,
            showDatedPaymentBoxes = true,
            termsText = company.termsAndConditions,
            notesText = buildString {
                if (invoice.notes.isNotBlank()) append(invoice.notes)
                if (invoice.transactionId.isNotBlank() || invoice.paymentProofProvider.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append("Online Payment Proof")
                    if (invoice.paymentProofProvider.isNotBlank()) append(" (${invoice.paymentProofProvider})")
                    if (invoice.transactionId.isNotBlank()) append(" — TID: ${invoice.transactionId}")
                    if (invoice.paymentProofBase64.isNotBlank()) append(" (Screenshot attached on Page 2)")
                }
            },
            signatureDate = PakistanTime.formatDisplayDate(invoice.issueDate),
            includeBankDetails = true,
            paymentQrPayload = qrPayload,
            signatureOverrideBase64 = invoice.signatureBase64,
            signedByOverride = invoice.signedBy,
            signedAtOverride = invoice.signedAt,
            stampOverrideBase64 = invoice.stampBase64,
        )
        if (invoice.paymentProofBase64.isNotBlank()) {
            drawPaymentProofPage(
                doc = doc,
                company = company,
                invoice = invoice,
            )
        }
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateQuotationPdf(
        context: Context,
        company: CompanySettings,
        quotation: Quotation,
        items: List<QuotationItem>,
    ): File {
        val file = File(docsDir(context), "${quotation.quotationNumber.replace("/", "_")}.pdf")
        val doc = PdfDocument()
        val lineItems = items.sortedBy { it.sortOrder }.map {
            PdfLineRow(it.itemName, it.description, it.unit, it.unitPrice, it.quantity, it.lineAmount)
        }
        drawBusinessDocument(
            context = context,
            doc = doc,
            docTypeTitle = "QUOTATION",
            docNumberLabel = "QUOTATION NUMBER",
            docNumber = quotation.quotationNumber,
            dateLabel1 = "QUOTATION DATE",
            date1 = PakistanTime.formatDisplayDate(quotation.quotationDate),
            dateLabel2 = "VALID UNTIL",
            date2 = PakistanTime.formatDisplayDate(quotation.validUntil),
            statusText = quotation.status.uppercase(),
            company = company,
            customerName = quotation.customerName,
            customerCompany = quotation.customerCompany,
            customerAddress = quotation.customerAddress,
            customerPhone = quotation.customerPhone,
            customerEmail = quotation.customerEmail,
            customerNtn = quotation.customerNtn,
            items = lineItems,
            summaryRows = DocumentBillingUtils.buildQuotationSummaryRows(quotation),
            advanceEntries = emptyList(),
            paidEntries = emptyList(),
            showDatedPaymentBoxes = false,
            termsText = quotation.termsAndConditions.ifBlank { company.termsAndConditions },
            notesText = quotation.notes,
            signatureDate = PakistanTime.formatDisplayDate(quotation.quotationDate),
            includeBankDetails = true,
        )
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateReceiptPdf(
        context: Context,
        company: CompanySettings,
        receipt: PaymentReceipt,
    ): File {
        val file = File(docsDir(context), "${receipt.receiptNumber.replace("/", "_")}.pdf")
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2942")
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }

        var y = 48f
        c.drawText("PAYMENT RECEIPT", MARGIN, y, titlePaint)
        drawLogoOrCrest(c, company, A4_WIDTH - MARGIN - 72f, 28f, 72f)
        y += 22f
        c.drawText(company.companyName.ifBlank { "MAS Engineering" }, MARGIN, y, boldPaint)
        y += 14f
        c.drawText(company.officeAddress, MARGIN, y, bodyPaint)
        y += 13f
        c.drawText("${company.email} | ${company.phone} | NTN: ${company.ntn}", MARGIN, y, bodyPaint)
        y += 18f
        c.drawLine(MARGIN, y, A4_WIDTH - MARGIN, y, linePaint)
        y += 28f

        val rows = listOf(
            "Receipt Number:" to receipt.receiptNumber,
            "Payment Date:" to PakistanTime.formatDisplayDate(receipt.paymentDate),
            "Customer:" to receipt.customerName,
            "Invoice Reference:" to receipt.invoiceNumber,
            "Payment Method:" to receipt.paymentMethod,
            "Reference / Cheque #:" to receipt.referenceNo.ifBlank { "-" },
            "Amount Received:" to CurrencyFormatter.pkr(receipt.amountPaid),
            "Remaining Balance:" to CurrencyFormatter.pkr(receipt.remainingBalance),
        )
        for ((label, value) in rows) {
            c.drawText(label, MARGIN, y, boldPaint)
            c.drawText(value, MARGIN + 180f, y, bodyPaint)
            y += 22f
            c.drawLine(MARGIN, y - 8f, A4_WIDTH - MARGIN, y - 8f, linePaint)
        }

        y += 40f
        drawSignatureBlock(c, company, y, PakistanTime.formatDisplayDate(receipt.paymentDate))
        doc.finishPage(page)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateReportPdf(
        context: Context,
        company: CompanySettings,
        stats: DashboardStats,
        invoices: List<Invoice>,
    ): File {
        val file = File(docsDir(context), "MAS_Financial_Report_${PakistanTime.todayIso()}.pdf")
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2942")
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 9.5f
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.75f
        }

        var y = 46f
        c.drawText("FINANCIAL & SALES REPORT", MARGIN, y, titlePaint)
        y += 18f
        c.drawText("${company.companyName} — Generated ${PakistanTime.nowReadable()}", MARGIN, y, bodyPaint)
        y += 14f
        c.drawLine(MARGIN, y, A4_WIDTH - MARGIN, y, linePaint)
        y += 22f

        val metrics = listOf(
            "Total Invoices" to stats.totalInvoices.toString(),
            "Total Quotations" to stats.totalQuotations.toString(),
            "Total Sales" to CurrencyFormatter.pkr(stats.totalSales),
            "Total Received" to CurrencyFormatter.pkr(stats.totalReceived),
            "Total Outstanding" to CurrencyFormatter.pkr(stats.totalOutstanding),
            "Paid / Partial / Unpaid / Overdue" to "${stats.paidInvoices} / ${stats.partialInvoices} / ${stats.unpaidInvoices} / ${stats.overdueInvoices}",
        )
        for ((k, v) in metrics) {
            c.drawText(k, MARGIN, y, boldPaint)
            c.drawText(v, MARGIN + 230f, y, bodyPaint)
            y += 18f
        }

        y += 16f
        c.drawText("MONTHLY BREAKDOWN", MARGIN, y, boldPaint)
        y += 14f
        c.drawLine(MARGIN, y, A4_WIDTH - MARGIN, y, linePaint)
        y += 16f
        for (m in stats.monthlyStats.take(12)) {
            c.drawText(m.monthKey, MARGIN, y, bodyPaint)
            c.drawText("${m.invoiceCount} inv", MARGIN + 90f, y, bodyPaint)
            c.drawText("Sales: ${CurrencyFormatter.pkr(m.totalSales)}", MARGIN + 160f, y, bodyPaint)
            c.drawText("Recv: ${CurrencyFormatter.pkr(m.totalReceived)}", MARGIN + 350f, y, bodyPaint)
            y += 16f
        }

        y += 18f
        c.drawText("RECENT INVOICES", MARGIN, y, boldPaint)
        y += 14f
        c.drawLine(MARGIN, y, A4_WIDTH - MARGIN, y, linePaint)
        y += 16f
        for (inv in invoices.take(16)) {
            if (y > A4_HEIGHT - 50f) break
            c.drawText(inv.invoiceNumber, MARGIN, y, bodyPaint)
            c.drawText(inv.customerName.take(24), MARGIN + 100f, y, bodyPaint)
            c.drawText(CurrencyFormatter.pkr(inv.totalAmount), MARGIN + 280f, y, bodyPaint)
            c.drawText("Due: ${CurrencyFormatter.pkr(inv.remainingDue)}", MARGIN + 410f, y, bodyPaint)
            y += 15f
        }

        doc.finishPage(page)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private data class PdfLineRow(
        val name: String,
        val description: String,
        val unit: String,
        val unitPrice: Double,
        val quantity: Double,
        val lineAmount: Double,
    )

    private fun resolvePdfTypeface(context: Context, familyName: String, isBold: Boolean): Typeface {
        val style = if (isBold) Typeface.BOLD else Typeface.NORMAL
        return try {
            val base = when (familyName) {
                "Serif" -> Typeface.SERIF
                "Monospace" -> Typeface.MONOSPACE
                "PlusJakarta" -> ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.SANS_SERIF
                "Inter" -> ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.SANS_SERIF
                else -> Typeface.SANS_SERIF
            }
            Typeface.create(base, style)
        } catch (_: Exception) {
            Typeface.create(Typeface.SANS_SERIF, style)
        }
    }

    private fun parsePdfColor(hex: String, fallback: Int): Int {
        return try {
            val clean = hex.trim()
            if (clean.isEmpty()) fallback else Color.parseColor(clean)
        } catch (_: Exception) {
            fallback
        }
    }

    private fun drawBusinessDocument(
        context: Context,
        doc: PdfDocument,
        docTypeTitle: String,
        docNumberLabel: String,
        docNumber: String,
        dateLabel1: String,
        date1: String,
        dateLabel2: String,
        date2: String,
        statusText: String,
        company: CompanySettings,
        customerName: String,
        customerCompany: String,
        customerAddress: String,
        customerPhone: String,
        customerEmail: String,
        customerNtn: String,
        items: List<PdfLineRow>,
        summaryRows: List<Pair<String, String>>,
        advanceEntries: List<DatedAmountEntry>,
        paidEntries: List<DatedAmountEntry>,
        showDatedPaymentBoxes: Boolean,
        termsText: String,
        notesText: String,
        signatureDate: String,
        includeBankDetails: Boolean,
        paymentQrPayload: String? = null,
        signatureOverrideBase64: String = "",
        signedByOverride: String = "",
        signedAtOverride: String = "",
        stampOverrideBase64: String = "",
    ) {
        val layoutStyle = InvoiceLayoutStyle.fromId(company.invoiceLayoutStyle)
        val palette = DocumentThemeUtils.resolve(company)
        val primaryInt = palette.primaryInt
        val secondaryInt = palette.secondaryInt
        val accentInt = palette.accentInt
        val bgTintInt = palette.bgTintInt
        val textPrimaryInt = DocumentThemeUtils.contrastOn(bgTintInt)
        val textMutedInt = if (palette.isDarkBg) Color.parseColor("#CBD5E1") else secondaryInt
        val dividerInt = if (palette.isDarkBg) Color.parseColor("#475569") else Color.parseColor("#CBD5E1")
        val softSurfaceInt = Color.argb(
            if (palette.isDarkBg) 38 else 16,
            Color.red(accentInt),
            Color.green(accentInt),
            Color.blue(accentInt),
        )

        val isCompact = layoutStyle == InvoiceLayoutStyle.COMPACT_DENSE
        val isMonospaceTech = layoutStyle == InvoiceLayoutStyle.MINIMAL_TECH_SLATE
        val isSidebar = layoutStyle == InvoiceLayoutStyle.CREATIVE_DESIGNER
        val isHeaderBand = layoutStyle == InvoiceLayoutStyle.CLASSIC_CORPORATE || layoutStyle == InvoiceLayoutStyle.BOLD_EXECUTIVE
        val isFramed = layoutStyle == InvoiceLayoutStyle.BORDERED_FRAME_ELEGANT
        val isSplitCards = layoutStyle == InvoiceLayoutStyle.SPLIT_COLUMN_MODERN

        val pageMargin = when {
            isCompact -> 28f
            isSidebar -> 42f
            isFramed -> 40f
            else -> MARGIN
        }
        val dataTypeface = if (isMonospaceTech) Typeface.MONOSPACE else Typeface.SANS_SERIF
        val dataBoldTypeface = Typeface.create(dataTypeface, Typeface.BOLD)
        val dataNormalTypeface = Typeface.create(dataTypeface, Typeface.NORMAL)

        val docBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isHeaderBand) Color.WHITE else accentInt
            textSize = if (isCompact) 9.5f else 11f
            typeface = Typeface.create(dataTypeface, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        val titleFontSizePt = company.titleFontSize.toFloat().coerceIn(14f, 36f)
        val isBoldTitle = company.titleFontWeight != "Normal"
        val customTitleColor = parsePdfColor(company.titleColorHex, primaryInt)
        val headerTitleColor = if (isHeaderBand && DocumentThemeUtils.isDarkColorInt(primaryInt)) Color.WHITE else customTitleColor
        val companyTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = headerTitleColor
            textSize = if (isCompact) (titleFontSizePt - 2f).coerceAtLeast(13f) else titleFontSizePt
            typeface = resolvePdfTypeface(context, company.titleFontFamily, isBoldTitle)
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isHeaderBand && DocumentThemeUtils.isDarkColorInt(primaryInt)) Color.parseColor("#E2E8F0") else textMutedInt
            textSize = if (isCompact) 8f else 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentInt
            textSize = if (isCompact) 7.4f else 8f
            typeface = dataBoldTypeface
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimaryInt
            textSize = if (isCompact) 8.6f else 9.5f
            typeface = dataBoldTypeface
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMutedInt
            textSize = if (isCompact) 8.1f else 9f
            typeface = dataNormalTypeface
        }
        val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMutedInt
            textSize = if (isCompact) 7.1f else 7.8f
            typeface = dataNormalTypeface
        }
        val smallRightBold = Paint(boldPaint).apply {
            textSize = if (isCompact) 7.3f else 8f
            textAlign = Paint.Align.RIGHT
        }
        val rightBoldPaint = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBodyPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerInt
            strokeWidth = 0.75f
            style = Paint.Style.STROKE
        }
        val accentBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentInt
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }
        val tableHeaderBg = Paint().apply {
            color = when {
                layoutStyle == InvoiceLayoutStyle.CLASSIC_CORPORATE ||
                    layoutStyle == InvoiceLayoutStyle.BOLD_EXECUTIVE ||
                    isMonospaceTech -> primaryInt
                else -> softSurfaceInt
            }
            style = Paint.Style.FILL
        }
        val tableHeaderTextPaint = Paint(boldPaint).apply {
            color = when {
                layoutStyle == InvoiceLayoutStyle.CLASSIC_CORPORATE ||
                    layoutStyle == InvoiceLayoutStyle.BOLD_EXECUTIVE ||
                    isMonospaceTech -> DocumentThemeUtils.contrastOn(primaryInt)
                else -> primaryInt
            }
        }
        val tableHeaderRightTextPaint = Paint(tableHeaderTextPaint).apply {
            textAlign = Paint.Align.RIGHT
        }

        fun paintPageBackgroundAndWatermark(canvas: Canvas) {
            canvas.drawColor(bgTintInt)
            when (layoutStyle) {
                InvoiceLayoutStyle.MODERN_MINIMALIST -> {
                    canvas.drawRect(0f, 0f, A4_WIDTH.toFloat(), 4f, Paint().apply { color = primaryInt })
                }
                InvoiceLayoutStyle.CREATIVE_DESIGNER -> {
                    canvas.drawRect(0f, 0f, 16f, A4_HEIGHT.toFloat(), Paint().apply { color = accentInt })
                }
                InvoiceLayoutStyle.BORDERED_FRAME_ELEGANT -> {
                    val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = primaryInt
                        strokeWidth = 2f
                        style = Paint.Style.STROKE
                    }
                    val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = accentInt
                        strokeWidth = 0.8f
                        style = Paint.Style.STROKE
                    }
                    canvas.drawRoundRect(RectF(16f, 16f, A4_WIDTH - 16f, A4_HEIGHT - 16f), 8f, 8f, outer)
                    canvas.drawRoundRect(RectF(21f, 21f, A4_WIDTH - 21f, A4_HEIGHT - 21f), 6f, 6f, inner)
                }
                InvoiceLayoutStyle.MINIMAL_TECH_SLATE -> {
                    canvas.drawRect(0f, 0f, A4_WIDTH.toFloat(), 3f, Paint().apply { color = accentInt })
                    canvas.drawRect(0f, A4_HEIGHT - 3f, A4_WIDTH.toFloat(), A4_HEIGHT.toFloat(), Paint().apply { color = primaryInt })
                }
                else -> {}
            }
            drawWatermarkOnPage(canvas, company, accentInt)
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNum).create())
        var c = page.canvas
        paintPageBackgroundAndWatermark(c)

        // Header Area
        var y = if (isCompact) 28f else 36f
        val bannerBmp = ImageEncodingUtils.decodeBase64ToBitmap(company.titleBannerBase64)
        if (isHeaderBand) {
            val bandHeight = if (layoutStyle == InvoiceLayoutStyle.BOLD_EXECUTIVE) 108f else 98f
            val bandPaint = Paint().apply { color = primaryInt; style = Paint.Style.FILL }
            c.drawRect(0f, 0f, A4_WIDTH.toFloat(), bandHeight, bandPaint)
            if (layoutStyle == InvoiceLayoutStyle.BOLD_EXECUTIVE) {
                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentInt }
                c.drawRoundRect(RectF(pageMargin, 16f, pageMargin + 92f, 32f), 4f, 4f, pillPaint)
                c.drawText(docTypeTitle, pageMargin + 8f, 27f, docBadgePaint)
            } else {
                c.drawText(docTypeTitle, pageMargin, 28f, docBadgePaint)
            }
            drawLogoOrCrest(c, company, A4_WIDTH - pageMargin - 66f, 18f, 66f, accentInt)
            var hy = 38f
            if (bannerBmp != null) {
                val maxW = 250f
                val maxH = 34f
                val aspect = bannerBmp.width.toFloat() / bannerBmp.height.coerceAtLeast(1)
                val drawW = minOf(maxW, maxH * aspect)
                val drawH = drawW / aspect
                c.drawBitmap(bannerBmp, null, RectF(pageMargin, hy, pageMargin + drawW, hy + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
                hy += drawH + 4f
            } else {
                hy += titleFontSizePt * 0.78f
                c.drawText(company.companyName.ifBlank { "MAS Engineering" }, pageMargin, hy, companyTitlePaint)
                hy += 13f
            }
            c.drawText(company.officeAddress, pageMargin, hy, headerSubPaint)
            hy += 11f
            c.drawText("Email: ${company.email} | Phone: ${company.phone} | NTN: ${company.ntn}", pageMargin, hy, headerSubPaint)
            y = bandHeight + 16f
        } else {
            if (layoutStyle == InvoiceLayoutStyle.CREATIVE_DESIGNER) {
                val pillRect = RectF(pageMargin, y - 12f, pageMargin + 92f, y + 4f)
                c.drawRoundRect(pillRect, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentInt })
                c.drawText(docTypeTitle, pageMargin + 8f, y - 1f, Paint(docBadgePaint).apply { color = Color.WHITE })
            } else {
                c.drawText(docTypeTitle, pageMargin, y, docBadgePaint)
            }
            drawLogoOrCrest(c, company, A4_WIDTH - pageMargin - 70f, y - 14f, 70f, primaryInt)

            if (bannerBmp != null) {
                y += 6f
                val maxW = 270f
                val maxH = 38f
                val aspect = bannerBmp.width.toFloat() / bannerBmp.height.coerceAtLeast(1)
                val drawW = minOf(maxW, maxH * aspect)
                val drawH = drawW / aspect
                c.drawBitmap(bannerBmp, null, RectF(pageMargin, y, pageMargin + drawW, y + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
                y += drawH + 10f
            } else {
                y += titleFontSizePt + 4f
                c.drawText(company.companyName.ifBlank { "MAS Engineering" }, pageMargin, y, companyTitlePaint)
                y += 14f
            }

            for (line in wrapText(company.officeAddress, headerSubPaint, 320f)) {
                c.drawText(line, pageMargin, y, headerSubPaint)
                y += 11f
            }
            c.drawText("Email: ${company.email}  |  Phone: ${company.phone}", pageMargin, y, headerSubPaint)
            y += 11f
            c.drawText("NTN: ${company.ntn}", pageMargin, y, headerSubPaint)
            y += 12f

            c.drawLine(pageMargin, y, A4_WIDTH - pageMargin, y, if (isMonospaceTech) accentBorderPaint else borderPaint)
            y += if (isCompact) 11f else 15f
        }

        // Second Band: Left = BILL TO, Right = Metadata
        val metaStartY = y
        val rightX = A4_WIDTH - pageMargin
        val contentRight = A4_WIDTH - pageMargin
        if (isSplitCards) {
            val midGap = 12f
            val colW = (A4_WIDTH - pageMargin * 2 - midGap) / 2f
            val boxH = 92f
            val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = softSurfaceInt }
            val leftCard = RectF(pageMargin, metaStartY - 8f, pageMargin + colW, metaStartY - 8f + boxH)
            val rightCard = RectF(pageMargin + colW + midGap, metaStartY - 8f, contentRight, metaStartY - 8f + boxH)
            c.drawRoundRect(leftCard, 6f, 6f, cardFill)
            c.drawRoundRect(leftCard, 6f, 6f, accentBorderPaint)
            c.drawRoundRect(rightCard, 6f, 6f, cardFill)
            c.drawRoundRect(rightCard, 6f, 6f, accentBorderPaint)
        }

        val billPad = if (isSplitCards) 8f else 0f
        y += billPad
        c.drawText("BILL TO", pageMargin + billPad, y, labelPaint)
        y += 13f
        c.drawText(customerName, pageMargin + billPad, y, boldPaint)
        y += 12f
        if (customerCompany.isNotBlank()) {
            c.drawText(customerCompany, pageMargin + billPad, y, bodyPaint)
            y += 11f
        }
        if (customerAddress.isNotBlank()) {
            for (line in wrapText(customerAddress, bodyPaint, 230f)) {
                c.drawText(line, pageMargin + billPad, y, bodyPaint)
                y += 11f
            }
        }
        if (customerPhone.isNotBlank()) {
            c.drawText("Phone: $customerPhone", pageMargin + billPad, y, bodyPaint)
            y += 11f
        }
        if (customerEmail.isNotBlank()) {
            c.drawText("Email: $customerEmail", pageMargin + billPad, y, bodyPaint)
            y += 11f
        }
        if (customerNtn.isNotBlank()) {
            c.drawText("NTN: $customerNtn", pageMargin + billPad, y, bodyPaint)
            y += 11f
        }

        var my = metaStartY + billPad
        val metaRight = rightX - billPad
        c.drawText("$docNumberLabel: $docNumber", metaRight, my, Paint(rightBoldPaint).apply { color = primaryInt })
        my += 12f
        c.drawText("$dateLabel1: $date1   |   $dateLabel2: $date2", metaRight, my, rightBodyPaint)
        my += 12f
        c.drawText("STATUS: $statusText", metaRight, my, Paint(rightBoldPaint).apply { color = accentInt })
        my += 9f

        y = maxOf(y, my) + if (isCompact) 8f else 12f

        // Items Table Header
        val priceColX = contentRight - 170f
        val qtyColX = contentRight - 95f
        fun drawTableHeader(startY: Float): Float {
            val h = if (isCompact) 19f else 22f
            c.drawRect(pageMargin, startY, contentRight, startY + h, tableHeaderBg)
            c.drawLine(pageMargin, startY, contentRight, startY, borderPaint)
            c.drawLine(pageMargin, startY + h, contentRight, startY + h, borderPaint)
            if (layoutStyle == InvoiceLayoutStyle.CLASSIC_CORPORATE) {
                c.drawLine(pageMargin, startY, pageMargin, startY + h, borderPaint)
                c.drawLine(contentRight, startY, contentRight, startY + h, borderPaint)
            }
            val ty = startY + (h * 0.68f)
            c.drawText("ITEM", pageMargin + 6f, ty, tableHeaderTextPaint)
            c.drawText("PRICE", priceColX, ty, tableHeaderRightTextPaint)
            c.drawText("QUANTITY", qtyColX, ty, tableHeaderRightTextPaint)
            c.drawText("AMOUNT", contentRight - 6f, ty, tableHeaderRightTextPaint)
            return startY + h + if (isCompact) 5f else 7f
        }

        y = drawTableHeader(y)

        for ((index, item) in items.withIndex()) {
            val descLines = if (item.description.isNotBlank()) wrapText(item.description, bodyPaint, 230f) else emptyList()
            val stepDesc = if (isCompact) 9.5f else 11f
            val rowHeight = (if (isCompact) 13f else 16f) + (descLines.size * stepDesc) + (if (isCompact) 5f else 8f)
            if (y + rowHeight > A4_HEIGHT - 125f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNum).create())
                c = page.canvas
                paintPageBackgroundAndWatermark(c)
                y = drawTableHeader(if (isFramed) 42f else 36f)
            }

            if (isSidebar && index % 2 == 1) {
                c.drawRect(pageMargin, y - 6f, contentRight, y + rowHeight - 6f, Paint().apply { color = softSurfaceInt })
            }

            c.drawText(item.name, pageMargin + 6f, y + 4f, boldPaint)
            c.drawText(CurrencyFormatter.numberOnly(item.unitPrice), priceColX, y + 4f, rightBodyPaint)
            val qtyStr = if (item.quantity % 1.0 == 0.0) "${item.quantity.toInt()} ${item.unit}" else "${item.quantity} ${item.unit}"
            c.drawText(qtyStr, qtyColX, y + 4f, rightBodyPaint)
            c.drawText(CurrencyFormatter.numberOnly(item.lineAmount), contentRight - 6f, y + 4f, rightBoldPaint)

            var dy = y + (if (isCompact) 13.5f else 16f)
            for (dLine in descLines) {
                c.drawText(dLine, pageMargin + 6f, dy, bodyPaint)
                dy += stepDesc
            }
            if (layoutStyle == InvoiceLayoutStyle.CLASSIC_CORPORATE) {
                val topRow = y - 6f
                val botRow = dy + 2f
                c.drawRect(pageMargin, topRow, contentRight, botRow, borderPaint)
                c.drawLine(priceColX + 8f, topRow, priceColX + 8f, botRow, borderPaint)
                c.drawLine(qtyColX + 8f, topRow, qtyColX + 8f, botRow, borderPaint)
            } else {
                c.drawLine(pageMargin, dy + 2f, contentRight, dy + 2f, borderPaint)
            }
            y = dy + if (isCompact) 6f else 9f
        }

        val headerH = if (isCompact) 14f else 16f
        val rowStep = if (isCompact) 11f else 13f
        val datedBoxesEstimatedHeight = if (showDatedPaymentBoxes) {
            val advH = headerH + 6f + (advanceEntries.size.coerceAtLeast(1) * rowStep) + 6f
            val paidH = headerH + 6f + (paidEntries.size.coerceAtLeast(1) * rowStep) + 6f
            advH + paidH
        } else 0f
        val summaryEstimatedHeight = summaryRows.size * (if (isCompact) 13.5f else 15.5f)
        val estimatedFooterHeight = maxOf(summaryEstimatedHeight, datedBoxesEstimatedHeight) + 185f
        if (y + estimatedFooterHeight > A4_HEIGHT - 34f) {
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNum).create())
            c = page.canvas
            paintPageBackgroundAndWatermark(c)
            y = if (isFramed) 44f else 38f
        }

        val sectionTopY = y + 6f
        var boxesEndY = sectionTopY
        if (showDatedPaymentBoxes) {
            val boxWidth = 250f
            val boxLeft = pageMargin

            fun drawDatedAmountBox(
                title: String,
                entries: List<DatedAmountEntry>,
                emptyLabel: String,
                startY: Float,
            ): Float {
                val total = entries.sumOf { it.amount }
                val rowCount = entries.size.coerceAtLeast(1)
                val contentH = 6f + (rowCount * rowStep)
                val boxH = headerH + contentH
                val boxHeaderFill = Paint().apply { color = softSurfaceInt; style = Paint.Style.FILL }
                c.drawRect(boxLeft, startY, boxLeft + boxWidth, startY + headerH, boxHeaderFill)
                c.drawRect(boxLeft, startY, boxLeft + boxWidth, startY + boxH, if (isMonospaceTech) accentBorderPaint else borderPaint)
                c.drawText(title, boxLeft + 6f, startY + (headerH * 0.7f), labelPaint)
                c.drawText(CurrencyFormatter.pkr(total), boxLeft + boxWidth - 6f, startY + (headerH * 0.7f), smallRightBold)

                var ry = startY + headerH + 10.5f
                if (entries.isEmpty()) {
                    c.drawText(emptyLabel, boxLeft + 6f, ry, smallPaint)
                } else {
                    for (entry in entries) {
                        val dateTxt = PakistanTime.formatDisplayDate(entry.date).ifBlank { entry.date }
                        val extra = entry.note.ifBlank { entry.method }.take(20)
                        val leftTxt = if (extra.isNotBlank()) "$dateTxt • $extra" else dateTxt
                        c.drawText(leftTxt, boxLeft + 6f, ry, smallPaint)
                        c.drawText(CurrencyFormatter.pkr(entry.amount), boxLeft + boxWidth - 6f, ry, smallRightBold)
                        ry += rowStep
                    }
                }
                return startY + boxH + 6f
            }

            boxesEndY = drawDatedAmountBox("ADVANCE AMOUNT", advanceEntries, "No advance recorded", boxesEndY)
            boxesEndY = drawDatedAmountBox("PAID AMOUNT", paidEntries, "No payments recorded", boxesEndY)
        }

        var summaryY = sectionTopY + 11f
        val sumLabelX = contentRight - 225f
        val sumValX = contentRight - 6f
        for ((idx, pair) in summaryRows.withIndex()) {
            val isLast = idx == summaryRows.lastIndex
            if (isLast) {
                val fillPaint = Paint().apply {
                    color = if (layoutStyle == InvoiceLayoutStyle.BOLD_EXECUTIVE || layoutStyle == InvoiceLayoutStyle.CLASSIC_CORPORATE) primaryInt else softSurfaceInt
                    style = Paint.Style.FILL
                }
                c.drawRect(sumLabelX - 8f, summaryY - 10f, contentRight, summaryY + 7f, fillPaint)
                c.drawLine(sumLabelX - 8f, summaryY - 10f, contentRight, summaryY - 10f, borderPaint)
            }
            val labelP = if (isLast) {
                Paint(boldPaint).apply {
                    if (layoutStyle == InvoiceLayoutStyle.BOLD_EXECUTIVE || layoutStyle == InvoiceLayoutStyle.CLASSIC_CORPORATE) {
                        color = DocumentThemeUtils.contrastOn(primaryInt)
                    }
                }
            } else bodyPaint
            val valP = if (isLast) {
                Paint(rightBoldPaint).apply {
                    if (layoutStyle == InvoiceLayoutStyle.BOLD_EXECUTIVE || layoutStyle == InvoiceLayoutStyle.CLASSIC_CORPORATE) {
                        color = DocumentThemeUtils.contrastOn(primaryInt)
                    }
                }
            } else rightBodyPaint

            c.drawText(pair.first, sumLabelX, summaryY + 1f, labelP)
            c.drawText(pair.second, sumValX, summaryY + 1f, valP)
            summaryY += if (isCompact) 13.5f else 15.5f
        }

        y = maxOf(boxesEndY, summaryY) + 8f
        c.drawLine(pageMargin, y, contentRight, y, borderPaint)
        y += 13f

        val hasQrBox = showDatedPaymentBoxes && company.paymentQrEnabled && !paymentQrPayload.isNullOrBlank()
        val footerTextWrapW = if (hasQrBox) 242f else 290f

        val footerStartY = y
        if (includeBankDetails) {
            c.drawText("BANK DETAILS & PAYMENT TERMS", pageMargin, y, labelPaint)
            y += 12f
            c.drawText("${company.bankName} — ${company.branchName}", pageMargin, y, boldPaint)
            y += 11f
            c.drawText("Title: ${company.accountTitle} | A/C: ${company.accountNumber}", pageMargin, y, bodyPaint)
            y += 11f
            c.drawText("IBAN: ${company.iban}", pageMargin, y, bodyPaint)
            y += 12f
            if (company.paymentInstructions.isNotBlank()) {
                for (line in wrapText(company.paymentInstructions, bodyPaint, footerTextWrapW).take(2)) {
                    c.drawText(line, pageMargin, y, bodyPaint)
                    y += 10.5f
                }
            }
        }
        if (termsText.isNotBlank()) {
            y += 4f
            c.drawText("TERMS & CONDITIONS", pageMargin, y, labelPaint)
            y += 11f
            for (line in wrapText(termsText, bodyPaint, footerTextWrapW).take(3)) {
                c.drawText(line, pageMargin, y, bodyPaint)
                y += 10.5f
            }
        }
        if (notesText.isNotBlank()) {
            y += 4f
            for (line in wrapText("Note: $notesText", bodyPaint, footerTextWrapW).take(2)) {
                c.drawText(line, pageMargin, y, bodyPaint)
                y += 10.5f
            }
        }
        if (company.agreementStatement.isNotBlank()) {
            y += 4f
            for (line in wrapText(company.agreementStatement, bodyPaint, footerTextWrapW).take(2)) {
                c.drawText(line, pageMargin, y, bodyPaint)
                y += 10.5f
            }
        }

        if (hasQrBox && paymentQrPayload != null) {
            val defaultQrOpt = PaymentQrGenerator.resolveDefaultQrOption(company)
            val qrBmp = PaymentQrGenerator.resolveQrBitmap(context, defaultQrOpt)
                ?: PaymentQrGenerator.generateQrBitmap(paymentQrPayload, 220)
            if (qrBmp != null) {
                val qrBoxSize = 82f
                val qrBoxLeft = A4_WIDTH - pageMargin - 246f - (qrBoxSize - 74f)
                val qrBoxTop = footerStartY - 4f
                val qrCardRect = RectF(qrBoxLeft, qrBoxTop, qrBoxLeft + qrBoxSize, qrBoxTop + qrBoxSize + 20f)
                val qrCardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
                c.drawRoundRect(qrCardRect, 5f, 5f, qrCardBg)
                c.drawRoundRect(qrCardRect, 5f, 5f, borderPaint)

                val qrTitlePaint = Paint(labelPaint).apply {
                    textSize = 6.5f
                    textAlign = Paint.Align.CENTER
                }
                c.drawText("SCAN TO PAY", qrCardRect.centerX(), qrBoxTop + 9.5f, qrTitlePaint)
                val inset = 4f
                val bmpRect = RectF(
                    qrBoxLeft + inset,
                    qrBoxTop + 11.5f,
                    qrBoxLeft + qrBoxSize - inset,
                    qrBoxTop + qrBoxSize - (inset - 2f),
                )
                c.drawBitmap(qrBmp, null, bmpRect, Paint(Paint.FILTER_BITMAP_FLAG))
                val modeCaption = defaultQrOpt.label.take(18)
                val qrSubPaint = Paint(smallPaint).apply {
                    textSize = 6.1f
                    textAlign = Paint.Align.CENTER
                }
                c.drawText(modeCaption, qrCardRect.centerX(), qrBoxTop + qrBoxSize + 13.5f, qrSubPaint)
            }
        }

        drawSignatureBlock(
            c = c,
            company = company,
            topY = maxOf(footerStartY + 12f, y - 40f),
            signatureDate = signedAtOverride.ifBlank { signatureDate },
            pageMargin = pageMargin,
            textPrimaryInt = textPrimaryInt,
            textMutedInt = textMutedInt,
            signatureOverrideBase64 = signatureOverrideBase64,
            signedByOverride = signedByOverride,
            stampOverrideBase64 = stampOverrideBase64,
        )

        doc.finishPage(page)
    }

    private fun drawWatermarkOnPage(
        c: Canvas,
        company: CompanySettings,
        accentInt: Int,
    ) {
        if (!company.watermarkEnabled) return
        val cx = A4_WIDTH / 2f
        val cy = A4_HEIGHT / 2f
        val bmp = ImageEncodingUtils.decodeBase64ToBitmap(company.logoBase64)
        c.save()
        c.rotate(DocumentThemeUtils.WATERMARK_ANGLE_DEGREES, cx, cy)
        val alphaInt = (DocumentThemeUtils.WATERMARK_OPACITY * 255f).toInt().coerceIn(0, 255) // 51 = 20%
        if (bmp != null) {
            val maxSize = 240f
            val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
            val drawW = if (aspect >= 1f) maxSize else maxSize * aspect
            val drawH = if (aspect >= 1f) maxSize / aspect else maxSize
            val dest = RectF(cx - drawW / 2f, cy - drawH / 2f, cx + drawW / 2f, cy + drawH / 2f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = alphaInt }
            c.drawBitmap(bmp, null, dest, paint)
        } else {
            val rect = RectF(cx - 110f, cy - 68f, cx + 110f, cy + 68f)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentInt
                alpha = alphaInt
                strokeWidth = 3f
                style = Paint.Style.STROKE
            }
            val bigText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentInt
                alpha = alphaInt
                textSize = 46f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val subText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentInt
                alpha = alphaInt
                textSize = 14f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            c.drawRoundRect(rect, 12f, 12f, stroke)
            c.drawText("MAS", cx, cy + 6f, bigText)
            c.drawText("ENGINEERING", cx, cy + 28f, subText)
        }
        c.restore()
    }

    private fun drawLogoOrCrest(
        c: Canvas,
        company: CompanySettings,
        left: Float,
        top: Float,
        size: Float,
        crestColorInt: Int = Color.parseColor("#0F2942"),
    ) {
        val bmp = ImageEncodingUtils.decodeBase64ToBitmap(company.logoBase64)
        if (bmp != null) {
            val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
            val drawW = if (aspect >= 1f) size else size * aspect
            val drawH = if (aspect >= 1f) size / aspect else size
            val dest = RectF(left + (size - drawW), top, left + size, top + drawH)
            c.drawBitmap(bmp, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
            return
        }

        // Default clean geometric MAS Engineering monogram crest
        val rect = RectF(left, top, left + size, top + size * 0.68f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = crestColorInt
            style = Paint.Style.FILL
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#38BDF8")
            textSize = 6.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        c.drawRoundRect(rect, 6f, 6f, bgPaint)
        c.drawText("MAS", rect.centerX(), rect.centerY() + 2f, textPaint)
        c.drawText("ENGINEERING", rect.centerX(), rect.centerY() + 13f, subPaint)
    }

    private fun drawSignatureBlock(
        c: Canvas,
        company: CompanySettings,
        topY: Float,
        signatureDate: String,
        pageMargin: Float = MARGIN,
        textPrimaryInt: Int = Color.parseColor("#0F172A"),
        textMutedInt: Int = Color.parseColor("#475569"),
        signatureOverrideBase64: String = "",
        signedByOverride: String = "",
        stampOverrideBase64: String = "",
    ) {
        val sigX = A4_WIDTH - pageMargin - 160f
        val rightX = A4_WIDTH - pageMargin
        val resolvedStamp = stampOverrideBase64.ifBlank {
            if (company.autoAttachStamp) company.stampBase64 else ""
        }
        val stampBmp = ImageEncodingUtils.decodeBase64ToBitmap(resolvedStamp)
        if (stampBmp != null) {
            val maxStampSize = 48f
            val aspect = stampBmp.width.toFloat() / stampBmp.height.coerceAtLeast(1).toFloat()
            val drawW = if (aspect >= 1f) maxStampSize else maxStampSize * aspect
            val drawH = if (aspect >= 1f) maxStampSize / aspect else maxStampSize
            val stampLeft = sigX - 8f
            val stampTop = (topY + 42f - drawH).coerceAtLeast(topY - 12f)
            val stampDest = RectF(stampLeft, stampTop, stampLeft + drawW, stampTop + drawH)
            val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = 235 // subtle ink-on-paper realism
            }
            c.drawBitmap(stampBmp, null, stampDest, stampPaint)
        }
        val resolvedSig = signatureOverrideBase64.ifBlank { company.signatureBase64 }
        val sigBmp = ImageEncodingUtils.decodeBase64ToBitmap(resolvedSig)
        if (sigBmp != null) {
            val destLeft = if (stampBmp != null) sigX + 42f else sigX + 20f
            val dest = RectF(destLeft, topY, rightX - 6f, topY + 38f)
            c.drawBitmap(sigBmp, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val lineY = topY + 42f
        val linePaint = Paint().apply {
            color = textMutedInt
            strokeWidth = 0.75f
        }
        c.drawLine(sigX, lineY, rightX, lineY, linePaint)

        val boldRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimaryInt
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val bodyRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMutedInt
            textSize = 8f
            textAlign = Paint.Align.RIGHT
        }
        val signerLabel = signedByOverride.ifBlank { company.authorizedPerson.ifBlank { "Authorized Signatory" } }
        c.drawText(signerLabel, rightX, lineY + 12f, boldRight)
        c.drawText(company.companyName.ifBlank { "MAS Engineering" }, rightX, lineY + 23f, bodyRight)
        c.drawText("Authorized Signature  |  Date: $signatureDate", rightX, lineY + 34f, bodyRight)
    }

    private fun drawPaymentProofPage(
        doc: PdfDocument,
        company: CompanySettings,
        invoice: Invoice,
    ) {
        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 2).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val navy = Color.parseColor("#0F2942")
        val slate = Color.parseColor("#475569")
        val border = Color.parseColor("#CBD5E1")
        val softBg = Color.parseColor("#F1F5F9")

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val valueBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = border
            strokeWidth = 0.9f
        }

        var y = 44f
        c.drawText("PAYMENT PROOF ATTACHMENT", MARGIN, y, titlePaint)
        drawLogoOrCrest(c, company, A4_WIDTH - MARGIN - 64f, 24f, 64f)
        y += 18f
        c.drawText(company.companyName.ifBlank { "MAS Engineering" }, MARGIN, y, valueBoldPaint)
        y += 14f
        c.drawText("Invoice: ${invoice.invoiceNumber}  |  Client: ${invoice.customerName}", MARGIN, y, valuePaint)
        y += 16f
        c.drawLine(MARGIN, y, A4_WIDTH - MARGIN, y, linePaint)
        y += 16f

        // Metadata summary box
        val metaRect = RectF(MARGIN, y, A4_WIDTH - MARGIN, y + 62f)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = softBg
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = border
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }
        c.drawRoundRect(metaRect, 6f, 6f, fillPaint)
        c.drawRoundRect(metaRect, 6f, 6f, strokePaint)

        c.drawText("PAYMENT CHANNEL / PROVIDER", MARGIN + 12f, y + 18f, labelPaint)
        c.drawText(invoice.paymentProofProvider.ifBlank { invoice.paymentMethod.ifBlank { "Online Payment" } }, MARGIN + 12f, y + 36f, valueBoldPaint)

        val midX = A4_WIDTH / 2f
        c.drawText("TRANSACTION ID (TID)", midX, y + 18f, labelPaint)
        c.drawText(invoice.transactionId.ifBlank { "Not specified" }, midX, y + 36f, valueBoldPaint)

        c.drawText(
            "Issue Date: ${PakistanTime.formatDisplayDate(invoice.issueDate)}  |  Amount Paid: ${CurrencyFormatter.pkr(invoice.amountPaid)}",
            MARGIN + 12f,
            y + 53f,
            labelPaint,
        )

        y += 80f

        val maxImgW = A4_WIDTH - MARGIN * 2f
        val maxImgH = A4_HEIGHT - y - 56f
        val imgFrame = RectF(MARGIN, y, MARGIN + maxImgW, y + maxImgH)
        c.drawRoundRect(imgFrame, 6f, 6f, strokePaint)

        val proofBmp = ImageEncodingUtils.decodeBase64ToBitmap(invoice.paymentProofBase64)
        if (proofBmp != null) {
            val pad = 12f
            val availW = maxImgW - pad * 2f
            val availH = maxImgH - pad * 2f
            val aspect = proofBmp.width.toFloat() / proofBmp.height.coerceAtLeast(1).toFloat()
            val drawW: Float
            val drawH: Float
            if (availW / availH > aspect) {
                drawH = availH
                drawW = availH * aspect
            } else {
                drawW = availW
                drawH = availW / aspect
            }
            val left = MARGIN + (maxImgW - drawW) / 2f
            val top = y + (maxImgH - drawH) / 2f
            c.drawBitmap(proofBmp, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate
            textSize = 8f
            textAlign = Paint.Align.CENTER
        }
        c.drawText(
            "Page 2 — Payment proof screenshot attached to ${invoice.invoiceNumber} • ${company.companyName.ifBlank { "MAS Engineering" }}",
            A4_WIDTH / 2f,
            A4_HEIGHT - 24f,
            footerPaint,
        )
        doc.finishPage(page)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return emptyList()
        val result = mutableListOf<String>()
        for (paragraph in text.split("\n")) {
            val words = paragraph.trim().split(Regex("\\s+"))
            var current = ""
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = candidate
                } else {
                    if (current.isNotEmpty()) result.add(current)
                    current = word
                }
            }
            if (current.isNotEmpty()) result.add(current)
        }
        return result
    }

    fun uriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun openOrSharePdf(context: Context, file: File, chooserTitle: String) {
        val uri = uriForFile(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun sharePdfViaWhatsApp(context: Context, file: File, phone: String, message: String) {
        val uri = uriForFile(context, file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val pm = context.packageManager
        val waPackage = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: Exception) {
                false
            }
        }
        if (waPackage != null) {
            sendIntent.setPackage(waPackage)
            context.startActivity(sendIntent)
        } else {
            context.startActivity(Intent.createChooser(sendIntent, "Share PDF via WhatsApp"))
        }
    }

    fun sharePdfViaEmail(context: Context, file: File, recipientEmail: String, subject: String, body: String) {
        val uri = uriForFile(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            if (recipientEmail.isNotBlank()) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(recipientEmail.trim()))
            }
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Send PDF via Email"))
    }

    fun printPdf(context: Context, file: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback,
            ) {
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
    }

    fun writeCsvAndShare(context: Context, fileName: String, csvContent: String, chooserTitle: String) {
        val file = File(docsDir(context), fileName)
        file.writeText(csvContent)
        val uri = uriForFile(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
