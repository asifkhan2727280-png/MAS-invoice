package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EmeraldPaid
import com.example.ui.theme.NavyPrimary
import com.example.util.ImageEncodingUtils
import com.example.util.PakistanTime
import java.io.ByteArrayOutputStream

data class SignaturePoint(val x: Float, val y: Float)

data class SignatureStroke(val points: List<SignaturePoint>)

object SignatureEncoder {
    /**
     * Renders captured freehand strokes to a compact, crisp transparent PNG Base64 string
     * so it fits comfortably inside Firestore invoice documents and renders cleanly on PDFs.
     */
    fun encodeStrokesToBase64(
        strokes: List<SignatureStroke>,
        sourceWidth: Float,
        sourceHeight: Float,
        targetWidth: Int = 420,
        targetHeight: Int = 150,
        inkColor: Int = AndroidColor.rgb(15, 41, 66),
    ): String {
        val validStrokes = strokes.filter { it.points.isNotEmpty() }
        if (validStrokes.isEmpty()) return ""

        val safeW = sourceWidth.coerceAtLeast(1f)
        val safeH = sourceHeight.coerceAtLeast(1f)
        val scaleX = targetWidth.toFloat() / safeW
        val scaleY = targetHeight.toFloat() / safeH

        val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        canvas.drawColor(AndroidColor.TRANSPARENT)

        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
            strokeWidth = 4.2f
        }

