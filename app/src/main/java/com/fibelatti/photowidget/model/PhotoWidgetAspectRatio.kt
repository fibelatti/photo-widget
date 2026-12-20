package com.fibelatti.photowidget.model

import androidx.annotation.StringRes
import com.fibelatti.photowidget.R
import kotlin.math.roundToInt

enum class PhotoWidgetAspectRatio(
    val x: Float,
    val y: Float,
    @StringRes val label: Int,
    @StringRes val description: Int,
    val isConstrained: Boolean = true,
) {

    /**
     * A square aspect ratio that supports shapes, but not rounded corners.
     *
     * The enum name was kept unchanged when [ROUNDED_SQUARE] was introduced for backwards
     * compatibility since it is persisted to local storage.
     */
    SQUARE(
        x = 1f,
        y = 1f,
        label = R.string.photo_widget_aspect_ratio_shape,
        description = R.string.photo_widget_aspect_ratio_shape_description,
    ),

    /**
     * A square aspect ratio that supports rounded corners, but not shapes.
     */
    ROUNDED_SQUARE(
        x = 1f,
        y = 1f,
        label = R.string.photo_widget_aspect_ratio_square,
        description = R.string.photo_widget_aspect_ratio_square_description,
    ),
    TALL(
        x = 10f,
        y = 16f,
        label = R.string.photo_widget_aspect_ratio_tall,
        description = R.string.photo_widget_aspect_ratio_tall_description,
    ),
    WIDE(
        x = 16f,
        y = 10f,
        label = R.string.photo_widget_aspect_ratio_wide,
        description = R.string.photo_widget_aspect_ratio_wide_description,
    ),
    ORIGINAL(
        x = 4f,
        y = 5f,
        label = R.string.photo_widget_aspect_ratio_original,
        description = R.string.photo_widget_aspect_ratio_original_description,
        isConstrained = false,
    ),
    FILL_WIDGET(
        x = 4f,
        y = 3f,
        label = R.string.photo_widget_aspect_ratio_fill_widget,
        description = R.string.photo_widget_aspect_ratio_fill_widget_description,
        isConstrained = false,
    ),

    /**
     * An aspect ratio picked by the user, stored in [PhotoWidget.customAspectRatio]. [x] and [y]
     * only stand in for it where the actual value is not needed.
     */
    CUSTOM(
        x = 1f,
        y = 1f,
        label = R.string.photo_widget_aspect_ratio_custom,
        description = R.string.photo_widget_aspect_ratio_custom_description,
    ),
}

val PhotoWidgetAspectRatio.rawAspectRatio: Float
    get() = x / y

/**
 * The width over height of the photos shown by a widget with this aspect ratio, or null when each
 * photo keeps its own. [customAspectRatio] is the value of [PhotoWidget.customAspectRatio], used
 * by [PhotoWidgetAspectRatio.CUSTOM].
 */
fun PhotoWidgetAspectRatio.photoAspectRatio(customAspectRatio: PhotoWidgetCustomAspectRatio): Float? = when (this) {
    PhotoWidgetAspectRatio.ORIGINAL, PhotoWidgetAspectRatio.FILL_WIDGET -> null
    PhotoWidgetAspectRatio.CUSTOM -> customAspectRatio.width / customAspectRatio.height.toFloat()
    else -> rawAspectRatio
}

/**
 * The width and height of the crop window for this aspect ratio, in the whole numbers expected by
 * the crop library. [customAspectRatio] is the value of [PhotoWidget.customAspectRatio], used by
 * [PhotoWidgetAspectRatio.CUSTOM].
 */
fun PhotoWidgetAspectRatio.cropAspectRatio(
    customAspectRatio: PhotoWidgetCustomAspectRatio,
): Pair<Int, Int> = when (this) {
    PhotoWidgetAspectRatio.CUSTOM -> customAspectRatio.width to customAspectRatio.height
    else -> x.roundToInt() to y.roundToInt()
}
