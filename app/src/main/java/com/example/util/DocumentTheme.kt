package com.example.util

import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import com.example.data.model.CompanySettings

enum class InvoiceLayoutStyle(
    val id: String,
    val displayName: String,
    val description: String,
) {
    MODERN_MINIMALIST(
        id = "MODERN_MINIMALIST",
        displayName = "Modern Minimalist",
        description = "Clean whitespace, subtle grey dividers, refined typography & crisp alignment",
    ),
    CLASSIC_CORPORATE(
        id = "CLASSIC_CORPORATE",
        displayName = "Classic Corporate",
        description = "Traditional formal grid, dark header banner, full bordered cells & dividers",
    ),
    BOLD_EXECUTIVE(
        id = "BOLD_EXECUTIVE",
        displayName = "Bold Executive",
        description = "Full-width colored header block, high-contrast totals bar & prominent branding",
    ),
    CREATIVE_DESIGNER(
        id = "CREATIVE_DESIGNER",
        displayName = "Creative / Designer",
        description = "Asymmetrical layout, vertical accent sidebar & contemporary pill badges",
    ),
    COMPACT_DENSE(
        id = "COMPACT_DENSE",
        displayName = "Compact / Dense",
        description = "Tight row heights & condensed multi-item summary grid for long bills",
    ),
    SPLIT_COLUMN_MODERN(
        id = "SPLIT_COLUMN_MODERN",
        displayName = "Split-Column Modern",
        description = "Side-by-side client & document metadata cards inside styled accent containers",
    ),
    BORDERED_FRAME_ELEGANT(
        id = "BORDERED_FRAME_ELEGANT",
        displayName = "Bordered Frame Elegant",
        description = "Outer double-frame border wrapping the A4 sheet with rounded inner cards",
    ),
    MINIMAL_TECH_SLATE(
        id = "MINIMAL_TECH_SLATE",
        displayName = "Minimal Tech / Slate",
        description = "Slate aesthetic with sharp angular borders & monospace/sans-serif mix",
    );

    companion object {
        fun fromId(id: String?): InvoiceLayoutStyle =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: MODERN_MINIMALIST
    }
}

data class InvoiceColorPreset(
    val name: String,
    val primaryHex: String,
    val secondaryHex: String,
    val accentHex: String,
    val bgTintHex: String,
)

data class ResolvedDocumentPalette(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val bgTint: Color,
    val primaryInt: Int,
    val secondaryInt: Int,
    val accentInt: Int,
    val bgTintInt: Int,
    val isDarkBg: Boolean,
)

object DocumentThemeUtils {
    const val WATERMARK_OPACITY = 0.2f
    const val WATERMARK_ANGLE_DEGREES = 45f

    val presets: List<InvoiceColorPreset> = listOf(
        InvoiceColorPreset("MAS Navy", "#0F2942", "#334155", "#0284C7", "#FFFFFF"),
        InvoiceColorPreset("Executive Emerald", "#064E3B", "#374151", "#059669", "#F7FCFA"),
        InvoiceColorPreset("Royal Indigo", "#1E1B4B", "#475569", "#4F46E5", "#FAFAFF"),
        InvoiceColorPreset("Industrial Crimson", "#7F1D1D", "#3F3F46", "#DC2626", "#FFFBFB"),
        InvoiceColorPreset("Tech Dark Slate", "#0F172A", "#94A3B8", "#38BDF8", "#1E293B"),
        InvoiceColorPreset("Steel Amber", "#1F2937", "#4B5563", "#D97706", "#FFFCF5"),
        InvoiceColorPreset("Modern Graphite", "#18181B", "#52525B", "#0D9488", "#FFFFFF"),
    )

    val primarySwatches = listOf("#0F2942", "#064E3B", "#1E1B4B", "#7F1D1D", "#0F172A", "#1F2937", "#18181B")
    val secondarySwatches = listOf("#334155", "#475569", "#374151", "#52525B", "#64748B", "#94A3B8", "#1E293B")
    val accentSwatches = listOf("#0284C7", "#059669", "#4F46E5", "#DC2626", "#D97706", "#0D9488", "#38BDF8")
    val bgTintSwatches = listOf("#FFFFFF", "#F8FAFC", "#F7FCFA", "#FAFAFF", "#FFFBFB", "#FFFCF5", "#1E293B")

    fun parseColorInt(hex: String?, fallbackHex: String): Int {
        val clean = hex?.trim().orEmpty()
        return try {
            if (clean.isEmpty()) AndroidColor.parseColor(fallbackHex) else AndroidColor.parseColor(clean)
        } catch (_: Exception) {
            AndroidColor.parseColor(fallbackHex)
        }
    }

    fun isDarkColorInt(colorInt: Int): Boolean {
        val r = AndroidColor.red(colorInt) / 255.0
        val g = AndroidColor.green(colorInt) / 255.0
        val b = AndroidColor.blue(colorInt) / 255.0
        val luminance = (0.299 * r) + (0.587 * g) + (0.114 * b)
        return luminance < 0.5
    }

    fun resolve(company: CompanySettings): ResolvedDocumentPalette {
        val pInt = parseColorInt(company.invoicePrimaryColorHex, "#0F2942")
        val sInt = parseColorInt(company.invoiceSecondaryColorHex, "#334155")
        val aInt = parseColorInt(company.invoiceAccentColorHex, "#0284C7")
        val bgInt = parseColorInt(company.invoiceBgTintHex, "#FFFFFF")
        return ResolvedDocumentPalette(
            primary = Color(pInt),
            secondary = Color(sInt),
            accent = Color(aInt),
            bgTint = Color(bgInt),
            primaryInt = pInt,
            secondaryInt = sInt,
            accentInt = aInt,
            bgTintInt = bgInt,
            isDarkBg = isDarkColorInt(bgInt),
        )
    }

    fun contrastOn(colorInt: Int): Int =
        if (isDarkColorInt(colorInt)) AndroidColor.WHITE else AndroidColor.parseColor("#0F172A")

    fun contrastComposeOn(colorInt: Int): Color = Color(contrastOn(colorInt))
}
