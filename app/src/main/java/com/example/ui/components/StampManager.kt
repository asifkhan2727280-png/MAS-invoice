package com.example.ui.components

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EmeraldPaid
import com.example.util.ImageEncodingUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvoiceStampCard(
    stampBase64: String,
    savedCompanyStamp: String,
    onStampChanged: (base64: String) -> Unit,
    onSaveAsDefault: ((base64: String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var pendingRawBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val previewBitmap = remember(stampBase64) {
        ImageEncodingUtils.decodeBase64ToImageBitmap(stampBase64)
    }

    val stampPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val loaded = ImageEncodingUtils.decodeScaledBitmapFromUri(context, uri, maxDim = 380)
            if (loaded != null) {
                pendingRawBitmap = loaded
            } else {
                Toast.makeText(context, "Could not load selected stamp image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (previewBitmap != null) EmeraldPaid.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (previewBitmap != null) Icons.Default.Verified else Icons.Default.AutoFixHigh,
                    contentDescription = null,
                    tint = if (previewBitmap != null) EmeraldPaid else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Official Company Stamp", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (previewBitmap != null) {
                            "Stamp attached • Printed beside the authorized signature"
                        } else {
                            "Scan or pick your stamp photo — background auto-cleaned"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (previewBitmap != null) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                    modifier = Modifier
                        .size(104.dp)
                        .testTag("invoice_stamp_preview"),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Official company stamp preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        stampPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("upload_invoice_stamp_btn"),
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (previewBitmap != null) "Change / Clean Stamp" else "Scan / Upload Stamp")
                }

                if (savedCompanyStamp.isNotBlank() && stampBase64 != savedCompanyStamp) {
                    OutlinedButton(
                        onClick = { onStampChanged(savedCompanyStamp) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("use_company_stamp_btn"),
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Use Saved Stamp")
                    }
                }

                if (previewBitmap != null) {
                    TextButton(
                        onClick = { onStampChanged("") },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("clear_invoice_stamp_btn"),
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }
        }
    }

    pendingRawBitmap?.let { raw ->
        StampCleanerDialog(
            sourceBitmap = raw,
            showSaveAsDefault = onSaveAsDefault != null,
            onSave = { cleanedBase64, makeDefault ->
                pendingRawBitmap = null
                onStampChanged(cleanedBase64)
                if (makeDefault && onSaveAsDefault != null) {
                    onSaveAsDefault(cleanedBase64)
                }
            },
            onDismiss = { pendingRawBitmap = null },
        )
    }
}

@Composable
fun StampCleanerDialog(
    sourceBitmap: Bitmap,
    showSaveAsDefault: Boolean = false,
    onSave: (cleanedBase64: String, makeDefault: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var removeBg by remember(sourceBitmap) { mutableStateOf(true) }
    var enhanceInk by remember(sourceBitmap) { mutableStateOf(true) }
    var trimMargins by remember(sourceBitmap) { mutableStateOf(true) }
    var threshold by remember(sourceBitmap) { mutableFloatStateOf(208f) }
    var saveAsDefault by remember(sourceBitmap) { mutableStateOf(showSaveAsDefault) }

    val cleanedBitmap = remember(sourceBitmap, removeBg, enhanceInk, trimMargins, threshold.toInt()) {
        ImageEncodingUtils.cleanStampBitmap(
            source = sourceBitmap,
            removeBackground = removeBg,
            threshold = threshold.toInt(),
            enhanceInk = enhanceInk,
            trimMargins = trimMargins,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Clean & Save Stamp")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Adjust the cleaner until the paper background disappears and the stamp ink looks crisp.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(165.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFFAFBFD))
                            .padding(10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            bitmap = cleanedBitmap.asImageBitmap(),
                            contentDescription = "Cleaned company stamp preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("stamp_cleaner_preview"),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Remove White Background", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = removeBg,
                        onCheckedChange = { removeBg = it },
                        modifier = Modifier.testTag("stamp_remove_bg_switch"),
                    )
                }

                if (removeBg) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Clean Strength", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text("${threshold.toInt()}", style = MaterialTheme.typography.labelMedium)
                        }
                        Slider(
                            value = threshold,
                            onValueChange = { threshold = it },
                            valueRange = 135f..245f,
                            modifier = Modifier.testTag("stamp_threshold_slider"),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Enhance Ink Contrast", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = enhanceInk,
                        onCheckedChange = { enhanceInk = it },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Auto-Crop Empty Margins", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = trimMargins,
                        onCheckedChange = { trimMargins = it },
                    )
                }

                if (showSaveAsDefault) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = saveAsDefault,
                            onCheckedChange = { saveAsDefault = it },
                            modifier = Modifier.testTag("stamp_save_default_checkbox"),
                        )
                        Text(
                            text = "Save as default & auto-attach to invoices",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val encoded = ImageEncodingUtils.encodeBitmapToPngBase64(cleanedBitmap)
                    onSave(encoded, saveAsDefault)
                },
                modifier = Modifier.testTag("save_cleaned_stamp_btn"),
            ) {
                Text("Save Stamp")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
