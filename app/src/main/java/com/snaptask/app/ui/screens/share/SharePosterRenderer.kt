package com.snaptask.app.ui.screens.share

import com.snaptask.app.util.FileUtils
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.snaptask.app.domain.model.Task
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

internal fun renderSharePosterBitmap(
    task: Task,
    dateLabel: String,
    formatIndex: Int,
    beforeLabel: String = "TRƯỚC",
    afterLabel: String = "SAU",
    currentLabel: String = "HIỆN TẠI"
): Bitmap {
    return try {
        renderSharePosterAtScale(
            task = task,
            dateLabel = dateLabel,
            formatIndex = formatIndex,
            scale = 1f,
            config = Bitmap.Config.ARGB_8888,
            beforeLabel = beforeLabel,
            afterLabel = afterLabel,
            currentLabel = currentLabel
        )
    } catch (_: OutOfMemoryError) {
        System.gc()
        renderSharePosterAtScale(
            task = task,
            dateLabel = dateLabel,
            formatIndex = formatIndex,
            scale = 720f / 1080f,
            config = Bitmap.Config.RGB_565,
            beforeLabel = beforeLabel,
            afterLabel = afterLabel,
            currentLabel = currentLabel
        )
    }
}

private fun renderSharePosterAtScale(
    task: Task,
    dateLabel: String,
    formatIndex: Int,
    scale: Float,
    config: Bitmap.Config,
    beforeLabel: String,
    afterLabel: String,
    currentLabel: String
): Bitmap {
    val baseWidth = 1080
    val baseHeight = if (formatIndex == 0) 1680 else 1080
    val outWidth = (baseWidth * scale).roundToInt().coerceAtLeast(1)
    val outHeight = (baseHeight * scale).roundToInt().coerceAtLeast(1)
    val poster = Bitmap.createBitmap(outWidth, outHeight, config)

    var beforeBmp: Bitmap? = null
    var afterBmp: Bitmap? = null

    try {
        val canvas = Canvas(poster)
        if (config == Bitmap.Config.RGB_565) {
            canvas.drawColor(0xFFF7F4EE.toInt())
        }
        if (scale != 1f) {
            canvas.scale(scale, scale)
        }

        val width = baseWidth
        val height = baseHeight

        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF7F4EE.toInt() }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE2DCD0.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        val sealPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFCC321B.toInt() }
        val slotBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEFEAE0.toInt() }

        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), 72f, 72f, paperPaint)
        canvas.drawRoundRect(RectF(2f, 2f, width - 2f, height - 2f), 70f, 70f, borderPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF181614.toInt()
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCC321B.toInt()
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }

        val pad = 52f
        canvas.drawText("SnapTask", pad, 94f, brandPaint)
        canvas.drawText(dateLabel, width - pad, 92f, datePaint)

        val contentTop = 132f
        val contentBottom = height - 138f
        val gap = 24f

        val decodeMaxDim = (1080 * scale).roundToInt().coerceAtLeast(540)
        beforeBmp = decodeSampledFile(task.beforeImageUri, decodeMaxDim)
        val afterUri = task.afterImageUri
        val hasAnyAfter = FileUtils.toLocalFile(afterUri)?.exists() == true
        val hasDistinctAfter = hasAnyAfter && afterUri != task.beforeImageUri
        afterBmp = if (hasDistinctAfter) {
            decodeSampledFile(afterUri, decodeMaxDim)
        } else {
            beforeBmp
        }

        if (formatIndex == 2) {
            val slotW = (width - pad * 2 - gap) / 2f
            val leftRect = RectF(pad, contentTop, pad + slotW, contentBottom)
            val rightRect = RectF(pad + slotW + gap, contentTop, width - pad, contentBottom)
            drawPhotoSlotOnCanvas(canvas, leftRect, beforeBmp, beforeLabel, isAfter = false, slotBgPaint)
            drawPhotoSlotOnCanvas(
                canvas,
                rightRect,
                afterBmp,
                if (hasAnyAfter) afterLabel else currentLabel,
                isAfter = true,
                slotBgPaint
            )
        } else {
            val slotH = (contentBottom - contentTop - gap) / 2f
            val topRect = RectF(pad, contentTop, width - pad, contentTop + slotH)
            val bottomRect = RectF(pad, contentTop + slotH + gap, width - pad, contentBottom)
            drawPhotoSlotOnCanvas(canvas, topRect, beforeBmp, beforeLabel, isAfter = false, slotBgPaint)
            drawPhotoSlotOnCanvas(
                canvas,
                bottomRect,
                afterBmp,
                if (hasAnyAfter) afterLabel else currentLabel,
                isAfter = true,
                slotBgPaint
            )
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF181614.toInt()
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        // Chừa chỗ cho con dấu tròn bên phải (đường kính 68 + khoảng hở 16).
        val titleMaxWidth = width - pad * 2f - 68f - 16f
        val clippedTitle = ellipsizeToWidth(task.title, titleMaxWidth) { titlePaint.measureText(it) }
        canvas.drawText(clippedTitle, pad, height - 58f, titlePaint)

        val badgeCx = width - pad - 34f
        val badgeCy = height - 74f
        canvas.drawCircle(badgeCx, badgeCy, 34f, sealPaint)
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFDF9.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 7f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val tickPath = Path().apply {
            moveTo(badgeCx - 14f, badgeCy + 1f)
            lineTo(badgeCx - 3f, badgeCy + 12f)
            lineTo(badgeCx + 15f, badgeCy - 10f)
        }
        canvas.drawPath(tickPath, tickPaint)

        return poster
    } catch (t: Throwable) {
        if (!poster.isRecycled) {
            poster.recycle()
        }
        throw t
    } finally {
        if (afterBmp != null && afterBmp !== beforeBmp && !afterBmp.isRecycled) {
            afterBmp.recycle()
        }
        if (beforeBmp != null && !beforeBmp.isRecycled) {
            beforeBmp.recycle()
        }
    }
}

