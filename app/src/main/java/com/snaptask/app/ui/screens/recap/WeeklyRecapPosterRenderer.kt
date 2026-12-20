package com.snaptask.app.ui.screens.recap

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.snaptask.app.util.GalleryUtils
import kotlin.math.max
import kotlin.math.roundToInt

internal data class RecapPosterData(
    val weekTitle: String,
    val weekRange: String,
    val headline: String,
    val doneCountValue: String,
    val doneLabel: String,
    val avgMinutesValue: String,
    val avgLabel: String,
    val streakValue: String,
    val streakLabel: String,
    val highlightPhotoPaths: List<String>,
    val footerText: String
)

internal fun renderWeeklyRecapPosterBitmap(
    data: RecapPosterData,
    isDarkTheme: Boolean
): Bitmap {
    return try {
        renderWeeklyRecapPosterAtScale(
            data = data,
            isDarkTheme = isDarkTheme,
            scale = 1f,
            config = Bitmap.Config.ARGB_8888
        )
    } catch (_: OutOfMemoryError) {
        System.gc()
        renderWeeklyRecapPosterAtScale(
            data = data,
            isDarkTheme = isDarkTheme,
            scale = 720f / 1080f,
            config = Bitmap.Config.RGB_565
        )
    }
}

private fun renderWeeklyRecapPosterAtScale(
    data: RecapPosterData,
    isDarkTheme: Boolean,
    scale: Float,
    config: Bitmap.Config
): Bitmap {
    val w = (1080f * scale).roundToInt().coerceAtLeast(1)
    val h = (1680f * scale).roundToInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(w, h, config)
    val canvas = Canvas(bitmap)
    canvas.scale(scale, scale)

    val bgColor = if (isDarkTheme) 0xFF141210.toInt() else 0xFFF7F4EE.toInt()
    val surfaceColor = if (isDarkTheme) 0xFF211E1A.toInt() else 0xFFFFFFFF.toInt()
    val borderColor = if (isDarkTheme) 0x26FFFFFF else 0x1A181614
    val textColor = if (isDarkTheme) 0xFFFAFAF6.toInt() else 0xFF181614.toInt()
    val mutedColor = if (isDarkTheme) 0xFFAFA89F.toInt() else 0xFF6B655D.toInt()
    val accentColor = 0xFFCC321B.toInt()

    canvas.drawColor(bgColor)

    val marginX = 64f
    val contentW = 1080f - marginX * 2f

    // Top pill badge: SnapTask + date range
    val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surfaceColor }
    val pillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = borderColor
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    val topPillRect = RectF(marginX, 74f, 1080f - marginX, 146f)
    canvas.drawRoundRect(topPillRect, 36f, 36f, pillPaint)
    canvas.drawRoundRect(topPillRect, 36f, 36f, pillStroke)

    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
    canvas.drawCircle(marginX + 38f, 110f, 11f, dotPaint)

    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textSize = 27f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("SnapTask", marginX + 66f, 120f, brandPaint)

    val rangePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedColor
        textSize = 26f
        textAlign = Paint.Align.RIGHT
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText(data.weekRange, 1080f - marginX - 30f, 119f, rangePaint)

    // Week title
    val weekPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        textSize = 26f
        letterSpacing = 0.08f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText(data.weekTitle.uppercase(), marginX, 218f, weekPaint)

    // Headline wrapped safely across up to 3 lines
    val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textSize = 62f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val lines = buildRecapHeadlineLines(
        text = data.headline,
        maxWidthPx = contentW,
        maxLines = 3,
        measureWidth = headlinePaint::measureText
    )
    var y = 296f
    lines.forEach { line ->
        canvas.drawText(line, marginX, y, headlinePaint)
        y += 74f
    }

    // Stat cards row
    val statsTop = (y + 18f).coerceAtLeast(456f)
    val cardGap = 18f
    val cardW = (contentW - cardGap * 2f) / 3f
    val cardH = 166f
    drawStatTile(
        canvas = canvas,
        rect = RectF(marginX, statsTop, marginX + cardW, statsTop + cardH),
        value = data.doneCountValue,
        label = data.doneLabel,
        bgColor = accentColor,
        borderColor = 0x26181614,
        valueColor = 0xFFFFFDF9.toInt(),
        labelColor = 0xE6FFFDF9.toInt()
    )
    drawStatTile(
        canvas = canvas,
        rect = RectF(marginX + cardW + cardGap, statsTop, marginX + cardW * 2f + cardGap, statsTop + cardH),
        value = data.avgMinutesValue,
        label = data.avgLabel,
        bgColor = surfaceColor,
        borderColor = borderColor,
        valueColor = textColor,
        labelColor = mutedColor
    )
    drawStatTile(
        canvas = canvas,
        rect = RectF(marginX + (cardW + cardGap) * 2f, statsTop, 1080f - marginX, statsTop + cardH),
        value = data.streakValue,
        label = data.streakLabel,
        bgColor = surfaceColor,
        borderColor = borderColor,
        valueColor = textColor,
        labelColor = mutedColor
    )

    // Photo collage frame
    val collageTop = statsTop + cardH + 34f
    val collageBottom = 1528f
    val collageRect = RectF(marginX, collageTop, 1080f - marginX, collageBottom)
    val photos = data.highlightPhotoPaths.take(4)
    if (photos.isEmpty()) {
        drawEmptyCollageCard(
            canvas = canvas,
            rect = collageRect,
            surfaceColor = surfaceColor,
            borderColor = borderColor,
            accentColor = accentColor,
            textColor = textColor,
            mutedColor = mutedColor,
            caption = data.footerText
        )
    } else {
        drawPhotoCollageGrid(
            canvas = canvas,
            area = collageRect,
            photoPaths = photos,
            scale = scale,
            surfaceColor = surfaceColor,
            borderColor = borderColor
        )
    }

    // Bottom footer signature
    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedColor
        textSize = 26f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(data.footerText, 540f, 1606f, footerPaint)

    return bitmap
}

