package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.TableChart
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CloudBackupRecord
import com.example.data.model.CompanySettings
import com.example.data.model.TeamRole
import com.example.ui.components.CompanyTitleHeaderView
import com.example.ui.components.ConfirmationDialog
import com.example.ui.components.DocumentColorSchemePicker
import com.example.ui.components.DocumentLogoView
import com.example.ui.components.InvoiceLayoutStylePicker
import com.example.ui.components.PaymentQrManagerSection
import com.example.ui.components.StampCleanerDialog
import com.example.ui.components.StampImageView
import com.example.ui.components.SignatureImageView
import com.example.ui.components.StatusBadge
import com.example.ui.components.parseHexColorSafe
import com.example.ui.theme.CrimsonUnpaid
import com.example.ui.theme.EmeraldPaid
import com.example.ui.viewmodel.MasWorkspaceData
import com.example.util.AppStrings
import com.example.util.ImageEncodingUtils
import com.example.util.InvoiceLayoutStyle
import com.example.util.PakistanTime
import com.example.util.PdfGenerator

@Composable
fun CompanySettingsScreen(
    state: MasWorkspaceData,
    strings: AppStrings,
    onSaveSettings: (CompanySettings) -> Unit,
) {
    val context = LocalContext.current
    val initial = state.companySettings

    var companyName by remember(initial) { mutableStateOf(initial.companyName) }
    var address by remember(initial) { mutableStateOf(initial.officeAddress) }
    var email by remember(initial) { mutableStateOf(initial.email) }
    var phone by remember(initial) { mutableStateOf(initial.phone) }
    var ntn by remember(initial) { mutableStateOf(initial.ntn) }
    var bankName by remember(initial) { mutableStateOf(initial.bankName) }
    var branchName by remember(initial) { mutableStateOf(initial.branchName) }
    var accountTitle by remember(initial) { mutableStateOf(initial.accountTitle) }
    var accountNumber by remember(initial) { mutableStateOf(initial.accountNumber) }
    var iban by remember(initial) { mutableStateOf(initial.iban) }
    var upiId by remember(initial) { mutableStateOf(initial.upiId) }
    var paymentQrEnabled by remember(initial) { mutableStateOf(initial.paymentQrEnabled) }
    var customQrCodes by remember(initial) { mutableStateOf(initial.customQrCodes) }
    var defaultQrId by remember(initial) { mutableStateOf(initial.defaultQrId) }
    var instructions by remember(initial) { mutableStateOf(initial.paymentInstructions) }
    var authorizedPerson by remember(initial) { mutableStateOf(initial.authorizedPerson) }
    var terms by remember(initial) { mutableStateOf(initial.termsAndConditions) }
    var agreement by remember(initial) { mutableStateOf(initial.agreementStatement) }
    var logoBase64 by remember(initial) { mutableStateOf(initial.logoBase64) }
    var signatureBase64 by remember(initial) { mutableStateOf(initial.signatureBase64) }
    var stampBase64 by remember(initial) { mutableStateOf(initial.stampBase64) }
    var autoAttachStamp by remember(initial) { mutableStateOf(initial.autoAttachStamp) }
    var pendingRawStamp by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

    var titleFontFamily by remember(initial) { mutableStateOf(initial.titleFontFamily) }
    var titleFontSize by remember(initial) { mutableFloatStateOf(initial.titleFontSize.toFloat().coerceIn(14f, 40f)) }
    var titleFontWeight by remember(initial) { mutableStateOf(initial.titleFontWeight) }
    var titleColorHex by remember(initial) { mutableStateOf(initial.titleColorHex) }
    var titleBannerBase64 by remember(initial) { mutableStateOf(initial.titleBannerBase64) }

    var invoiceLayoutStyle by remember(initial) { mutableStateOf(initial.invoiceLayoutStyle) }
    var invoicePrimaryColorHex by remember(initial) { mutableStateOf(initial.invoicePrimaryColorHex) }
    var invoiceSecondaryColorHex by remember(initial) { mutableStateOf(initial.invoiceSecondaryColorHex) }
    var invoiceAccentColorHex by remember(initial) { mutableStateOf(initial.invoiceAccentColorHex) }
    var invoiceBgTintHex by remember(initial) { mutableStateOf(initial.invoiceBgTintHex) }
    var watermarkEnabled by remember(initial) { mutableStateOf(initial.watermarkEnabled) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            ImageEncodingUtils.encodeUriToBase64(context, uri, 512)?.let { logoBase64 = it }
        }
    }
    val signaturePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            ImageEncodingUtils.encodeUriToBase64(context, uri, 420)?.let { signatureBase64 = it }
        }
    }
    val stampPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            ImageEncodingUtils.decodeScaledBitmapFromUri(context, uri, 380)?.let { pendingRawStamp = it }
        }
    }
    val titleBannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            ImageEncodingUtils.encodeUriToBase64(context, uri, 720)?.let { titleBannerBase64 = it }
        }
    }

    val previewSettings = remember(
        initial,
        companyName,
        titleFontFamily,
        titleFontSize,
        titleFontWeight,
        titleColorHex,
        titleBannerBase64,
        invoiceLayoutStyle,
        invoicePrimaryColorHex,
        invoiceSecondaryColorHex,
        invoiceAccentColorHex,
        invoiceBgTintHex,
        watermarkEnabled,
    ) {
        initial.copy(
            companyName = companyName,
            titleFontFamily = titleFontFamily,
            titleFontSize = titleFontSize.toDouble(),
            titleFontWeight = titleFontWeight,
            titleColorHex = titleColorHex,
            titleBannerBase64 = titleBannerBase64,
            invoiceLayoutStyle = invoiceLayoutStyle,
            invoicePrimaryColorHex = invoicePrimaryColorHex,
            invoiceSecondaryColorHex = invoiceSecondaryColorHex,
            invoiceAccentColorHex = invoiceAccentColorHex,
            invoiceBgTintHex = invoiceBgTintHex,
            watermarkEnabled = watermarkEnabled,
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text(strings.companySettings, style = MaterialTheme.typography.titleLarge) }

        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Company Title & Header Styling", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Customize the main header title text, font family, size, weight, and color—or upload a custom styled title banner image.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFDCE1EA)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "HEADER PREVIEW",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF64748B),
                            )
                            CompanyTitleHeaderView(company = previewSettings)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = {
                                titleBannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.testTag("upload_title_banner_btn"),
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (titleBannerBase64.isBlank()) "Upload Title Banner" else "Change Title Banner")
                        }
                        if (titleBannerBase64.isNotBlank()) {
                            TextButton(onClick = { titleBannerBase64 = "" }) {
                                Text("Use Text Title")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = companyName,
                        onValueChange = { companyName = it },
                        label = { Text("Header Company Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_company_name_input"),
                    )

                    Text(
                        text = "Font Style / Family",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("SansSerif", "Serif", "Monospace", "PlusJakarta", "Inter").forEach { family ->
                            FilterChip(
                                selected = titleFontFamily == family,
                                onClick = { titleFontFamily = family },
                                label = { Text(family) },
                            )
                        }
                    }

                    Text(
                        text = "Font Weight",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("Normal", "Medium", "Bold", "ExtraBold").forEach { weight ->
                            FilterChip(
                                selected = titleFontWeight == weight,
                                onClick = { titleFontWeight = weight },
                                label = { Text(weight) },
                            )
                        }
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Title Font Size", style = MaterialTheme.typography.labelLarge)
                            Text("${titleFontSize.toInt()} sp", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = titleFontSize,
                            onValueChange = { titleFontSize = it },
                            valueRange = 14f..40f,
                            steps = 25,
                        )
                    }

                    Text("Title Color", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf("#0F2942", "#0F172A", "#1D4ED8", "#047857", "#B91C1C", "#7C2D12", "#111827").forEach { hex ->
                            val selected = titleColorHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColorSafe(hex))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color(0xFFCBD5E1),
                                        shape = CircleShape,
                                    )
                                    .clickable { titleColorHex = hex },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(Icons.Default.Check, contentDescription = "Selected $hex", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = titleColorHex,
                        onValueChange = { titleColorHex = it },
                        label = { Text("Custom Hex Color (e.g. #0F2942)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("A4 Invoice Design, Color Theme & Watermark", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Choose from 8 distinct A4 layouts, customize Primary/Secondary/Accent/Background colors, and configure the 20% opacity / 45° background logo watermark.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    InvoiceLayoutStylePicker(
                        selectedStyleId = invoiceLayoutStyle,
                        onSelect = { style -> invoiceLayoutStyle = style.id },
                    )
                    HorizontalDivider()
                    DocumentColorSchemePicker(
                        primaryHex = invoicePrimaryColorHex,
                        secondaryHex = invoiceSecondaryColorHex,
                        accentHex = invoiceAccentColorHex,
                        bgTintHex = invoiceBgTintHex,
                        onUpdateColors = { p, s, a, bg ->
                            invoicePrimaryColorHex = p
                            invoiceSecondaryColorHex = s
                            invoiceAccentColorHex = a
                            invoiceBgTintHex = bg
                        },
                    )
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Company Logo Watermark (20% opacity, 45°)", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "Automatically renders the company logo centered behind invoice & quotation content without blocking touches.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = watermarkEnabled,
                            onCheckedChange = { watermarkEnabled = it },
                            modifier = Modifier.testTag("settings_watermark_switch"),
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Original Logo & Digital Signature", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Upload the original MAS Engineering logo and authorized signature image so they appear on every Invoice, Quotation, and PDF.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DocumentLogoView(logoBase64, companyName, size = 58.dp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Upload Logo")
                            }
                            if (logoBase64.isNotBlank()) {
                                TextButton(onClick = { logoBase64 = "" }) { Text("Reset") }
                            }
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Digital Signature", style = MaterialTheme.typography.labelLarge)
                            if (signatureBase64.isNotBlank()) {
                                SignatureImageView(signatureBase64)
                            } else {
                                Text("No signature uploaded", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    signaturePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Upload Signature")
                            }
                            if (signatureBase64.isNotBlank()) {
                                TextButton(onClick = { signatureBase64 = "" }) { Text("Clear") }
                            }
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Official Company Stamp", style = MaterialTheme.typography.labelLarge)
                            if (stampBase64.isNotBlank()) {
                                StampImageView(stampBase64, size = 62.dp)
                            } else {
                                Text("Scan & auto-clean white background", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    stampPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.testTag("settings_upload_stamp_btn"),
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (stampBase64.isNotBlank()) "Change Stamp" else "Scan Stamp")
                            }
                            if (stampBase64.isNotBlank()) {
                                TextButton(onClick = { stampBase64 = "" }) { Text("Clear") }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Auto-attach stamp beside signature",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = autoAttachStamp,
                            onCheckedChange = { autoAttachStamp = it },
                            modifier = Modifier.testTag("settings_auto_attach_stamp_switch"),
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Company Details", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Office Address") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = ntn, onValueChange = { ntn = it }, label = { Text("NTN") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = authorizedPerson, onValueChange = { authorizedPerson = it }, label = { Text("Authorized Person") }, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bank Details & Terms", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = branchName, onValueChange = { branchName = it }, label = { Text("Branch Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = accountTitle, onValueChange = { accountTitle = it }, label = { Text("Account Title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = accountNumber, onValueChange = { accountNumber = it }, label = { Text("Account Number") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = iban, onValueChange = { iban = it }, label = { Text("IBAN") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = { upiId = it },
                        label = { Text("UPI ID / Raast Pay Handle (Optional)") },
                        placeholder = { Text("masengineering@okaxis") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_upi_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Scan-to-Pay QR on Invoices & PDFs", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "Show Meezan Bank, Easypaisa, JazzCash, or any custom bank QR on unpaid & partial invoices and PDFs.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = paymentQrEnabled,
                            onCheckedChange = { paymentQrEnabled = it },
                            modifier = Modifier.testTag("settings_payment_qr_switch"),
                        )
                    }
                    PaymentQrManagerSection(
                        paymentQrEnabled = paymentQrEnabled,
                        customQrCodes = customQrCodes,
                        defaultQrId = defaultQrId,
                        canManageSettings = state.activeRole.canManageSettings,
                        onUpdateQrConfig = { updatedList, updatedDefaultId ->
                            customQrCodes = updatedList
                            defaultQrId = updatedDefaultId
                            onSaveSettings(
                                initial.copy(
                                    companyName = companyName,
                                    officeAddress = address,
                                    email = email,
                                    phone = phone,
                                    ntn = ntn,
                                    bankName = bankName,
                                    branchName = branchName,
                                    accountTitle = accountTitle,
                                    accountNumber = accountNumber,
                                    iban = iban,
                                    upiId = upiId.trim(),
                                    paymentQrEnabled = paymentQrEnabled,
                                    customQrCodes = updatedList,
                                    defaultQrId = updatedDefaultId,
                                    paymentInstructions = instructions,
                                    authorizedPerson = authorizedPerson,
                                    termsAndConditions = terms,
                                    agreementStatement = agreement,
                                    logoBase64 = logoBase64,
                                    signatureBase64 = signatureBase64,
                                    stampBase64 = stampBase64,
                                    autoAttachStamp = autoAttachStamp,
                                    titleFontFamily = titleFontFamily,
                                    titleFontSize = titleFontSize.toDouble(),
                                    titleFontWeight = titleFontWeight,
                                    titleColorHex = titleColorHex.trim().ifBlank { "#0F2942" },
                                    titleBannerBase64 = titleBannerBase64,
                                    invoiceLayoutStyle = InvoiceLayoutStyle.fromId(invoiceLayoutStyle).id,
                                    invoicePrimaryColorHex = invoicePrimaryColorHex.trim().ifBlank { "#0F2942" },
                                    invoiceSecondaryColorHex = invoiceSecondaryColorHex.trim().ifBlank { "#334155" },
                                    invoiceAccentColorHex = invoiceAccentColorHex.trim().ifBlank { "#0284C7" },
                                    invoiceBgTintHex = invoiceBgTintHex.trim().ifBlank { "#FFFFFF" },
                                    watermarkEnabled = watermarkEnabled,
                                )
                            )
                        },
                    )
                    OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("Payment Instructions") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = terms, onValueChange = { terms = it }, label = { Text("Terms & Conditions") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = agreement, onValueChange = { agreement = it }, label = { Text("Customer Agreement Statement") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        item {
            Button(
                onClick = {
                    onSaveSettings(
                        initial.copy(
                            companyName = companyName,
                            officeAddress = address,
                            email = email,
                            phone = phone,
                            ntn = ntn,
                            bankName = bankName,
                            branchName = branchName,
                            accountTitle = accountTitle,
                            accountNumber = accountNumber,
                            iban = iban,
                            upiId = upiId.trim(),
                            paymentQrEnabled = paymentQrEnabled,
                            customQrCodes = customQrCodes,
                            defaultQrId = defaultQrId,
                            paymentInstructions = instructions,
                            authorizedPerson = authorizedPerson,
                            termsAndConditions = terms,
                            agreementStatement = agreement,
                            logoBase64 = logoBase64,
                            signatureBase64 = signatureBase64,
                            stampBase64 = stampBase64,
                            autoAttachStamp = autoAttachStamp,
                            titleFontFamily = titleFontFamily,
                            titleFontSize = titleFontSize.toDouble(),
                            titleFontWeight = titleFontWeight,
                            titleColorHex = titleColorHex.trim().ifBlank { "#0F2942" },
                            titleBannerBase64 = titleBannerBase64,
                            invoiceLayoutStyle = InvoiceLayoutStyle.fromId(invoiceLayoutStyle).id,
                            invoicePrimaryColorHex = invoicePrimaryColorHex.trim().ifBlank { "#0F2942" },
                            invoiceSecondaryColorHex = invoiceSecondaryColorHex.trim().ifBlank { "#334155" },
                            invoiceAccentColorHex = invoiceAccentColorHex.trim().ifBlank { "#0284C7" },
                            invoiceBgTintHex = invoiceBgTintHex.trim().ifBlank { "#FFFFFF" },
                            watermarkEnabled = watermarkEnabled,
                        )
                    )
                },
                enabled = state.activeRole.canManageSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_company_settings_btn"),
            ) { Text("Save Company Settings") }
            Spacer(Modifier.height(24.dp))
        }
    }

    pendingRawStamp?.let { raw ->
        StampCleanerDialog(
            sourceBitmap = raw,
            showSaveAsDefault = false,
            onSave = { cleanedB64, _ ->
                stampBase64 = cleanedB64
                pendingRawStamp = null
            },
            onDismiss = { pendingRawStamp = null },
        )
    }
}

@Composable
fun UserManagementScreen(
    state: MasWorkspaceData,
    strings: AppStrings,
    onSwitchRolePreview: (String) -> Unit,
    onSaveRole: (TeamRole) -> Unit,
    onDeleteRole: (TeamRole) -> Unit,
) {
    var showRoleDialog by remember { mutableStateOf(false) }
    var editingRole by remember { mutableStateOf<TeamRole?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(strings.userManagement, style = MaterialTheme.typography.titleLarge)
                if (state.activeRole.canManageSettings) {
                    Button(onClick = { editingRole = null; showRoleDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Role")
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Active Session & Role Profile", style = MaterialTheme.typography.titleMedium)
                    Text("Signed in: ${state.userProfile?.email ?: "-"}", style = MaterialTheme.typography.bodyMedium)
                    Text("Current Role View: ${state.activeRole.roleName} (${state.activeRole.memberName})", style = MaterialTheme.typography.labelLarge)
                    Text("Tap any role card below to preview or switch permissions.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        items(state.roles, key = { it.id }) { role ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (role.id == state.activeRole.id) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSwitchRolePreview(role.id) },
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(role.memberName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${role.email} ${if (role.mobileNumber.isNotBlank()) "• ${role.mobileNumber}" else ""}", style = MaterialTheme.typography.bodyMedium)
                        }
                        StatusBadge(role.roleName)
                    }
                    Text(
                        "Inv:${role.canManageInvoices} | Quo:${role.canManageQuotations} | Pay:${role.canManagePayments} | Rep:${role.canViewReports} | Set:${role.canManageSettings}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.activeRole.canManageSettings && role.id != "owner_default") {
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { editingRole = role; showRoleDialog = true }) { Text("Configure") }
                            IconButton(onClick = { onDeleteRole(role) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete role", tint = CrimsonUnpaid)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Activity Audit Logs (${state.activityLogs.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(state.activityLogs.take(25), key = { it.id }) { log ->
            Card(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${log.action} (${log.actorRole})", style = MaterialTheme.typography.labelLarge)
                        Text(log.timestampStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showRoleDialog) {
        TeamRoleDialog(
            initial = editingRole,
            onSave = {
                onSaveRole(it)
                showRoleDialog = false
            },
            onDismiss = { showRoleDialog = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TeamRoleDialog(
    initial: TeamRole?,
    onSave: (TeamRole) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.memberName ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var mobile by remember { mutableStateOf(initial?.mobileNumber ?: "") }
    var roleName by remember { mutableStateOf(initial?.roleName ?: "Staff") }
    var roleExpanded by remember { mutableStateOf(false) }

    var canInv by remember { mutableStateOf(initial?.canManageInvoices ?: true) }
    var canQuo by remember { mutableStateOf(initial?.canManageQuotations ?: true) }
    var canPay by remember { mutableStateOf(initial?.canManagePayments ?: false) }
    var canCust by remember { mutableStateOf(initial?.canManageCustomers ?: true) }
    var canItems by remember { mutableStateOf(initial?.canManageItems ?: true) }
    var canRep by remember { mutableStateOf(initial?.canViewReports ?: false) }
    var canSet by remember { mutableStateOf(initial?.canManageSettings ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Team Member Role" else "Configure Role") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile Number") }, singleLine = true)
                ExposedDropdownMenuBox(expanded = roleExpanded, onExpandedChange = { roleExpanded = !roleExpanded }) {
                    OutlinedTextField(
                        value = roleName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Role") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(expanded = roleExpanded, onDismissRequest = { roleExpanded = false }) {
                        listOf("Owner", "Accountant", "Manager", "Staff").forEach { r ->
                            DropdownMenuItem(
                                text = { Text(r) },
                                onClick = {
                                    roleName = r
                                    when (r) {
                                        "Owner" -> { canInv = true; canQuo = true; canPay = true; canCust = true; canItems = true; canRep = true; canSet = true }
                                        "Accountant" -> { canInv = true; canQuo = true; canPay = true; canCust = true; canItems = false; canRep = true; canSet = false }
                                        "Manager" -> { canInv = true; canQuo = true; canPay = false; canCust = true; canItems = true; canRep = true; canSet = false }
                                        "Staff" -> { canInv = true; canQuo = true; canPay = false; canCust = true; canItems = true; canRep = false; canSet = false }
                                    }
                                    roleExpanded = false
                                },
                            )
                        }
                    }
                }
                PermissionSwitchRow("Manage Invoices", canInv) { canInv = it }
                PermissionSwitchRow("Manage Quotations", canQuo) { canQuo = it }
                PermissionSwitchRow("Manage Payments", canPay) { canPay = it }
                PermissionSwitchRow("Manage Customers", canCust) { canCust = it }
                PermissionSwitchRow("Manage Items", canItems) { canItems = it }
                PermissionSwitchRow("View Reports", canRep) { canRep = it }
                PermissionSwitchRow("Company Settings & Backup", canSet) { canSet = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            (initial ?: TeamRole()).copy(
                                memberName = name.trim(),
                                email = email.trim(),
                                mobileNumber = mobile.trim(),
                                roleName = roleName,
                                canManageInvoices = canInv,
                                canManageQuotations = canQuo,
                                canManagePayments = canPay,
                                canManageCustomers = canCust,
                                canManageItems = canItems,
                                canViewReports = canRep,
                                canManageSettings = canSet,
                                isActive = true,
                            )
                        )
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PermissionSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun BackupRestoreScreen(
    state: MasWorkspaceData,
    strings: AppStrings,
    onSaveCloudBackupConfig: (autoDailyEnabled: Boolean, frequency: String, retentionDays: Long) -> Unit,
    onTriggerCloudBackup: () -> Unit,
    onRestoreCloudBackup: (CloudBackupRecord) -> Unit,
    onDeleteCloudBackup: (CloudBackupRecord) -> Unit,
    onExportBackup: ((String) -> Unit) -> Unit,
    onRestoreBackup: (String) -> Unit,
) {
    val context = LocalContext.current
    var pendingJsonToSave by remember { mutableStateOf<String?>(null) }

    val settings = state.companySettings
    var autoDailyEnabled by remember(settings) { mutableStateOf(settings.autoDailyBackupEnabled) }
    var backupFrequency by remember(settings) { mutableStateOf(settings.backupFrequency.ifBlank { "Daily (Auto Sync)" }) }
    var retentionDays by remember(settings) { mutableLongStateOf(settings.backupRetentionDays) }

    var confirmRestoreCloud by remember { mutableStateOf<CloudBackupRecord?>(null) }
    var confirmDeleteCloud by remember { mutableStateOf<CloudBackupRecord?>(null) }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingJsonToSave
        if (uri != null && json != null) {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            }
            pendingJsonToSave = null
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!text.isNullOrBlank()) {
                onRestoreBackup(text)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Cloud Backup Configuration & Restore", style = MaterialTheme.typography.titleLarge) }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                color = if (autoDailyEnabled) EmeraldPaid.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = null,
                                        tint = if (autoDailyEnabled) EmeraldPaid else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Column {
                                Text("Automatic Daily Cloud Backups", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Automatically creates a daily recovery snapshot of invoices, quotations, customers & settings in Firestore.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = autoDailyEnabled,
                            onCheckedChange = { enabled ->
                                autoDailyEnabled = enabled
                                onSaveCloudBackupConfig(enabled, backupFrequency, retentionDays)
                            },
                            modifier = Modifier.testTag("auto_daily_backup_switch"),
                        )
                    }

                    HorizontalDivider()

                    Text("Sync Schedule Frequency", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("Daily (Auto Sync)", "Every Login", "Manual Only").forEach { freq ->
                            FilterChip(
                                selected = backupFrequency == freq,
                                onClick = { backupFrequency = freq },
                                label = { Text(freq) },
                            )
                        }
                    }

                    Text("Cloud Snapshot Retention", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(7L to "7 Days", 30L to "30 Days", 90L to "90 Days", 0L to "Unlimited").forEach { (days, label) ->
                            FilterChip(
                                selected = retentionDays == days,
                                onClick = { retentionDays = days },
                                label = { Text(label) },
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Last Auto Daily Backup: ${settings.lastAutoBackupDate.ifBlank { "Scheduled on next active sync" }}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text(
                                "Last Backup Timestamp: ${settings.lastBackupAt.ifBlank { "Not yet backed up" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onSaveCloudBackupConfig(autoDailyEnabled, backupFrequency, retentionDays) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_cloud_backup_config_btn"),
                        ) {
                            Text("Save Schedule")
                        }
                        Button(
                            onClick = onTriggerCloudBackup,
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("trigger_cloud_backup_btn"),
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Backup Now to Cloud")
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Cloud Backup Snapshots (${state.cloudBackups.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }

        if (state.cloudBackups.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = "No cloud snapshots stored yet. Tap 'Backup Now to Cloud' or keep Automatic Daily Backups turned on.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(state.cloudBackups, key = { it.id }) { snapshot ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("cloud_backup_card_${snapshot.id}"),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (snapshot.backupType == "auto_daily") "Auto Daily Backup" else "Manual Cloud Snapshot",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${snapshot.backupDate} • ${snapshot.backupTimeLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusBadge(if (snapshot.backupType == "auto_daily") "paid" else "partial")
                        }
                        Text(
                            text = "${snapshot.recordCount} total records • ${snapshot.invoiceCount} invoices • ${snapshot.quotationCount} quotations • ${snapshot.customerCount} customers",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(onClick = { confirmRestoreCloud = snapshot }) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Restore")
                            }
                            Spacer(Modifier.width(6.dp))
                            IconButton(onClick = { confirmDeleteCloud = snapshot }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete backup", tint = CrimsonUnpaid)
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Local JSON File Backup & Restore", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Export a portable JSON archive of your workspace to device storage or restore from an exported file.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                onExportBackup { json ->
                                    pendingJsonToSave = json
                                    saveBackupLauncher.launch("MAS_Backup_${PakistanTime.todayIso()}.json")
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export JSON")
                        }
                        OutlinedButton(
                            onClick = { openBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import JSON")
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Export Records (CSV / Excel & PDF)", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = {
                            val sb = StringBuilder("CustomerCode,CustomerName,Company,Mobile,Email,Address,NTN,TotalInvoices,TotalPayments,Balance\n")
                            state.customers.forEach { c ->
                                sb.append("\"${c.customerCode}\",\"${c.customerName}\",\"${c.companyName}\",\"${c.mobileNumber}\",\"${c.email}\",\"${c.address}\",\"${c.ntn}\",${c.totalInvoices},${c.totalPayments},${c.previousBalance}\n")
                            }
                            PdfGenerator.writeCsvAndShare(context, "MAS_Customers_${PakistanTime.todayIso()}.csv", sb.toString(), "Export Customers CSV")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Customer Records (CSV)")
                    }
                    OutlinedButton(
                        onClick = {
                            val sb = StringBuilder("InvoiceNumber,CustomerName,IssueDate,DueDate,Subtotal,Discount,Tax,NetAmount,Paid,RemainingDue,Status\n")
                            state.invoices.forEach { inv ->
                                sb.append("\"${inv.invoiceNumber}\",\"${inv.customerName}\",\"${inv.issueDate}\",\"${inv.dueDate}\",${inv.subtotal},${inv.discount},${inv.taxAmount},${inv.netAmount},${inv.amountPaid},${inv.remainingDue},\"${inv.paymentStatus}\"\n")
                            }
                            PdfGenerator.writeCsvAndShare(context, "MAS_Invoices_${PakistanTime.todayIso()}.csv", sb.toString(), "Export Invoices CSV")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Invoice Records (CSV)")
                    }
                    Button(
                        onClick = {
                            val file = PdfGenerator.generateReportPdf(context, state.companySettings, state.stats, state.invoices)
                            PdfGenerator.openOrSharePdf(context, file, "Export Financial Report PDF")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Financial Report (PDF)")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    confirmRestoreCloud?.let { snap ->
        ConfirmationDialog(
            title = "Restore Cloud Backup?",
            message = "Restore ${snap.recordCount} records from backup dated ${snap.backupDate} (${snap.backupTimeLabel})?",
            onConfirm = {
                onRestoreCloudBackup(snap)
                confirmRestoreCloud = null
            },
            onDismiss = { confirmRestoreCloud = null },
        )
    }

    confirmDeleteCloud?.let { snap ->
        ConfirmationDialog(
            title = "Delete Cloud Snapshot?",
            message = "Delete snapshot dated ${snap.backupDate} (${snap.backupTimeLabel}) from Cloud Firestore?",
            onConfirm = {
                onDeleteCloudBackup(snap)
                confirmDeleteCloud = null
            },
            onDismiss = { confirmDeleteCloud = null },
        )
    }
}
