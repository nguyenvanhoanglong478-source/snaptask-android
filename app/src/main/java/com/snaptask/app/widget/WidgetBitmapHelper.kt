package com.snaptask.app.widget

import com.snaptask.app.util.FileUtils
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import java.io.File

object WidgetBitmapHelper {

    const val DEFAULT_WIDGET_SIZE = 260
    const val MAX_WIDGET_SIZE = 280

    fun calculateSampleSize(outWidth: Int, outHeight: Int, maxSize: Int): Int {
        if (outWidth <= 0 || outHeight <= 0 || maxSize <= 0) return 1
        var sample = 1
        while (outWidth / sample > maxSize || outHeight / sample > maxSize) {
            sample *= 2
        }
        return sample
    }

    fun loadOptimizedBitmap(path: String?, maxSize: Int = DEFAULT_WIDGET_SIZE): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = FileUtils.toLocalFile(path) ?: return null
        if (!file.exists() || !file.isFile) return null
        val safeMax = maxSize.coerceIn(1, 512)

        return try {
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
            if (options.outWidth <= 0 || options.outHeight <= 0) return null

            options.inSampleSize = calculateSampleSize(options.outWidth, options.outHeight, safeMax)
            options.inJustDecodeBounds = false
            options.inPreferredConfig = Bitmap.Config.RGB_565

            BitmapFactory.decodeFile(file.absolutePath, options)
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Builds a compact 1:1 widget composite Bitmap capped at <= 280px in RGB_565 (~135-156 KB raw),
     * staying well below Android's 1 MB RemoteViews Binder IPC limit across all 3 widgets.
     */
    fun createWidgetCompositeBitmap(
        mainImageUri: String?,
        miniPipImageUri: String? = null,
        isCompleted: Boolean = false,
        outputSize: Int = DEFAULT_WIDGET_SIZE
    ): Bitmap? {
        val safeOutputSize = outputSize.coerceIn(1, MAX_WIDGET_SIZE)
        val mainSrc = loadOptimizedBitmap(mainImageUri, safeOutputSize) ?: return null
        if (mainSrc.isRecycled || mainSrc.width <= 0 || mainSrc.height <= 0) {
            if (!mainSrc.isRecycled) mainSrc.recycle()
            return null
        }

        var result: Bitmap? = null

        return try {
            val outBitmap = Bitmap.createBitmap(safeOutputSize, safeOutputSize, Bitmap.Config.RGB_565)
            result = outBitmap
            val canvas = Canvas(outBitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }

            val srcRect = calculateCenterCropRect(mainSrc.width, mainSrc.height, safeOutputSize, safeOutputSize)
            val dstRect = Rect(0, 0, safeOutputSize, safeOutputSize)
            canvas.drawBitmap(mainSrc, srcRect, dstRect, paint)

            if (isCompleted && !miniPipImageUri.isNullOrBlank()) {
                val pipSrc = loadOptimizedBitmap(miniPipImageUri, 120)
                if (pipSrc != null) {
                    try {
                        if (!pipSrc.isRecycled && pipSrc.width > 0 && pipSrc.height > 0) {
                            val pipSize = (safeOutputSize * 0.28f).toInt().coerceAtLeast(1)
                            val margin = safeOutputSize * 0.04f
                            val left = safeOutputSize - margin - pipSize
                            val top = margin
                            val right = left + pipSize
                            val bottom = top + pipSize
                            val pipRectF = RectF(left, top, right, bottom)
                            val cornerRadius = 18f

                            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = Color.BLACK
                                style = Paint.Style.FILL
                            }
                            canvas.drawRoundRect(pipRectF, cornerRadius, cornerRadius, shadowPaint)

                            val clipPath = Path().apply {
                                addRoundRect(pipRectF, cornerRadius, cornerRadius, Path.Direction.CW)
                            }
                            canvas.save()
                            canvas.clipPath(clipPath)

                            val pipSrcRect = calculateCenterCropRect(pipSrc.width, pipSrc.height, pipSize, pipSize)
                            val pipDstRect = Rect(left.toInt(), top.toInt(), right.toInt(), bottom.toInt())
                            canvas.drawBitmap(pipSrc, pipSrcRect, pipDstRect, paint)
                            canvas.restore()

                            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = Color.WHITE
                                style = Paint.Style.STROKE
                                strokeWidth = 4f
                            }
                            canvas.drawRoundRect(pipRectF, cornerRadius, cornerRadius, borderPaint)
                        }
                    } finally {
                        if (!pipSrc.isRecycled && pipSrc !== mainSrc) {
                            pipSrc.recycle()
                        }
                    }
                }
            }

            outBitmap
        } catch (_: Throwable) {
            if (result != null && result !== mainSrc && !result.isRecycled) {
                result.recycle()
            }
            // Never return an oversized raw bitmap to RemoteViews (prevents TransactionTooLargeException).
            null
        } finally {
            if (!mainSrc.isRecycled) {
                mainSrc.recycle()
            }
        }
    }

    private fun calculateCenterCropRect(srcW: Int, srcH: Int, dstW: Int, dstH: Int): Rect {
        if (srcW <= 0 || srcH <= 0 || dstW <= 0 || dstH <= 0) {
            return Rect(0, 0, srcW.coerceAtLeast(1), srcH.coerceAtLeast(1))
        }
        val srcAspect = srcW.toFloat() / srcH.toFloat()
        val dstAspect = dstW.toFloat() / dstH.toFloat()

        return if (srcAspect > dstAspect) {
            val cropW = (srcH * dstAspect).toInt().coerceIn(1, srcW)
            val left = (srcW - cropW) / 2
            Rect(left, 0, left + cropW, srcH)
        } else {
            val cropH = (srcW / dstAspect).toInt().coerceIn(1, srcH)
            val top = (srcH - cropH) / 2
            Rect(0, top, srcW, top + cropH)
        }
    }
}