        for (stroke in validStrokes) {
            val pts = stroke.points
            if (pts.size == 1) {
                canvas.drawCircle(pts[0].x * scaleX, pts[0].y * scaleY, 2.5f, paint)
            } else {
                val path = AndroidPath()
                path.moveTo(pts[0].x * scaleX, pts[0].y * scaleY)
                for (i in 1 until pts.size) {
                    val prev = pts[i - 1]
                    val curr = pts[i]
                    val midX = ((prev.x + curr.x) / 2f) * scaleX
                    val midY = ((prev.y + curr.y) / 2f) * scaleY
                    path.quadTo(prev.x * scaleX, prev.y * scaleY, midX, midY)
                }
                val last = pts.last()
                path.lineTo(last.x * scaleX, last.y * scaleY)
                canvas.drawPath(path, paint)
            }
        }

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
        val bytes = out.toByteArray()
        bitmap.recycle()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvoiceSignatureCard(
    signatureBase64: String,
    signedBy: String,
    signedAt: String,
    savedCompanySignature: String,
    defaultSignerName: String,
    onSignatureChanged: (base64: String, signer: String, timestamp: String) -> Unit,
    onSaveAsDefault: ((base64: String, signer: String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var showPadDialog by remember { mutableStateOf(false) }
    val previewBitmap = remember(signatureBase64) {
        ImageEncodingUtils.decodeBase64ToImageBitmap(signatureBase64)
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = if (previewBitmap != null) Icons.Default.Verified else Icons.Default.Draw,
                        contentDescription = null,
                        tint = if (previewBitmap != null) EmeraldPaid else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text("Authorized Digital Signature", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (previewBitmap != null) {
                                "Signed by ${signedBy.ifBlank { defaultSignerName }} • $signedAt"
                            } else {
                                "Sign on-screen before finalizing & sending"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (previewBitmap != null) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .testTag("invoice_signature_preview"),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Captured authorized signature",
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
                    onClick = { showPadDialog = true },
                    modifier = Modifier.testTag("open_signature_pad_btn"),
                ) {
                    Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (previewBitmap != null) "Re-Sign Invoice" else "Sign On-Screen")
                }

                if (savedCompanySignature.isNotBlank() && signatureBase64 != savedCompanySignature) {
                    OutlinedButton(
                        onClick = {
                            onSignatureChanged(
                                savedCompanySignature,
                                defaultSignerName.ifBlank { "Authorized Signatory" },
                                PakistanTime.nowReadable(),
                            )
                        },
                        modifier = Modifier.testTag("use_company_signature_btn"),
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Use Saved Signature")
                    }
                }

                if (previewBitmap != null) {
                    TextButton(
                        onClick = { onSignatureChanged("", "", "") },
                        modifier = Modifier.testTag("clear_invoice_signature_btn"),
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }
        }
    }

    if (showPadDialog) {
        SignatureCaptureDialog(
            initialSignerName = signedBy.ifBlank { defaultSignerName.ifBlank { "Authorized Signatory" } },
            savedCompanySignature = savedCompanySignature,
            saveAsDefaultEnabled = onSaveAsDefault != null,
            onSave = { base64, signer, timestamp ->
                showPadDialog = false
                onSignatureChanged(base64, signer, timestamp)
            },
            onSaveWithDefault = { base64, signer, timestamp, makeDefault ->
                showPadDialog = false
                onSignatureChanged(base64, signer, timestamp)
                if (makeDefault && onSaveAsDefault != null) {
                    onSaveAsDefault(base64, signer)
                }
            },
            onDismiss = { showPadDialog = false },
        )
    }
}

@Composable
fun SignatureCaptureDialog(
    initialSignerName: String,
    savedCompanySignature: String = "",
    saveAsDefaultEnabled: Boolean = false,
    onSave: (base64: String, signer: String, timestamp: String) -> Unit,
    onSaveWithDefault: ((base64: String, signer: String, timestamp: String, makeDefault: Boolean) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var signerName by remember { mutableStateOf(initialSignerName) }
    val strokes = remember { mutableStateListOf<SignatureStroke>() }
    val currentPoints = remember { mutableStateListOf<SignaturePoint>() }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var redrawTick by remember { mutableIntStateOf(0) }
    var validationMsg by remember { mutableStateOf<String?>(null) }
    var saveAsDefault by remember(savedCompanySignature) { mutableStateOf(saveAsDefaultEnabled) }

    val hasInk = strokes.isNotEmpty() || currentPoints.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Draw, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Digital Signature")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = signerName,
                    onValueChange = { signerName = it },
                    label = { Text("Authorized Signer Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("signature_signer_name_input"),
                )

                Text(
                    text = "Draw your signature inside the box below using your finger or stylus:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(
                            width = 1.5.dp,
                            color = if (hasInk) NavyPrimary else Color(0xFF94A3B8),
                            shape = RoundedCornerShape(12.dp),
                        )
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                validationMsg = null
                                currentPoints.clear()
                                val startX = down.position.x.coerceIn(0f, canvasSize.width.toFloat())
                                val startY = down.position.y.coerceIn(0f, canvasSize.height.toFloat())
                                currentPoints.add(SignaturePoint(startX, startY))
                                redrawTick++
                                val pointerId = down.id
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    change.consume()
                                    val x = change.position.x.coerceIn(0f, canvasSize.width.toFloat())
                                    val y = change.position.y.coerceIn(0f, canvasSize.height.toFloat())
                                    val prev = currentPoints.lastOrNull()
                                    if (prev == null || kotlin.math.hypot((x - prev.x).toDouble(), (y - prev.y).toDouble()) >= 1.5) {
                                        currentPoints.add(SignaturePoint(x, y))
                                        redrawTick++
                                    }
                                }
                                if (currentPoints.isNotEmpty()) {
                                    strokes.add(SignatureStroke(currentPoints.toList()))
                                    currentPoints.clear()
                                    redrawTick++
                                }
                            }
                        }
                        .testTag("signature_canvas_pad"),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Subtle signing guide line
                        val guideY = size.height * 0.78f
                        drawLine(
                            color = Color(0xFFE2E8F0),
                            start = Offset(20f, guideY),
                            end = Offset(size.width - 20f, guideY),
                            strokeWidth = 2f,
                        )
                        // Read tick so Compose invalidates cleanly on point appends
                        val tick = redrawTick
                        if (tick >= 0) {
                            fun drawStroke(pts: List<SignaturePoint>) {
                                if (pts.isEmpty()) return
                                if (pts.size == 1) {
                                    drawCircle(
                                        color = Color(0xFF0F2942),
                                        radius = 3.5f,
                                        center = Offset(pts[0].x, pts[0].y),
                                    )
                                    return
                                }
                                val path = Path().apply {
                                    moveTo(pts[0].x, pts[0].y)
                                    for (i in 1 until pts.size) {
                                        val prev = pts[i - 1]
                                        val curr = pts[i]
                                        quadraticTo(
                                            prev.x,
                                            prev.y,
                                            (prev.x + curr.x) / 2f,
                                            (prev.y + curr.y) / 2f,
                                        )
                                    }
                                    lineTo(pts.last().x, pts.last().y)
                                }
                                drawPath(
                                    path = path,
                                    color = Color(0xFF0F2942),
                                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                )
                            }
                            strokes.forEach { drawStroke(it.points) }
                            drawStroke(currentPoints)
                        }
                    }

                    if (!hasInk) {
                        Text(
                            text = "Sign here",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFCBD5E1),
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(
                            onClick = {
                                if (strokes.isNotEmpty()) {
                                    strokes.removeAt(strokes.lastIndex)
                                    redrawTick++
                                }
                            },
                            enabled = strokes.isNotEmpty(),
                            modifier = Modifier.testTag("signature_undo_btn"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Undo")
                        }
                        TextButton(
                            onClick = {
                                strokes.clear()
                                currentPoints.clear()
                                redrawTick++
                            },
                            enabled = hasInk,
                            modifier = Modifier.testTag("signature_clear_btn"),
                        ) {
                            Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear")
                        }
                    }
                    if (savedCompanySignature.isNotBlank()) {
                        TextButton(
                            onClick = {
                                onSave(
                                    savedCompanySignature,
                                    signerName.trim().ifBlank { "Authorized Signatory" },
                                    PakistanTime.nowReadable(),
                                )
                            },
                        ) {
                            Text("Use Saved")
                        }
                    }
                }

                if (saveAsDefaultEnabled && onSaveWithDefault != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = saveAsDefault,
                            onCheckedChange = { saveAsDefault = it },
                            modifier = Modifier.testTag("save_signature_as_default_checkbox"),
                        )
                        Text(
                            text = "Save as default & auto-attach to invoices",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                validationMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val allStrokes = buildList {
                        addAll(strokes)
                        if (currentPoints.isNotEmpty()) add(SignatureStroke(currentPoints.toList()))
                    }
                    if (allStrokes.isEmpty()) {
                        validationMsg = "Please draw a signature first."
                        return@Button
                    }
                    val encoded = SignatureEncoder.encodeStrokesToBase64(
                        strokes = allStrokes,
                        sourceWidth = canvasSize.width.toFloat(),
                        sourceHeight = canvasSize.height.toFloat(),
                    )
                    if (encoded.isBlank()) {
                        validationMsg = "Could not capture signature. Try again."
                        return@Button
                    }
                    val cleanSigner = signerName.trim().ifBlank { "Authorized Signatory" }
                    val nowText = PakistanTime.nowReadable()
                    if (onSaveWithDefault != null) {
                        onSaveWithDefault(encoded, cleanSigner, nowText, saveAsDefault)
                    } else {
                        onSave(encoded, cleanSigner, nowText)
                    }
                },
                modifier = Modifier.testTag("save_signature_btn"),
            ) {
                Text("Save Signature")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