private fun drawStatTile(
    canvas: Canvas,
    rect: RectF,
    value: String,
    label: String,
    bgColor: Int,
    borderColor: Int,
    valueColor: Int,
    labelColor: Int
) {
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = borderColor
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    canvas.drawRoundRect(rect, 34f, 34f, bgPaint)
    canvas.drawRoundRect(rect, 34f, 34f, strokePaint)

    val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = valueColor
        textSize = 46f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = labelColor
        textSize = 24f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val fittedVal = trimWithEllipsis(value, rect.width() - 44f, valuePaint::measureText)
    val fittedLbl = trimWithEllipsis(label, rect.width() - 44f, labelPaint::measureText)
    canvas.drawText(fittedVal, rect.left + 24f, rect.top + 82f, valuePaint)
    canvas.drawText(fittedLbl, rect.left + 24f, rect.top + 126f, labelPaint)
}

private fun drawPhotoCollageGrid(
    canvas: Canvas,
    area: RectF,
    photoPaths: List<String>,
    scale: Float,
    surfaceColor: Int,
    borderColor: Int
) {
    val gap = 18f
    val cellRects = when (photoPaths.size) {
        1 -> listOf(area)
        2 -> {
            val halfW = (area.width() - gap) / 2f
            listOf(
                RectF(area.left, area.top, area.left + halfW, area.bottom),
                RectF(area.left + halfW + gap, area.top, area.right, area.bottom)
            )
        }
        else -> {
            val halfW = (area.width() - gap) / 2f
            val halfH = (area.height() - gap) / 2f
            listOf(
                RectF(area.left, area.top, area.left + halfW, area.top + halfH),
                RectF(area.left + halfW + gap, area.top, area.right, area.top + halfH),
                RectF(area.left, area.top + halfH + gap, area.left + halfW, area.bottom),
                RectF(area.left + halfW + gap, area.top + halfH + gap, area.right, area.bottom)
            )
        }
    }

    val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surfaceColor }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = borderColor
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    cellRects.forEachIndexed { idx, rect ->
        val path = photoPaths.getOrNull(idx)
        val radius = 34f
        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        val bmp = if (path != null) {
            GalleryUtils.decodeSampledFile(
                path = path,
                maxDim = (max(rect.width(), rect.height()) * scale).roundToInt().coerceAtLeast(240)
            )
        } else {
            null
        }
        canvas.save()
        canvas.clipPath(clipPath)
        if (bmp != null) {
            try {
                drawCenterCrop(canvas, bmp, rect)
            } finally {
                if (!bmp.isRecycled) bmp.recycle()
            }
        } else {
            canvas.drawRect(rect, fallbackPaint)
        }
        canvas.restore()
        canvas.drawRoundRect(rect, radius, radius, borderPaint)
    }
}