private fun drawPhotoSlotOnCanvas(
    canvas: Canvas,
    rect: RectF,
    bmp: Bitmap?,
    tag: String,
    isAfter: Boolean,
    bgPaint: Paint
) {
    val clipPath = Path().apply {
        addRoundRect(rect, 46f, 46f, Path.Direction.CW)
    }
    canvas.save()
    canvas.clipPath(clipPath)
    canvas.drawRect(rect, bgPaint)

    if (bmp != null) {
        val scale = max(rect.width() / bmp.width.toFloat(), rect.height() / bmp.height.toFloat())
        val dw = bmp.width * scale
        val dh = bmp.height * scale
        val left = rect.centerX() - dw / 2f
        val top = rect.centerY() - dh / 2f
        val dst = RectF(left, top, left + dw, top + dh)
        canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), dst, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    val tagTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFDF9.toInt()
        textSize = 28f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val textW = tagTextPaint.measureText(tag)
    val pillRect = RectF(
        rect.left + 22f,
        rect.top + 22f,
        rect.left + 22f + textW + 44f,
        rect.top + 80f
    )
    val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isAfter) 0xFFCC321B.toInt() else 0xCC181614.toInt()
    }
    canvas.drawRoundRect(pillRect, 29f, 29f, pillPaint)
    canvas.drawText(tag, pillRect.left + 22f, pillRect.centerY() + 10f, tagTextPaint)
    canvas.restore()
}

private fun decodeSampledFile(path: String?, maxDim: Int): Bitmap? {
    val f = FileUtils.toLocalFile(path) ?: return null
    if (!f.exists()) return null

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
        sample *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.RGB_565
    }
    return try {
        BitmapFactory.decodeFile(f.absolutePath, decodeOpts)
    } catch (_: OutOfMemoryError) {
        decodeOpts.inSampleSize = sample * 2
        try {
            BitmapFactory.decodeFile(f.absolutePath, decodeOpts)
        } catch (_: OutOfMemoryError) {
            null
        }
    }
}

/**
 * Cắt [text] cho vừa [maxWidthPx] theo bề rộng đo thật, thêm "…" khi phải cắt.
 * Thuần JVM: [measureWidth] do người gọi cung cấp (vd. `Paint.measureText`) nên dễ test.
 */
internal fun ellipsizeToWidth(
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
    // Không cắt giữa cặp surrogate (emoji).
    if (end in 1 until text.length && Character.isHighSurrogate(text[end - 1])) end--
    return text.substring(0, end).trimEnd() + ellipsis
}

internal fun saveBitmapToGallery(context: Context, bitmap: Bitmap, fileName: String): Boolean {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SnapTask")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val uri = runCatching { resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) }
        .getOrNull() ?: return false

    val written = runCatching {
        val out = resolver.openOutputStream(uri)
        if (out == null) {
            false
        } else {
            out.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }.getOrDefault(false)

    if (!written) {
        // Xoá bản ghi dở dang để Thư viện không còn mục ảnh rỗng/lỗi.
        runCatching { resolver.delete(uri, null, null) }
        return false
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val doneValues = ContentValues().apply {
            put(MediaStore.Images.Media.IS_PENDING, 0)
        }
        val updated = runCatching { resolver.update(uri, doneValues, null, null) }.getOrDefault(0)
        if (updated <= 0) {
            runCatching { resolver.delete(uri, null, null) }
            return false
        }
    }
    return true
}
