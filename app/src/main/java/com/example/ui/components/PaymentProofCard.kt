package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.EmeraldPaidBg
import com.example.ui.theme.MonoFontFamily
import com.example.util.ImageEncodingUtils

val PAYMENT_PROOF_PROVIDERS = listOf(
    "Easypaisa",
    "JazzCash",
    "Bank Transfer",
    "RAAST",
    "Online Payment",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaymentProofCard(
    proofBase64: String,
    transactionId: String,
    provider: String,
    onProofChanged: (base64: String, tid: String, provider: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showZoom by remember { mutableStateOf(false) }

    val selectedProvider = provider.ifBlank { "Easypaisa" }
    val previewBitmap = remember(proofBase64) {
        ImageEncodingUtils.decodeBase64ToImageBitmap(proofBase64)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val encoded = ImageEncodingUtils.encodeScreenshotToBase64(context, uri)
            if (encoded != null) {
                onProofChanged(encoded, transactionId, selectedProvider)
                Toast.makeText(context, "Payment screenshot attached", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Could not load selected image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val hasProof = previewBitmap != null || transactionId.isNotBlank()

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (hasProof) EmeraldPaid.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (previewBitmap != null) Icons.Default.Verified else Icons.Default.ReceiptLong,
                    contentDescription = null,
                    tint = if (previewBitmap != null) EmeraldPaid else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Online Payment Proof / TID",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = if (previewBitmap != null) {
                            "Screenshot attached • Included in invoice record & PDF"
                        } else {
                            "Attach Easypaisa, JazzCash, or Bank Transfer screenshot & TID"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Provider selection chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PAYMENT_PROOF_PROVIDERS.forEach { item ->
                    FilterChip(
                        selected = selectedProvider.equals(item, ignoreCase = true),
                        onClick = { onProofChanged(proofBase64, transactionId, item) },
                        label = { Text(item) },
                        modifier = Modifier.testTag("proof_provider_${item.lowercase().replace(" ", "_")}"),
                    )
                }
            }

            // Transaction ID (TID) input
            OutlinedTextField(
                value = transactionId,
                onValueChange = { onProofChanged(proofBase64, it.take(80), selectedProvider) },
                label = { Text("Transaction ID (TID)") },
                placeholder = { Text("e.g. 123456789012 or EP-839201") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invoice_tid_input"),
            )

            // Screenshot preview (clickable for full-screen zoom)
            if (previewBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, EmeraldPaid.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 210.dp)
                        .clickable { showZoom = true }
                        .testTag("payment_proof_preview"),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Uploaded payment screenshot",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 210.dp)
                                .padding(6.dp),
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.62f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.ZoomIn, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Text("Tap to Zoom", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("upload_payment_proof_btn"),
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (previewBitmap != null) "Change Screenshot" else "Upload Screenshot")
                }

                if (previewBitmap != null) {
                    OutlinedButton(
                        onClick = { onProofChanged("", transactionId, selectedProvider) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("remove_payment_proof_btn"),
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Remove")
                    }
                }
            }
        }
    }

    if (showZoom && previewBitmap != null) {
        PaymentProofZoomDialog(
            proofBase64 = proofBase64,
            provider = selectedProvider,
            transactionId = transactionId,
            onDismiss = { showZoom = false },
        )
    }
}

@Composable
fun PaymentProofDialog(
    initialProofBase64: String,
    initialTransactionId: String,
    initialProvider: String,
    onSave: (base64: String, tid: String, provider: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var proofBase64 by remember { mutableStateOf(initialProofBase64) }
    var tid by remember { mutableStateOf(initialTransactionId) }
    var provider by remember { mutableStateOf(initialProvider.ifBlank { "Easypaisa" }) }

    val previewBitmap = remember(proofBase64) {
        ImageEncodingUtils.decodeBase64ToImageBitmap(proofBase64)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val encoded = ImageEncodingUtils.encodeScreenshotToBase64(context, uri)
            if (encoded != null) {
                proofBase64 = encoded
            } else {
                Toast.makeText(context, "Could not load selected image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Payment Screenshot / TID")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PAYMENT_PROOF_PROVIDERS.forEach { item ->
                        FilterChip(
                            selected = provider.equals(item, ignoreCase = true),
                            onClick = { provider = item },
                            label = { Text(item) },
                        )
                    }
                }

                OutlinedTextField(
                    value = tid,
                    onValueChange = { tid = it.take(80) },
                    label = { Text("Transaction ID (TID)") },
                    placeholder = { Text("e.g. 123456789012") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_tid_input"),
                )

                if (previewBitmap != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, EmeraldPaid.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp),
                    ) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Payment screenshot preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp),
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("dialog_upload_proof_btn"),
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (previewBitmap != null) "Replace" else "Pick Image")
                    }
                    if (previewBitmap != null) {
                        TextButton(
                            onClick = { proofBase64 = "" },
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Remove")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(proofBase64, tid.trim(), provider.trim()) },
                modifier = Modifier.testTag("dialog_save_proof_btn"),
            ) {
                Text("Save Proof")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun PaymentProofZoomDialog(
    proofBase64: String,
    provider: String,
    transactionId: String,
    onDismiss: () -> Unit,
) {
    val bmp = remember(proofBase64) { ImageEncodingUtils.decodeBase64ToImageBitmap(proofBase64) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = Color(0xFF0B1522),
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .clip(RoundedCornerShape(16.dp)),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = provider.ifBlank { "Payment Screenshot" },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        if (transactionId.isNotBlank()) {
                            Text(
                                text = "TID: $transactionId",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = MonoFontFamily,
                                color = Color(0xFF7DD3FC),
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close image preview", tint = Color.White)
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "Full size payment screenshot",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentProofMiniBadge(
    provider: String,
    transactionId: String,
    hasScreenshot: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = EmeraldPaidBg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (hasScreenshot) Icons.Default.Verified else Icons.Default.ReceiptLong,
                contentDescription = null,
                tint = EmeraldPaid,
                modifier = Modifier.size(13.dp),
            )
            val label = buildString {
                if (provider.isNotBlank()) append(provider)
                else append("Proof")
                if (transactionId.isNotBlank()) {
                    append(" • TID: ")
                    append(transactionId.take(18))
                } else if (hasScreenshot) {
                    append(" Screenshot")
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = EmeraldPaid,
            )
        }
    }
}
