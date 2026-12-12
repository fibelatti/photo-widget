package com.fibelatti.photowidget.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * How the widget is shown by the screen saver.
 *
 * [viewOriginalPhoto] and [background] are `null` until the user sets them explicitly, allowing
 * each setting to follow the analogous settings from the full screen viewer.
 *
 * @see PhotoWidget.screenSaverViewOriginalPhoto
 * @see PhotoWidget.screenSaverBackground
 */
@Parcelize
data class PhotoWidgetScreenSaver(
    val viewOriginalPhoto: Boolean? = null,
    val background: ScreenSaverBackground? = null,
    val clock: ScreenSaverClock = ScreenSaverClock(),
) : Parcelable

sealed interface ScreenSaverBackground : Parcelable {

    val serializedName: String

    /** The dominant color of each photo. */
    @Parcelize
    data object MatchPhoto : ScreenSaverBackground {

        override val serializedName: String
            get() = SERIALIZED_NAME_MATCH_PHOTO
    }

    @Parcelize
    data class Color(val colorHex: String) : ScreenSaverBackground {

        override val serializedName: String
            get() = SERIALIZED_NAME_COLOR
    }

    companion object {

        const val SERIALIZED_NAME_MATCH_PHOTO: String = "MATCH_PHOTO"
        const val SERIALIZED_NAME_COLOR: String = "COLOR"
    }
}

@Parcelize
data class ScreenSaverClock(
    val enabled: Boolean = false,
    val size: Int = DEFAULT_SIZE,
    val font: PhotoWidgetTextFont = PhotoWidgetTextFont.Default,
    val color: PhotoWidgetTextColor = PhotoWidgetTextColor.DEFAULT,
    val position: PhotoWidgetTextPosition = PhotoWidgetTextPosition.BOTTOM,
    val verticalOffset: Int = 0,
) : Parcelable {

    companion object {

        const val DEFAULT_SIZE: Int = 64

        /** In sp, larger than [PhotoWidgetText.SIZE_RANGE] since the clock is shown in full screen. */
        val SIZE_RANGE: IntRange = 24..96

        /** In dp, larger than [PhotoWidgetText.VERTICAL_OFFSET_RANGE] since the clock is shown in full screen. */
        val VERTICAL_OFFSET_RANGE: IntRange = -80..80
    }
}
