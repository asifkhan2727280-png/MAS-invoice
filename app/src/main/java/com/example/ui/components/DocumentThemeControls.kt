package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CompanySettings
import com.example.util.DocumentThemeUtils
import com.example.util.InvoiceLayoutStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceLayoutStylePicker(
    selectedStyleId: String,
    onSelect: (InvoiceLayoutStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeStyle = InvoiceLayoutStyle.fromId(selectedStyleId)
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
        ) {
            OutlinedTextField(
                value = activeStyle.displayName,
                onValueChange = {},
                readOnly = true,
                label = { Text("A4 Invoice Design Layout (8 Styles)") },
                supportingText = { Text(activeStyle.description) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("invoice_layout_style_dropdown"),
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                InvoiceLayoutStyle.entries.forEach { style ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(style.displayName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    style.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        onClick = {
                            onSelect(style)
                            expanded = false
                        },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InvoiceLayoutStyle.entries.forEach { style ->
                FilterChip(
                    selected = activeStyle == style,
                    onClick = { onSelect(style) },
                    label = { Text(style.displayName) },
                    modifier = Modifier.testTag("layout_chip_${style.id}"),
                )
            }
        }
    }
}

@Composable
fun DocumentColorSchemePicker(
    primaryHex: String,
    secondaryHex: String,
    accentHex: String,
    bgTintHex: String,
    onUpdateColors: (primary: String, secondary: String, accent: String, bgTint: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Quick Color Theme Palettes", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DocumentThemeUtils.presets.forEach { preset ->
                val isSelected =
                    primaryHex.equals(preset.primaryHex, ignoreCase = true) &&
                        accentHex.equals(preset.accentHex, ignoreCase = true) &&
                        bgTintHex.equals(preset.bgTintHex, ignoreCase = true)
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        onUpdateColors(
                            preset.primaryHex,
                            preset.secondaryHex,
                            preset.accentHex,
                            preset.bgTintHex,
                        )
                    },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(parseHexColorSafe(preset.primaryHex))
                                .border(1.dp, parseHexColorSafe(preset.accentHex), CircleShape),
                        )
                    },
                    label = { Text(preset.name) },
                )
            }
        }

        ColorChannelEditor(
            label = "Primary Color (Headers & Key Bars)",
            hex = primaryHex,
            swatches = DocumentThemeUtils.primarySwatches,
            onChange = { newPrimary -> onUpdateColors(newPrimary, secondaryHex, accentHex, bgTintHex) },
        )
        ColorChannelEditor(
            label = "Secondary Color (Body & Table Borders)",
            hex = secondaryHex,
            swatches = DocumentThemeUtils.secondarySwatches,
            onChange = { newSecondary -> onUpdateColors(primaryHex, newSecondary, accentHex, bgTintHex) },
        )
        ColorChannelEditor(
            label = "Accent Color (Badges, Sidebar & Highlights)",
            hex = accentHex,
            swatches = DocumentThemeUtils.accentSwatches,
            onChange = { newAccent -> onUpdateColors(primaryHex, secondaryHex, newAccent, bgTintHex) },
        )
        ColorChannelEditor(
            label = "Background Tint Color (A4 Page Paper)",
            hex = bgTintHex,
            swatches = DocumentThemeUtils.bgTintSwatches,
            onChange = { newBg -> onUpdateColors(primaryHex, secondaryHex, accentHex, newBg) },
        )
    }
}

@Composable
private fun ColorChannelEditor(
    label: String,
    hex: String,
    swatches: List<String>,
    onChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                swatches.forEach { swatchHex ->
                    val selected = hex.equals(swatchHex, ignoreCase = true)
                    val swatchColor = parseHexColorSafe(swatchHex)
                    val checkColor = DocumentThemeUtils.contrastComposeOn(
                        DocumentThemeUtils.parseColorInt(swatchHex, "#0F2942")
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else Color(0xFF94A3B8),
                                shape = CircleShape,
                            )
                            .clickable { onChange(swatchHex) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(Icons.Default.Check, contentDescription = "Selected $swatchHex", tint = checkColor, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
            OutlinedTextField(
                value = hex,
                onValueChange = onChange,
                singleLine = true,
                modifier = Modifier.width(116.dp),
            )
        }
    }
}

@Composable
fun QuickDocumentThemeBar(
    liveCompany: CompanySettings,
    savedCompany: CompanySettings,
    canSaveDefault: Boolean,
    onLiveUpdate: (CompanySettings) -> Unit,
    onSaveDefault: (CompanySettings) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val activeStyle = InvoiceLayoutStyle.fromId(liveCompany.invoiceLayoutStyle)
    val hasUnsavedChanges = liveCompany.invoiceLayoutStyle != savedCompany.invoiceLayoutStyle ||
        liveCompany.invoicePrimaryColorHex != savedCompany.invoicePrimaryColorHex ||
        liveCompany.invoiceSecondaryColorHex != savedCompany.invoiceSecondaryColorHex ||
        liveCompany.invoiceAccentColorHex != savedCompany.invoiceAccentColorHex ||
        liveCompany.invoiceBgTintHex != savedCompany.invoiceBgTintHex ||
        liveCompany.watermarkEnabled != savedCompany.watermarkEnabled

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .testTag("toggle_theme_customizer_btn"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("A4 Style & Colors", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${activeStyle.displayName} • Watermark ${if (liveCompany.watermarkEnabled) "ON (20% / 45°)" else "OFF"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Expand Style Controls",
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider()
                    InvoiceLayoutStylePicker(
                        selectedStyleId = liveCompany.invoiceLayoutStyle,
                        onSelect = { style ->
                            onLiveUpdate(liveCompany.copy(invoiceLayoutStyle = style.id))
                        },
                    )
                    DocumentColorSchemePicker(
                        primaryHex = liveCompany.invoicePrimaryColorHex,
                        secondaryHex = liveCompany.invoiceSecondaryColorHex,
                        accentHex = liveCompany.invoiceAccentColorHex,
                        bgTintHex = liveCompany.invoiceBgTintHex,
                        onUpdateColors = { p, s, a, bg ->
                            onLiveUpdate(
                                liveCompany.copy(
                                    invoicePrimaryColorHex = p,
                                    invoiceSecondaryColorHex = s,
                                    invoiceAccentColorHex = a,
                                    invoiceBgTintHex = bg,
                                )
                            )
                        },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Background Watermark Logo", style = MaterialTheme.typography.labelLarge)
                            Text("Centered behind content at 20% opacity & 45° angle", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = liveCompany.watermarkEnabled,
                            onCheckedChange = { enabled ->
                                onLiveUpdate(liveCompany.copy(watermarkEnabled = enabled))
                            },
                            modifier = Modifier.testTag("preview_watermark_switch"),
                        )
                    }
                    if (canSaveDefault && hasUnsavedChanges) {
                        Button(
                            onClick = { onSaveDefault(liveCompany) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_preview_theme_btn"),
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Layout & Colors as Company Default")
                        }
                    }
                }
            }
        }
    }
}