private fun drawEmptyCollageCard(
    canvas: Canvas,
    rect: RectF,
    surfaceColor: Int,
    borderColor: Int,
    accentColor: Int,
    textColor: Int,
    mutedColor: Int,
    caption: String
) {
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surfaceColor }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = borderColor
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    canvas.drawRoundRect(rect, 40f, 40f, bgPaint)
    canvas.drawRoundRect(rect, 40f, 40f, strokePaint)

    val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
    canvas.drawCircle(rect.centerX(), rect.centerY() - 32f, 42f, circlePaint)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textSize = 34f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("SnapTask", rect.centerX(), rect.centerY() + 58f, titlePaint)

    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedColor
        textSize = 25f
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(
        trimWithEllipsis(caption, rect.width() - 80f, subPaint::measureText),
        rect.centerX(),
        rect.centerY() + 102f,
        subPaint
    )
}

private fun drawCenterCrop(canvas: Canvas, bmp: Bitmap, dst: RectF) {
    val scale = max(dst.width() / bmp.width, dst.height() / bmp.height)
    val srcW = (dst.width() / scale).roundToInt().coerceAtMost(bmp.width)
    val srcH = (dst.height() / scale).roundToInt().coerceAtMost(bmp.height)
    val srcLeft = ((bmp.width - srcW) / 2).coerceAtLeast(0)
    val srcTop = ((bmp.height - srcH) / 2).coerceAtLeast(0)
    val srcRect = Rect(srcLeft, srcTop, srcLeft + srcW, srcTop + srcH)
    canvas.drawBitmap(bmp, srcRect, dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
}

internal fun buildRecapHeadlineLines(
    text: String,
    maxWidthPx: Float,
    maxLines: Int = 3,
    measureWidth: (String) -> Float
): List<String> {
    val cleaned = text.trim().replace(Regex("\\s+"), " ")
    if (cleaned.isEmpty() || maxLines <= 0) return emptyList()
    val words = cleaned.split(" ")
    val lines = mutableListOf<String>()
    var current = StringBuilder()

    for (word in words) {
        val candidate = if (current.isEmpty()) word else "$current $word"
        if (measureWidth(candidate) <= maxWidthPx) {
            current = StringBuilder(candidate)
        } else {
            if (current.isEmpty()) {
                lines += trimWithEllipsis(word, maxWidthPx, measureWidth)
                if (lines.size >= maxLines) return lines
            } else {
                lines += current.toString()
                if (lines.size >= maxLines) {
                    val lastIdx = lines.lastIndex
                    lines[lastIdx] = trimWithEllipsis("${lines[lastIdx]} $word", maxWidthPx, measureWidth)
                    return lines
                }
                current = StringBuilder(word)
            }
        }
    }
    if (current.isNotEmpty() && lines.size < maxLines) {
        lines += current.toString()
    }
    return lines
}

private fun trimWithEllipsis(
    text: String,
    maxWidthPx: Float,
    measureWidth: (String) -> Float
): String {
    if (text.isEmpty() || measureWidth(text) <= maxWidthPx) return text
    val ellipsis = "…"
    if (measureWidth(ellipsis) > maxWidthPx) return ""
    var low = 0
    var high = text.length
    while (low < high) {
        val mid = (low + high + 1) / 2
        if (measureWidth(text.substring(0, mid).trimEnd() + ellipsis) <= maxWidthPx) low = mid else high = mid - 1
    }
    var end = low
    if (end in 1 until text.length && Character.isHighSurrogate(text[end - 1])) end--
    return text.substring(0, end).trimEnd() + ellipsis
}
