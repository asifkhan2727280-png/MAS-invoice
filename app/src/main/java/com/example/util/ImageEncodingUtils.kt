package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream

object ImageEncodingUtils {
    fun encodeUriToBase64(context: Context, uri: Uri, maxDim: Int = 512): String? {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val original = BitmapFactory.decodeStream(input)
            input.close()
            if (original == null) return null

            val ratio = minOf(
                maxDim.toFloat() / original.width.coerceAtLeast(1),
                maxDim.toFloat() / original.height.coerceAtLeast(1),
                1f,
            )
            val targetW = (original.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (original.height * ratio).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(original, targetW, targetH, true)

            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
            var bytes = out.toByteArray()
            if (bytes.size > 220_000) {
                out.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                bytes = out.toByteArray()
            }
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Memory-safe screenshot encoder optimized for mobile payment receipts (Easypaisa, JazzCash, Bank Transfer).
     * Uses bounds-first decoding + adaptive JPEG quality so TID text stays legible while fitting inside Firestore.
     */
    fun encodeScreenshotToBase64(
        context: Context,
        uri: Uri,
        maxDim: Int = 780,
        maxBytes: Int = 240_000,
    ): String? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

            var sampleSize = 1
            while (
                (boundsOpts.outWidth / sampleSize) > maxDim * 2 ||
                (boundsOpts.outHeight / sampleSize) > maxDim * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val ratio = minOf(
                maxDim.toFloat() / decoded.width.coerceAtLeast(1),
                maxDim.toFloat() / decoded.height.coerceAtLeast(1),
                1f,
            )
            val targetW = (decoded.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * ratio).toInt().coerceAtLeast(1)
            val scaled = if (targetW != decoded.width || targetH != decoded.height) {
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val out = ByteArrayOutputStream()
            var quality = 78
            var bytes: ByteArray
            do {
                out.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                bytes = out.toByteArray()
                quality -= 12
            } while (bytes.size > maxBytes && quality >= 30)

            scaled.recycle()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Encodes an uploaded payment QR image (Easypaisa, JazzCash, bank app QR screenshot)
     * preserving sharp module contrast so scanners read it reliably while keeping size compact.
     */
    fun encodeQrImageToBase64(
        context: Context,
        uri: Uri,
        maxDim: Int = 520,
        maxBytes: Int = 75_000,
    ): String? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

            var sampleSize = 1
            while (
                (boundsOpts.outWidth / sampleSize) > maxDim * 2 ||
                (boundsOpts.outHeight / sampleSize) > maxDim * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val ratio = minOf(
                maxDim.toFloat() / decoded.width.coerceAtLeast(1),
                maxDim.toFloat() / decoded.height.coerceAtLeast(1),
                1f,
            )
            val targetW = (decoded.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * ratio).toInt().coerceAtLeast(1)
            val scaled = if (targetW != decoded.width || targetH != decoded.height) {
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
            var bytes = out.toByteArray()
            if (bytes.size > maxBytes) {
                var quality = 88
                do {
                    out.reset()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    bytes = out.toByteArray()
                    quality -= 10
                } while (bytes.size > maxBytes && quality >= 58)
            }
            if (bytes.size > maxBytes) {
                val smaller = Bitmap.createScaledBitmap(
                    scaled,
                    (scaled.width * 0.78f).toInt().coerceAtLeast(220),
                    (scaled.height * 0.78f).toInt().coerceAtLeast(220),
                    true,
                )
                out.reset()
                smaller.compress(Bitmap.CompressFormat.JPEG, 78, out)
                bytes = out.toByteArray()
                if (smaller !== scaled) smaller.recycle()
            }
            scaled.recycle()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Loads a memory-safe downscaled mutable ARGB_8888 bitmap from a Photo Picker URI.
     */
    fun decodeScaledBitmapFromUri(context: Context, uri: Uri, maxDim: Int = 380): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

            var sampleSize = 1
            while (
                (boundsOpts.outWidth / sampleSize) > maxDim * 2 ||
                (boundsOpts.outHeight / sampleSize) > maxDim * 2
            ) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val ratio = minOf(
                maxDim.toFloat() / decoded.width.coerceAtLeast(1),
                maxDim.toFloat() / decoded.height.coerceAtLeast(1),
                1f,
            )
            val targetW = (decoded.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * ratio).toInt().coerceAtLeast(1)
            val scaled = if (targetW != decoded.width || targetH != decoded.height) {
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }
            if (scaled.config == Bitmap.Config.ARGB_8888) scaled
            else scaled.copy(Bitmap.Config.ARGB_8888, false).also { scaled.recycle() }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Cleans a photographed/scanned rubber stamp: converts white/grey paper background
     * to transparent pixels, softly boosts ink contrast, and trims excess empty margins.
     */
    fun cleanStampBitmap(
        source: Bitmap,
        removeBackground: Boolean = true,
        threshold: Int = 205,
        enhanceInk: Boolean = true,
        trimMargins: Boolean = true,
    ): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val safeThreshold = threshold.coerceIn(120, 250)
        val softEdge = (safeThreshold - 42).coerceAtLeast(60)
        var minX = w
        var minY = h
        var maxX = 0
        var maxY = 0
        var hasVisible = false

        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val color = pixels[rowOffset + x]
                val a = (color ushr 24) and 0xFF
                var r = (color ushr 16) and 0xFF
                var g = (color ushr 8) and 0xFF
                var b = color and 0xFF

                if (a < 16) {
                    pixels[rowOffset + x] = 0
                    continue
                }

                val lum = (0.299f * r + 0.587f * g + 0.114f * b).toInt()
                val outAlpha = if (removeBackground) {
                    when {
                        lum >= safeThreshold -> 0
                        lum <= softEdge -> a
                        else -> {
                            val t = (safeThreshold - lum).toFloat() / (safeThreshold - softEdge).coerceAtLeast(1)
                            (a * t.coerceIn(0f, 1f)).toInt()
                        }
                    }
                } else {
                    a
                }

                if (outAlpha > 18) {
                    if (enhanceInk) {
                        r = ((r - 20) * 0.92f).toInt().coerceIn(0, 255)
                        g = ((g - 20) * 0.92f).toInt().coerceIn(0, 255)
                        b = ((b - 12) * 0.95f).toInt().coerceIn(0, 255)
                    }
                    pixels[rowOffset + x] = (outAlpha shl 24) or (r shl 16) or (g shl 8) or b
                    if (x < minX) minX = x
                    if (y < minY) minY = y
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y
                    hasVisible = true
                } else {
                    pixels[rowOffset + x] = 0
                }
            }
        }

        val cleaned = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        cleaned.setPixels(pixels, 0, w, 0, 0, w, h)

        if (!trimMargins || !hasVisible) return cleaned
        val pad = 4
        val cropLeft = (minX - pad).coerceAtLeast(0)
        val cropTop = (minY - pad).coerceAtLeast(0)
        val cropRight = (maxX + pad + 1).coerceAtMost(w)
        val cropBottom = (maxY + pad + 1).coerceAtMost(h)
        val cropW = (cropRight - cropLeft).coerceAtLeast(1)
        val cropH = (cropBottom - cropTop).coerceAtLeast(1)
        if (cropW >= w - 4 && cropH >= h - 4) return cleaned

        return Bitmap.createBitmap(cleaned, cropLeft, cropTop, cropW, cropH).also {
            if (it !== cleaned) cleaned.recycle()
        }
    }

    fun encodeBitmapToPngBase64(bitmap: Bitmap, maxBytes: Int = 220_000): String {
        var current = bitmap
        val out = ByteArrayOutputStream()
        var quality = 92
        while (true) {
            out.reset()
            current.compress(Bitmap.CompressFormat.PNG, quality, out)
            val bytes = out.toByteArray()
            if (bytes.size <= maxBytes || current.width <= 120 || current.height <= 120) {
                if (current !== bitmap) current.recycle()
                return Base64.encodeToString(bytes, Base64.NO_WRAP)
            }
            val nextW = (current.width * 0.78f).toInt().coerceAtLeast(100)
            val nextH = (current.height * 0.78f).toInt().coerceAtLeast(100)
            val scaled = Bitmap.createScaledBitmap(current, nextW, nextH, true)
            if (current !== bitmap) current.recycle()
            current = scaled
            quality = 85
        }
    }

    fun decodeBase64ToBitmap(base64Str: String): Bitmap? {
        if (base64Str.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64Str, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64ToImageBitmap(base64Str: String): ImageBitmap? {
        return decodeBase64ToBitmap(base64Str)?.asImageBitmap()
    }
}
