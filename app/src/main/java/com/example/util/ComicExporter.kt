package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.ComicIssue
import com.example.model.ComicPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.max

object ComicExporter {

    suspend fun exportComicPageAndShare(context: Context, issue: ComicIssue): Result<Unit> =
        withContext(Dispatchers.Default) {
            runCatching {
                val bitmap = renderComicPage(context, issue)
                val shareDir = File(context.cacheDir, "shared_comics").apply { mkdirs() }
                val safeName = issue.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "comic" }
                val outFile = File(shareDir, "${safeName}_issue.png")
                FileOutputStream(outFile).use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
                }
                val authority = "${context.packageName}.fileprovider"
                val uri = FileProvider.getUriForFile(context, authority, outFile)

                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, issue.title)
                    putExtra(Intent.EXTRA_TEXT, "${issue.title} — ${issue.subtitle}")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(sendIntent, "Share Comic Page").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                withContext(Dispatchers.Main) {
                    context.startActivity(chooser)
                }
            }
        }

    fun shareScriptAsText(context: Context, issue: ComicIssue) {
        val sb = StringBuilder()
        sb.appendLine(issue.title.uppercase())
        sb.appendLine(issue.subtitle)
        sb.appendLine("Style: ${issue.style.label} | Tone: ${issue.tone.label}")
        sb.appendLine("Source: ${issue.sourceName}")
        sb.appendLine()
        issue.panels.forEach { panel ->
            sb.appendLine("PANEL ${panel.panelNumber}: ${panel.title}")
            if (panel.caption.isNotBlank()) sb.appendLine("  [Caption] ${panel.caption}")
            panel.dialogue.forEach { line ->
                val tag = when (line.style) {
                    "thought" -> "(thinks)"
                    "shout" -> "(shouts)"
                    else -> ""
                }
                sb.appendLine("  ${line.speaker} $tag: \"${line.text}\"")
            }
            if (panel.sfx.isNotBlank()) sb.appendLine("  *${panel.sfx}*")
            sb.appendLine()
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, issue.title)
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        val chooser = Intent.createChooser(intent, "Share Comic Script").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun renderComicPage(context: Context, issue: ComicIssue): Bitmap {
        val width = 1240
        val margin = 44
        val gutter = 28
        val cols = if (issue.panels.size >= 4) 2 else 1
        val cellWidth = (width - margin * 2 - gutter * (cols - 1)) / cols
        val imageHeight = cellWidth

        val titleFont = ResourcesCompat.getFont(context, R.font.bangers) ?: Typeface.DEFAULT_BOLD
        val comicFont = ResourcesCompat.getFont(context, R.font.comic_neue) ?: Typeface.DEFAULT
        val uiFont = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.DEFAULT

        val inkColor = Color.rgb(30, 27, 24)
        val paperColor = Color.rgb(255, 248, 238)
        val vermilion = Color.rgb(217, 56, 41)
        val captionBg = Color.rgb(255, 240, 184)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 72f
            typeface = titleFont
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(83, 74, 66)
            textSize = 26f
            typeface = uiFont
        }
        val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 23f
            typeface = comicFont
        }
        val dialoguePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 22f
            typeface = comicFont
        }
        val speakerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = vermilion
            textSize = 20f
            typeface = Typeface.create(uiFont, Typeface.BOLD)
        }
        val sfxPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = vermilion
            textSize = 36f
            typeface = titleFont
        }

        // Measure dynamic panel heights per row
        val rows = issue.panels.chunked(cols)
        val panelTextHeights = issue.panels.associateWith { panel ->
            measurePanelFooterHeight(panel, cellWidth - 28, captionPaint, dialoguePaint, speakerPaint)
        }
        val rowHeights = rows.map { row ->
            val maxFooter = row.maxOfOrNull { panelTextHeights[it] ?: 90 } ?: 90
            imageHeight + maxFooter
        }

        val headerHeight = 190
        val footerBrandHeight = 64
        val totalHeight = margin + headerHeight + rowHeights.sum() + gutter * max(0, rows.size - 1) + footerBrandHeight + margin

        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(paperColor)

        // Subtle halftone corner pattern
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(18, 30, 27, 24) }
        for (y in 20 until totalHeight step 26) {
            for (x in 20 until width step 26) {
                canvas.drawCircle(x.toFloat(), y.toFloat(), 2.2f, dotPaint)
            }
        }

        // Masthead banner
        val bannerRect = RectF(margin.toFloat(), margin.toFloat(), (width - margin).toFloat(), (margin + 150).toFloat())
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = inkColor }
        canvas.drawRect(bannerRect.left + 8, bannerRect.top + 8, bannerRect.right + 8, bannerRect.bottom + 8, shadowPaint)
        canvas.drawRect(bannerRect, fillPaint)
        canvas.drawRect(bannerRect, borderPaint)

        // Vermilion accent stripe
        fillPaint.color = vermilion
        canvas.drawRect(bannerRect.left, bannerRect.top, bannerRect.left + 20, bannerRect.bottom, fillPaint)

        val titleLayout = StaticLayout.Builder.obtain(issue.title.uppercase(), 0, issue.title.length, titlePaint, width - margin * 2 - 110)
            .setMaxLines(1)
            .build()
        canvas.save()
        canvas.translate(bannerRect.left + 40, bannerRect.top + 20)
        titleLayout.draw(canvas)
        canvas.restore()

        val metaText = "${issue.subtitle}  •  ${issue.style.label.uppercase()}  •  ${issue.panels.size} PANELS"
        val subLayout = StaticLayout.Builder.obtain(metaText, 0, metaText.length, subtitlePaint, width - margin * 2 - 80)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(bannerRect.left + 40, bannerRect.top + 100)
        subLayout.draw(canvas)
        canvas.restore()

        var cursorY = margin + headerHeight
        rows.forEach { row ->
            val rHeight = row.maxOf { imageHeight + (panelTextHeights[it] ?: 90) }
            row.forEachIndexed { colIdx, panel ->
                val left = margin + colIdx * (cellWidth + gutter)
                val panelRect = RectF(left.toFloat(), cursorY.toFloat(), (left + cellWidth).toFloat(), (cursorY + rHeight).toFloat())

                // Hard offset comic drop shadow
                canvas.drawRect(panelRect.left + 6, panelRect.top + 6, panelRect.right + 6, panelRect.bottom + 6, shadowPaint)
                fillPaint.color = Color.WHITE
                canvas.drawRect(panelRect, fillPaint)

                // Art area
                val artRect = Rect(left, cursorY, left + cellWidth, cursorY + imageHeight)
                val artBmp = panel.imagePath?.let { path -> runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
                if (artBmp != null) {
                    drawCenterCrop(canvas, artBmp, artRect)
                    artBmp.recycle()
                } else {
                    fillPaint.color = Color.rgb(243, 233, 218)
                    canvas.drawRect(artRect, fillPaint)
                    val placeholderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(120, 110, 98)
                        textSize = 26f
                        typeface = uiFont
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText("PANEL ${panel.panelNumber} • NOT INKED", artRect.exactCenterX(), artRect.exactCenterY(), placeholderPaint)
                }

                // Panel number stamp
                fillPaint.color = inkColor
                canvas.drawRect(left.toFloat(), cursorY.toFloat(), (left + 48).toFloat(), (cursorY + 42).toFloat(), fillPaint)
                val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 28f
                    typeface = titleFont
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("${panel.panelNumber}", (left + 24).toFloat(), (cursorY + 31).toFloat(), numPaint)

                // Optional SFX badge on top-right of panel art
                if (panel.sfx.isNotBlank()) {
                    val sfxText = panel.sfx.uppercase()
                    val sfxW = sfxPaint.measureText(sfxText) + 26f
                    val sfxBox = RectF((left + cellWidth - sfxW - 14), (cursorY + 14).toFloat(), (left + cellWidth - 14).toFloat(), (cursorY + 62).toFloat())
                    canvas.save()
                    canvas.rotate(4f, sfxBox.centerX(), sfxBox.centerY())
                    fillPaint.color = Color.rgb(255, 228, 94)
                    canvas.drawRoundRect(sfxBox, 8f, 8f, fillPaint)
                    canvas.drawRoundRect(sfxBox, 8f, 8f, Paint(borderPaint).apply { strokeWidth = 3f })
                    canvas.drawText(sfxText, sfxBox.left + 13f, sfxBox.bottom - 12f, sfxPaint)
                    canvas.restore()
                }

                // Divider & Footer copy (caption + dialogue)
                canvas.drawLine(left.toFloat(), (cursorY + imageHeight).toFloat(), (left + cellWidth).toFloat(), (cursorY + imageHeight).toFloat(), borderPaint)
                var textY = cursorY + imageHeight + 14
                val textWidth = cellWidth - 28

                if (panel.caption.isNotBlank()) {
                    val capLayout = StaticLayout.Builder.obtain(panel.caption, 0, panel.caption.length, captionPaint, textWidth - 16)
                        .setLineSpacing(2f, 1f)
                        .build()
                    val capRect = RectF((left + 10).toFloat(), textY.toFloat(), (left + cellWidth - 10).toFloat(), (textY + capLayout.height + 14).toFloat())
                    fillPaint.color = captionBg
                    canvas.drawRect(capRect, fillPaint)
                    canvas.drawRect(capRect, Paint(borderPaint).apply { strokeWidth = 2.5f })
                    canvas.save()
                    canvas.translate(capRect.left + 8f, capRect.top + 7f)
                    capLayout.draw(canvas)
                    canvas.restore()
                    textY += capLayout.height + 24
                }

                panel.dialogue.forEach { line ->
                    val label = if (line.speaker.isNotBlank()) "${line.speaker.uppercase()}: " else ""
                    val full = "$label${line.text}"
                    val dlgLayout = StaticLayout.Builder.obtain(full, 0, full.length, dialoguePaint, textWidth)
                        .setLineSpacing(2f, 1f)
                        .build()
                    canvas.save()
                    canvas.translate((left + 14).toFloat(), textY.toFloat())
                    dlgLayout.draw(canvas)
                    canvas.restore()
                    textY += dlgLayout.height + 10
                }

                canvas.drawRect(panelRect, borderPaint)
            }
            cursorY += rHeight + gutter
        }

        // Brand footer
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(110, 98, 86)
            textSize = 22f
            typeface = uiFont
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Created with PagePanel  •  ${issue.sourceName}", width / 2f, (totalHeight - margin + 6).toFloat(), brandPaint)
        return bitmap
    }

    private fun measurePanelFooterHeight(
        panel: ComicPanel,
        textWidth: Int,
        captionPaint: TextPaint,
        dialoguePaint: TextPaint,
        speakerPaint: TextPaint
    ): Int {
        var h = 28
        if (panel.caption.isNotBlank()) {
            val layout = StaticLayout.Builder.obtain(panel.caption, 0, panel.caption.length, captionPaint, max(40, textWidth - 16))
                .setLineSpacing(2f, 1f)
                .build()
            h += layout.height + 24
        }
        panel.dialogue.forEach { line ->
            val label = if (line.speaker.isNotBlank()) "${line.speaker.uppercase()}: " else ""
            val full = "$label${line.text}"
            val layout = StaticLayout.Builder.obtain(full, 0, full.length, dialoguePaint, max(40, textWidth))
                .setLineSpacing(2f, 1f)
                .build()
            h += layout.height + 10
        }
        return max(84, h)
    }

    private fun drawCenterCrop(canvas: Canvas, bitmap: Bitmap, dest: Rect) {
        val bw = bitmap.width.toFloat()
        val bh = bitmap.height.toFloat()
        val dw = dest.width().toFloat()
        val dh = dest.height().toFloat()
        val srcRect = if (bw / bh > dw / dh) {
            val cropW = (bh * (dw / dh)).toInt()
            val left = ((bw - cropW) / 2f).toInt()
            Rect(left, 0, left + cropW, bitmap.height)
        } else {
            val cropH = (bw / (dw / dh)).toInt()
            val top = ((bh - cropH) / 2f).toInt()
            Rect(0, top, bitmap.width, top + cropH)
        }
        canvas.drawBitmap(bitmap, srcRect, dest, Paint(Paint.FILTER_BITMAP_FLAG))
    }
}
