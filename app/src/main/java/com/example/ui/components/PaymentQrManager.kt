package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PaymentQrEntry
import com.example.ui.theme.CrimsonUnpaid
import com.example.ui.theme.EmeraldPaid
import com.example.util.ImageEncodingUtils
import com.example.util.PaymentQrGenerator
import java.util.UUID

@Composable
fun PaymentQrManagerSection(
    paymentQrEnabled: Boolean,
    customQrCodes: List<PaymentQrEntry>,
    defaultQrId: String,
    canManageSettings: Boolean,
    onUpdateQrConfig: (updatedList: List<PaymentQrEntry>, updatedDefaultId: String) -> Unit,
) {
    var showAddEditDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<PaymentQrEntry?>(null) }
    var deletingEntry by remember { mutableStateOf<PaymentQrEntry?>(null) }
    val effectiveDefaultId = remember(customQrCodes, defaultQrId) {
        if (defaultQrId == PaymentQrGenerator.MEEZAN_BUILTIN_ID ||
            customQrCodes.any { it.id == defaultQrId && it.isActive && it.qrImageBase64.isNotBlank() }
        ) {
            defaultQrId
        } else {
            PaymentQrGenerator.MEEZAN_BUILTIN_ID
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Built-in Meezan Bank QR Card
        PaymentQrRowCard(
            title = "Meezan Bank QR (Built-in)",
            subtitle = "Account: ${PaymentQrGenerator.MEEZAN_ACCOUNT_LABEL}",
            isDefault = effectiveDefaultId == PaymentQrGenerator.MEEZAN_BUILTIN_ID,
            paymentQrEnabled = paymentQrEnabled,
            canManageSettings = canManageSettings,
            thumbnailContent = {
                Image(
                    painter = painterResource(R.drawable.meezan_bank_qr),
                    contentDescription = "Meezan Bank Scan to Pay QR Code",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .padding(4.dp)
                        .size(64.dp),
                )
            },
            onSetDefault = {
                onUpdateQrConfig(customQrCodes, PaymentQrGenerator.MEEZAN_BUILTIN_ID)
            },
            onEdit = null,
            onDelete = null,
            cardTag = "settings_meezan_qr_preview_card",
        )

        // User-added Custom QRs (Easypaisa, JazzCash, Additional Banks)
        customQrCodes.forEach { entry ->
            val previewBmp = remember(entry.qrImageBase64) {
                ImageEncodingUtils.decodeBase64ToBitmap(entry.qrImageBase64)
            }
            val subText = listOfNotNull(
                entry.accountTitle.takeIf { it.isNotBlank() },
                entry.accountNumber.takeIf { it.isNotBlank() },
            ).joinToString(" • ").ifBlank { "Custom uploaded QR code" }

            PaymentQrRowCard(
                title = entry.providerName.ifBlank { "Bank QR" },
                subtitle = subText,
                isDefault = effectiveDefaultId == entry.id,
                paymentQrEnabled = paymentQrEnabled,
                canManageSettings = canManageSettings,
                thumbnailContent = {
                    if (previewBmp != null) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = "${entry.providerName} QR Code",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(64.dp),
                        )
                    } else {
                        Icon(
                            Icons.Default.QrCode2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(14.dp)
                                .size(36.dp),
                        )
                    }
                },
                onSetDefault = {
                    onUpdateQrConfig(customQrCodes, entry.id)
                },
                onEdit = {
                    editingEntry = entry
                    showAddEditDialog = true
                },
                onDelete = {
                    deletingEntry = entry
                },
                cardTag = "settings_custom_qr_card_${entry.id}",
            )
        }

        val limitReached = customQrCodes.size >= PaymentQrGenerator.MAX_CUSTOM_QR_CODES
        OutlinedButton(
            onClick = {
                editingEntry = null
                showAddEditDialog = true
            },
            enabled = canManageSettings && !limitReached,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_custom_qr_btn"),
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                if (limitReached) {
                    "Maximum ${PaymentQrGenerator.MAX_CUSTOM_QR_CODES} Custom QRs Added"
                } else {
                    "Add QR Code (Easypaisa / JazzCash / Bank)"
                },
            )
        }
        Text(
            text = "Upload up to ${PaymentQrGenerator.MAX_CUSTOM_QR_CODES} custom QR codes. Tap 'Set Default' on any QR to show it on invoices & A4 PDFs, or switch between all saved QRs inside QR Pay.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (showAddEditDialog) {
        AddEditPaymentQrDialog(
            existing = editingEntry,
            initiallyDefault = editingEntry != null && effectiveDefaultId == editingEntry?.id,
            onSave = { savedEntry, makeDefault ->
                val updatedList = if (editingEntry == null) {
                    customQrCodes + savedEntry
                } else {
                    customQrCodes.map { if (it.id == savedEntry.id) savedEntry else it }
                }
                val updatedDefault = if (makeDefault) savedEntry.id else effectiveDefaultId
                showAddEditDialog = false
                editingEntry = null
                onUpdateQrConfig(updatedList, updatedDefault)
            },
            onDismiss = {
                showAddEditDialog = false
                editingEntry = null
            },
        )
    }

    deletingEntry?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingEntry = null },
            title = { Text("Delete ${target.providerName} QR?") },
            text = {
                Text(
                    if (effectiveDefaultId == target.id) {
                        "This QR code will be removed and invoices will switch back to the built-in Meezan Bank QR."
                    } else {
                        "This QR code will be removed from your saved payment QR options."
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updatedList = customQrCodes.filterNot { it.id == target.id }
                        val updatedDefault = if (effectiveDefaultId == target.id) {
                            PaymentQrGenerator.MEEZAN_BUILTIN_ID
                        } else {
                            effectiveDefaultId
                        }
                        deletingEntry = null
                        onUpdateQrConfig(updatedList, updatedDefault)
                    },
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingEntry = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun PaymentQrRowCard(
    title: String,
    subtitle: String,
    isDefault: Boolean,
    paymentQrEnabled: Boolean,
    canManageSettings: Boolean,
    thumbnailContent: @Composable () -> Unit,
    onSetDefault: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    cardTag: String,
) {
    Surface(
        color = if (isDefault) {
            EmeraldPaid.copy(alpha = 0.08f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        },
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (isDefault) 1.4.dp else 1.dp,
            color = if (isDefault) {
                EmeraldPaid.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTag),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                ) {
                    thumbnailContent()
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        color = when {
                            isDefault && paymentQrEnabled -> EmeraldPaid.copy(alpha = 0.16f)
                            isDefault -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.14f)
                            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                        },
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = when {
                                isDefault && paymentQrEnabled -> "Default on Invoices & PDFs"
                                isDefault -> "Default (Toggle Switch On)"
                                else -> "Available in QR Pay"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = when {
                                isDefault && paymentQrEnabled -> EmeraldPaid
                                isDefault -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            if (canManageSettings) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isDefault) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldPaid,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Selected Default",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = EmeraldPaid,
                            )
                        }
                    } else {
                        TextButton(onClick = onSetDefault) {
                            Text("Set Default")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onEdit != null) {
                            IconButton(onClick = onEdit) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Edit $title QR",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (onDelete != null) {
                            IconButton(onClick = onDelete) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Delete $title QR",
                                    tint = CrimsonUnpaid,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditPaymentQrDialog(
    existing: PaymentQrEntry?,
    initiallyDefault: Boolean,
    onSave: (entry: PaymentQrEntry, makeDefault: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var providerName by remember(existing) { mutableStateOf(existing?.providerName.orEmpty()) }
    var accountTitle by remember(existing) { mutableStateOf(existing?.accountTitle.orEmpty()) }
    var accountNumber by remember(existing) { mutableStateOf(existing?.accountNumber.orEmpty()) }
    var qrImageBase64 by remember(existing) { mutableStateOf(existing?.qrImageBase64.orEmpty()) }
    var makeDefault by remember(existing, initiallyDefault) { mutableStateOf(initiallyDefault) }
    var errorText by remember { mutableStateOf("") }

    val qrPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val encoded = ImageEncodingUtils.encodeQrImageToBase64(context, uri)
            if (encoded.isNullOrBlank()) {
                errorText = "Could not load selected image. Please try another QR screenshot."
            } else {
                qrImageBase64 = encoded
                errorText = ""
            }
        }
    }

    val previewBmp = remember(qrImageBase64) {
        ImageEncodingUtils.decodeBase64ToBitmap(qrImageBase64)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Payment QR Code" else "Edit ${existing.providerName} QR") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Quick Select Provider",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PaymentQrGenerator.QUICK_QR_PROVIDERS.forEach { preset ->
                        FilterChip(
                            selected = providerName.equals(preset, ignoreCase = true),
                            onClick = {
                                providerName = preset
                                errorText = ""
                            },
                            label = { Text(preset) },
                        )
                    }
                }
                OutlinedTextField(
                    value = providerName,
                    onValueChange = {
                        providerName = it
                        errorText = ""
                    },
                    label = { Text("Provider / Bank Name *") },
                    placeholder = { Text("e.g. Easypaisa, JazzCash, HBL") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_qr_provider_input"),
                )
                OutlinedTextField(
                    value = accountTitle,
                    onValueChange = { accountTitle = it },
                    label = { Text("Account Title (Optional)") },
                    placeholder = { Text("e.g. MAS Engineering") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_qr_title_input"),
                )
                OutlinedTextField(
                    value = accountNumber,
                    onValueChange = { accountNumber = it },
                    label = { Text("Mobile / Account / IBAN (Optional)") },
                    placeholder = { Text("e.g. 0300-1234567") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_qr_number_input"),
                )
                Spacer(Modifier.height(2.dp))
                OutlinedButton(
                    onClick = {
                        qrPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_qr_pick_image_btn"),
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (qrImageBase64.isBlank()) "Upload QR Image *" else "Change QR Image")
                }
                if (previewBmp != null) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = "Selected QR preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(144.dp),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Checkbox(
                        checked = makeDefault,
                        onCheckedChange = { makeDefault = it },
                    )
                    Text(
                        text = "Set as default QR on Invoices & PDFs",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (errorText.isNotBlank()) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = providerName.trim()
                    when {
                        cleanName.isBlank() -> {
                            errorText = "Please enter or select a provider name (e.g. Easypaisa, JazzCash)."
                        }
                        qrImageBase64.isBlank() -> {
                            errorText = "Please upload your QR code image first."
                        }
                        else -> {
                            val id = existing?.id?.takeIf { it.isNotBlank() }
                                ?: "qr_${UUID.randomUUID().toString().take(8)}"
                            onSave(
                                PaymentQrEntry(
                                    id = id,
                                    providerName = cleanName,
                                    accountTitle = accountTitle.trim(),
                                    accountNumber = accountNumber.trim(),
                                    qrImageBase64 = qrImageBase64,
                                    isActive = true,
                                ),
                                makeDefault,
                            )
                            Toast.makeText(context, "$cleanName QR saved", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                modifier = Modifier.testTag("custom_qr_save_btn"),
            ) {
                Text("Save QR")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
