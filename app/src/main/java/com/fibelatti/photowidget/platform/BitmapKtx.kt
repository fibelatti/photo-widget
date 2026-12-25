package com.fibelatti.photowidget.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import androidx.annotation.ColorInt
import androidx.annotation.FloatRange
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.graphics.toRect
import androidx.core.graphics.toRectF
import com.fibelatti.photowidget.di.PhotoWidgetEntryPoint
import com.fibelatti.photowidget.di.entryPoint
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetColors
import com.fibelatti.photowidget.model.PhotoWidgetCustomAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetShapeBuilder
import com.fibelatti.photowidget.model.photoAspectRatio
import kotlin.math.min
import kotlin.math.roundToInt
import timber.log.Timber

/**
 * Returns a copy scaled down so its largest side is at most [maxDimension] px, preserving aspect
 * ratio. Returns the receiver unchanged when it already fits.
 */
fun Bitmap.scaledToMaxDimension(maxDimension: Int): Bitmap {
    val largestSide: Int = maxOf(width, height)
    if (largestSide <= maxDimension) return this
    val scale: Float = maxDimension.toFloat() / largestSide
    return scale(
        width = (width * scale).roundToInt().coerceAtLeast(1),
        height = (height * scale).roundToInt().coerceAtLeast(1),
    )
}

/**
 * Returns a copy cropped to the aspect ratio, with its corners rounded by [radius] px.
 *
 * [maxDimension] caps the largest side of the result, the photo is scaled down as it is cropped.
 * [radius] is relative to a result of that size, and is reduced proportionally when the photo is
 * too small to reach it, so the corners look the same once displayed.
 */
fun Bitmap.withRoundedCorners(
    radius: Float,
    aspectRatio: PhotoWidgetAspectRatio = PhotoWidgetAspectRatio.ROUNDED_SQUARE,
    customAspectRatio: PhotoWidgetCustomAspectRatio = PhotoWidgetCustomAspectRatio.DEFAULT,
    colors: PhotoWidgetColors = PhotoWidgetColors(),
    @ColorInt borderColor: Int? = null,
    @FloatRange(from = 0.0) borderPercent: Float = .0F,
    maxDimension: Int? = null,
): Bitmap = withTransformation(
    aspectRatio = aspectRatio,
    customAspectRatio = customAspectRatio,
    colors = colors,
    borderColor = borderColor,
    borderPercent = borderPercent,
    maxDimension = maxDimension,
) { canvas: Canvas, rect: Rect, paint: Paint ->
    val outputRadius: Float = if (maxDimension != null) {
        radius * maxOf(rect.width(), rect.height()) / maxDimension
    } else {
        radius
    }
    canvas.drawRoundRect(rect.toRectF(), outputRadius, outputRadius, paint)
}

/**
 * Returns a square copy cropped to the given shape.
 *
 * [maxDimension] caps the side of the result.
 */
fun Bitmap.withPolygonalShape(
    context: Context,
    shapeId: String,
    shapeRotation: Int,
    colors: PhotoWidgetColors = PhotoWidgetColors(),
    @ColorInt borderColor: Int? = null,
    @FloatRange(from = 0.0) borderPercent: Float = .0F,
    maxDimension: Int? = null,
): Bitmap = withTransformation(
    aspectRatio = PhotoWidgetAspectRatio.SQUARE,
    customAspectRatio = PhotoWidgetCustomAspectRatio.DEFAULT,
    colors = colors,
    borderColor = borderColor,
    borderPercent = borderPercent,
    maxDimension = maxDimension,
) { canvas: Canvas, rect: Rect, paint: Paint ->
    try {
        val path: Path = PhotoWidgetShapeBuilder.getShapePath(
            shapeId = shapeId,
            size = min(rect.height(), rect.width()).toFloat(),
            shapeRotation = shapeRotation,
        )

        canvas.drawPath(path, paint)
    } catch (cause: Exception) {
        val wrapped = RuntimeException(
            buildString {
                append("Unable to create shape with `withPolygonalShape`! (")
                append("shapeId=$shapeId,")
                append("shapeRotation=$shapeRotation,")
                append("bitmap=[$width;$height],")
                append("rect=[${rect.width()};${rect.height()}]")
                append(")")
            },
            cause,
        )

        entryPoint<PhotoWidgetEntryPoint>(context)
            .exceptionReporter()
            .collectReport(throwable = wrapped)

        throw wrapped
    }
}

