package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.SourceAttachment
import com.example.model.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

private const val MAX_TEXT_CHARS = 24_000
private const val MAX_PDF_PAGES = 3
private const val MAX_IMAGE_DIMENSION = 1280
private const val MAX_PDF_DIMENSION = 1024

object SourceFileReader {

    suspend fun readUri(context: Context, uri: Uri): Result<SourceAttachment> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val mimeType = resolver.getType(uri).orEmpty().ifBlank { "application/octet-stream" }
                val (displayName, sizeBytes) = queryMeta(context, uri)

                when {
                    mimeType.startsWith("image/") -> {
                        val bitmap = decodeScaledBitmap(context, uri, MAX_IMAGE_DIMENSION)
                            ?: error("Could not decode the selected image.")
                        SourceAttachment(
                            displayName = displayName,
                            type = SourceType.IMAGE,
                            mimeType = mimeType,
                            sizeBytes = sizeBytes,
                            previewBitmap = bitmap,
                            pageBitmaps = listOf(bitmap),
                            pageCount = 1
                        )
                    }

                    mimeType == "application/pdf" || displayName.lowercase().endsWith(".pdf") -> {
                        renderPdfAttachment(context, uri, displayName, mimeType, sizeBytes)
                    }

                    else -> {
                        val bytes = resolver.openInputStream(uri)?.use { input ->
                            val out = ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            var total = 0
                            val limit = 512 * 1024 // 512 KB text cap for fast multimodal handling
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                val toWrite = min(read, limit - total)
                                if (toWrite > 0) {
                                    out.write(buffer, 0, toWrite)
                                    total += toWrite
                                }
                                if (total >= limit) break
                            }
                            out.toByteArray()
                        } ?: error("Could not open the selected file.")

                        if (bytes.isEmpty()) error("The selected file appears to be empty.")
                        val raw = bytes.toString(Charsets.UTF_8)
                            .replace("\u0000", "")
                            .trim()
                        if (raw.isBlank()) error("No readable text found inside this file.")

                        val isTruncated = raw.length > MAX_TEXT_CHARS
                        val text = if (isTruncated) raw.take(MAX_TEXT_CHARS) else raw
                        SourceAttachment(
                            displayName = displayName,
                            type = SourceType.TEXT,
                            mimeType = mimeType,
                            sizeBytes = if (sizeBytes > 0) sizeBytes else bytes.size.toLong(),
                            extractedText = text,
                            truncated = isTruncated
                        )
                    }
                }
            }
        }

    fun fromPastedText(rawText: String): SourceAttachment {
        val cleaned = rawText.trim()
        val truncated = cleaned.length > MAX_TEXT_CHARS
        val snippet = if (truncated) cleaned.take(MAX_TEXT_CHARS) else cleaned
        return SourceAttachment(
            displayName = "Pasted Notes",
            type = SourceType.NOTES,
            mimeType = "text/plain",
            sizeBytes = snippet.toByteArray(Charsets.UTF_8).size.toLong(),
            extractedText = snippet,
            truncated = truncated
        )
    }

    private fun renderPdfAttachment(
        context: Context,
        uri: Uri,
        displayName: String,
        mimeType: String,
        sizeBytes: Long
    ): SourceAttachment {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: error("Could not open PDF document.")
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                if (renderer.pageCount == 0) {
                    error("This PDF has no readable pages.")
                }
                val pagesToRender = min(renderer.pageCount, MAX_PDF_PAGES)
                val bitmaps = mutableListOf<Bitmap>()
                for (i in 0 until pagesToRender) {
                    renderer.openPage(i).use { page ->
                        val scale = MAX_PDF_DIMENSION.toFloat() / max(page.width, page.height).toFloat()
                        val w = max(1, (page.width * min(scale, 2f)).toInt())
                        val h = max(1, (page.height * min(scale, 2f)).toInt())
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        // Fill white first so transparent PDF backgrounds stay crisp and legible.
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmaps.add(bitmap)
                    }
                }
                return SourceAttachment(
                    displayName = displayName,
                    type = SourceType.PDF,
                    mimeType = mimeType,
                    sizeBytes = sizeBytes,
                    previewBitmap = bitmaps.firstOrNull(),
                    pageBitmaps = bitmaps,
                    pageCount = renderer.pageCount,
                    truncated = renderer.pageCount > MAX_PDF_PAGES
                )
            }
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDim * 2 || bounds.outHeight / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        val largest = max(decoded.width, decoded.height)
        return if (largest > maxDim) {
            val scale = maxDim.toFloat() / largest.toFloat()
            Bitmap.createScaledBitmap(
                decoded,
                max(1, (decoded.width * scale).toInt()),
                max(1, (decoded.height * scale).toInt()),
                true
            )
        } else {
            decoded
        }
    }

    private fun queryMeta(context: Context, uri: Uri): Pair<String, Long> {
        var name = "Uploaded file"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        name = cursor.getString(nameIdx)
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        return name to size
    }

    fun formatBytes(bytes: Long): String = when {
        bytes <= 0L -> ""
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> String.format("%.1f MB", bytes / (1024f * 1024f))
    }
}
