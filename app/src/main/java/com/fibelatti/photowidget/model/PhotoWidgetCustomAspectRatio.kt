package com.fibelatti.photowidget.model

import android.os.Parcelable
import androidx.compose.runtime.Immutable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

/**
 * The aspect ratio of a [PhotoWidgetAspectRatio.CUSTOM] widget, as the [width] and [height] picked
 * by the user.
 */
@Parcelize
@Immutable
@Serializable
data class PhotoWidgetCustomAspectRatio(
    val width: Int,
    val height: Int,
) : Parcelable {

    /**
     * Both the text shown to the user and the persisted value, which can be read back using [parse].
     *
     * There are no spaces around the colon because they would cause the sides to be displayed in
     * reverse order in right-to-left languages.
     */
    val formatted: String get() = "$width:$height"

    companion object {

        val SIDE_RANGE: IntRange = 1..21

        val DEFAULT: PhotoWidgetCustomAspectRatio = PhotoWidgetCustomAspectRatio(width = 1, height = 1)

        /**
         * Reads a [formatted] value, or returns null if [value] is not a valid aspect ratio.
         */
        fun parse(value: String?): PhotoWidgetCustomAspectRatio? {
            val sides: List<Int> = value?.split(":")?.map { it.toIntOrNull() ?: return null } ?: return null
            if (sides.size != 2 || sides.any { it !in SIDE_RANGE }) return null

            return PhotoWidgetCustomAspectRatio(width = sides[0], height = sides[1])
        }
    }
}