private inline fun Bitmap.withTransformation(
    aspectRatio: PhotoWidgetAspectRatio,
    customAspectRatio: PhotoWidgetCustomAspectRatio,
    colors: PhotoWidgetColors,
    @ColorInt borderColor: Int?,
    @FloatRange(from = 0.0) borderPercent: Float,
    maxDimension: Int?,
    body: (Canvas, Rect, Paint) -> Unit,
): Bitmap {
    val source: Rect = sourceRect(aspectRatio = aspectRatio, customAspectRatio = customAspectRatio)
    val outputScale: Float = if (maxDimension != null) {
        (maxDimension.toFloat() / maxOf(source.width(), source.height())).coerceAtMost(1f)
    } else {
        1f
    }
    val destination = Rect(
        /* left = */ 0,
        /* top = */ 0,
        /* right = */ source.width().scaledBy(outputScale).coerceForAspectRatio(aspectRatio),
        /* bottom = */ source.height().scaledBy(outputScale).coerceForAspectRatio(aspectRatio),
    )

    val output: Bitmap = createBitmap(destination.width(), destination.height())
    val canvas: Canvas = Canvas(output).apply {
        drawColor(Color.TRANSPARENT)
    }
    val basePaint: Paint = Paint().apply {
        isAntiAlias = true
        alpha = (colors.opacity * 255 / 100).toInt()
    }

    body(canvas, destination, basePaint)

    val bitmapPaint: Paint = Paint(basePaint).apply {
        isFilterBitmap = true
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)

        val brightness = colors.brightness * 255 / 100
        val brightnessMatrix = floatArrayOf(
            1f, 0f, 0f, 0f, brightness,
            0f, 1f, 0f, 0f, brightness,
            0f, 0f, 1f, 0f, brightness,
            0f, 0f, 0f, 1f, 0f,
        )

        val colorMatrix = ColorMatrix().apply {
            setSaturation(colors.saturation / 100)
            postConcat(ColorMatrix(brightnessMatrix))
        }
        val colorFilter = ColorMatrixColorFilter(colorMatrix)

        setColorFilter(colorFilter)
    }

    drawDownscaled(canvas = canvas, source = source, destination = destination, paint = bitmapPaint)

    if (borderColor != null && borderPercent > 0) {
        val strokePaint = Paint(basePaint).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            style = Paint.Style.STROKE
            color = borderColor
            strokeWidth = min(output.width, output.height) * borderPercent
        }
        body(canvas, destination, strokePaint)
    }

    return output
}

private fun Int.scaledBy(scale: Float): Int = (this * scale).roundToInt().coerceAtLeast(1)

/**
 * Draws [source] into [destination], halving the receiver bitmap until less than a 2x reduction
 * is left.
 *
 * Bilinear filtering reads only the 4 pixels closest to each output pixel, so reducing a photo
 * further than that in a single step skips pixels and leaves jagged edges.
 */
private fun Bitmap.drawDownscaled(canvas: Canvas, source: Rect, destination: Rect, paint: Paint) {
    var bitmap: Bitmap = this
    var bitmapSource: Rect = source

    while (bitmapSource.width() >= destination.width() * 2 && bitmapSource.height() >= destination.height() * 2) {
        val halved: Bitmap = createBitmap(bitmapSource.width() / 2, bitmapSource.height() / 2)
        val halvedRect = Rect(0, 0, halved.width, halved.height)

        Canvas(halved).drawBitmap(bitmap, bitmapSource, halvedRect, Paint(Paint.FILTER_BITMAP_FLAG))

        bitmap = halved
        bitmapSource = halvedRect
    }

    canvas.drawBitmap(bitmap, bitmapSource, destination, paint)
}

private fun Bitmap.sourceRect(
    aspectRatio: PhotoWidgetAspectRatio,
    customAspectRatio: PhotoWidgetCustomAspectRatio,
): Rect {
    Timber.d(
        "Calculating source rect for bitmap %s",
        mapOf(
            "width" to width,
            "height" to height,
            "aspectRatio" to aspectRatio,
            "customAspectRatio" to customAspectRatio,
        ),
    )

    return createCenteredRectWithAspectRatio(
        bitmapWidth = width.toFloat(),
        bitmapHeight = height.toFloat(),
        aspectRatio = aspectRatio.photoAspectRatio(customAspectRatio = customAspectRatio)
            ?: (width / height.toFloat()),
    ).toRect().also { Timber.d("Output rect: $it") }
}

/**
 * Creates a centered rectangle with the specified aspect ratio inside a bitmap
 *
 * @param bitmapWidth Width of the bitmap
 * @param bitmapHeight Height of the bitmap
 * @param aspectRatio Width/height ratio the created rect should maintain
 * @return A RectF centered in the bitmap with the specified aspect ratio
 */
private fun createCenteredRectWithAspectRatio(
    bitmapWidth: Float,
    bitmapHeight: Float,
    aspectRatio: Float,
): RectF {
    val bitmapAspectRatio = bitmapWidth / bitmapHeight

    val rectWidth: Float
    val rectHeight: Float

    // Determine if we should fit by width or height
    if (aspectRatio > bitmapAspectRatio) {
        // Width constrained
        rectWidth = bitmapWidth
        rectHeight = rectWidth / aspectRatio
    } else {
        // Height constrained
        rectHeight = bitmapHeight
        rectWidth = rectHeight * aspectRatio
    }

    // Calculate top-left position to center the rect
    val left = (bitmapWidth - rectWidth) / 2
    val top = (bitmapHeight - rectHeight) / 2

    return RectF(left, top, left + rectWidth, top + rectHeight)
}

/**
 * This function establishes a safe dimension for the shapes library.
 *
 * Certain shapes can throw an exception when trying to draw something larger than this.
 */
private fun Int.coerceForAspectRatio(aspectRatio: PhotoWidgetAspectRatio): Int {
    return if (aspectRatio != PhotoWidgetAspectRatio.SQUARE) this else coerceAtMost(500)
}
