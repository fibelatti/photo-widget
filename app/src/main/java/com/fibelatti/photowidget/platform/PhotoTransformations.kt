package com.fibelatti.photowidget.platform

import android.content.Context
import android.graphics.Bitmap
import coil3.size.Size
import coil3.size.pxOrElse
import coil3.transform.Transformation
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetBorder
import com.fibelatti.photowidget.model.PhotoWidgetColors
import com.fibelatti.photowidget.model.PhotoWidgetCustomAspectRatio
import com.fibelatti.photowidget.model.borderPercent
import com.fibelatti.photowidget.model.resolveColor

class PolygonalShapeTransformation(
    private val context: Context,
    private val shapeId: String,
    private val shapeRotation: Int,
    private val colors: PhotoWidgetColors,
    private val border: PhotoWidgetBorder,
) : Transformation() {

    override val cacheKey: String =
        "polygonal|$shapeId|$shapeRotation|$colors|$border"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        return input.withPolygonalShape(
            context = context,
            shapeId = shapeId,
            shapeRotation = shapeRotation,
            colors = colors,
            borderColor = border.resolveColor(context = context, colorPalette = { getColorPalette(input) }),
            borderPercent = border.borderPercent(),
            maxDimension = size.maxDimension(),
        )
    }

    override fun equals(other: Any?): Boolean = other is PolygonalShapeTransformation && cacheKey == other.cacheKey

    override fun hashCode(): Int = cacheKey.hashCode()
}

class RoundedCornersTransformation(
    private val context: Context,
    private val aspectRatio: PhotoWidgetAspectRatio,
    private val customAspectRatio: PhotoWidgetCustomAspectRatio,
    private val radius: Float,
    private val colors: PhotoWidgetColors,
    private val border: PhotoWidgetBorder,
) : Transformation() {

    override val cacheKey: String = "rounded|$aspectRatio|$customAspectRatio|$radius|$colors|$border"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        return input.withRoundedCorners(
            radius = radius,
            aspectRatio = aspectRatio,
            customAspectRatio = customAspectRatio,
            colors = colors,
            borderColor = border.resolveColor(context = context, colorPalette = { getColorPalette(input) }),
            borderPercent = border.borderPercent(),
            maxDimension = size.maxDimension(),
        )
    }

    override fun equals(other: Any?): Boolean = other is RoundedCornersTransformation && cacheKey == other.cacheKey

    override fun hashCode(): Int = cacheKey.hashCode()
}

/** The largest side of the requested size, or null when the photo was requested in its original size. */
private fun Size.maxDimension(): Int? = maxOf(width.pxOrElse { 0 }, height.pxOrElse { 0 }).takeIf { it > 0 }
