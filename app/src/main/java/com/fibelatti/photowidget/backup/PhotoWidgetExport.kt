package com.fibelatti.photowidget.backup

import com.fibelatti.photowidget.model.LocalPhoto
import com.fibelatti.photowidget.model.MatchPhotoColorType
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetBorder
import com.fibelatti.photowidget.model.PhotoWidgetColors
import com.fibelatti.photowidget.model.PhotoWidgetCustomAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetShapeRotation
import com.fibelatti.photowidget.model.PhotoWidgetSource
import com.fibelatti.photowidget.model.PhotoWidgetTapActions
import com.fibelatti.photowidget.model.PhotoWidgetText
import com.fibelatti.photowidget.model.PhotoWidgetTextColor
import com.fibelatti.photowidget.model.PhotoWidgetTextFont
import com.fibelatti.photowidget.model.PhotoWidgetTextPosition
import com.fibelatti.photowidget.model.coerceTapActions
import com.fibelatti.photowidget.model.coerceText
import com.fibelatti.photowidget.platform.enumValueOfOrNull
import kotlinx.serialization.Serializable

@Serializable
data class PhotoWidgetExport(
    val id: Int,
    val source: String?,
    val aspectRatio: String,
    val customAspectRatio: String? = null,
    val shapeId: String,
    val shapeRotation: Int? = null,
    val cornerRadius: Int,
    val border: String,
    val borderHex: String?,
    val borderWidth: Int?,
    val borderType: String?,
    val opacity: Float,
    val saturation: Float,
    val brightness: Float,
    val horizontalOffset: Int,
    val verticalOffset: Int,
    val padding: Int,
    val text: String?,
    val textValue: String?,
    val textSize: Int?,
    val textPosition: String? = null,
    val textVerticalOffset: Int?,
    val textHasShadow: Boolean?,
    val textFontFamily: String? = null,
    val textCustomFont: String? = null,
    val textColor: String? = null,
    val textColorValue: String? = null,
    val gifInterval: Long?,
)

/**
 * [customFontPath] resolves the path of the exported custom font from its file name.
 */
fun PhotoWidgetExport.toPhotoWidget(
    photos: List<LocalPhoto>,
    customFontPath: (fileName: String) -> String,
): PhotoWidget {
    val source: PhotoWidgetSource = enumValueOfOrNull<PhotoWidgetSource>(source) ?: PhotoWidgetSource.PHOTOS

    val photoWidgetBorder: PhotoWidgetBorder = when (
        val widgetBorder = PhotoWidgetBorder.fromSerializedName(border)
    ) {
        is PhotoWidgetBorder.None -> widgetBorder

        is PhotoWidgetBorder.Color -> {
            PhotoWidgetBorder.Color(
                colorHex = borderHex ?: "ffffff",
                width = borderWidth ?: PhotoWidgetBorder.DEFAULT_WIDTH,
            )
        }

        is PhotoWidgetBorder.Dynamic -> {
            PhotoWidgetBorder.Dynamic(
                width = borderWidth ?: PhotoWidgetBorder.DEFAULT_WIDTH,
            )
        }

        is PhotoWidgetBorder.MatchPhoto -> {
            PhotoWidgetBorder.MatchPhoto(
                width = borderWidth ?: PhotoWidgetBorder.DEFAULT_WIDTH,
                type = enumValueOfOrNull<MatchPhotoColorType>(borderType)
                    ?: MatchPhotoColorType.DOMINANT,
            )
        }
    }

    val photoWidgetTextFont: PhotoWidgetTextFont = when {
        textCustomFont != null -> PhotoWidgetTextFont.Custom(
            fileName = textCustomFont,
            path = customFontPath(textCustomFont),
        )

        textFontFamily != null -> PhotoWidgetTextFont.GoogleFont(family = textFontFamily)

        else -> PhotoWidgetTextFont.Default
    }
    val photoWidgetTextColor: PhotoWidgetTextColor = PhotoWidgetTextColor.fromSerialized(
        serializedName = textColor,
        serializedValue = textColorValue,
    )

    val photoWidgetText: PhotoWidgetText = when (
        val widgetText = PhotoWidgetText.fromSerializedName(text)
    ) {
        is PhotoWidgetText.None -> widgetText

        is PhotoWidgetText.Label -> {
            PhotoWidgetText.Label(
                value = textValue ?: widgetText.value,
                size = textSize ?: widgetText.size,
                position = enumValueOfOrNull<PhotoWidgetTextPosition>(textPosition) ?: widgetText.position,
                verticalOffset = textVerticalOffset ?: widgetText.verticalOffset,
                hasShadow = textHasShadow ?: widgetText.hasShadow,
                font = photoWidgetTextFont,
                color = photoWidgetTextColor,
            )
        }

        is PhotoWidgetText.FileName -> {
            PhotoWidgetText.FileName(
                size = textSize ?: widgetText.size,
                position = enumValueOfOrNull<PhotoWidgetTextPosition>(textPosition) ?: widgetText.position,
                verticalOffset = textVerticalOffset ?: widgetText.verticalOffset,
                hasShadow = textHasShadow ?: widgetText.hasShadow,
                font = photoWidgetTextFont,
                color = photoWidgetTextColor,
            )
        }
    }.coerceText(source = source)

    return PhotoWidget(
        source = source,
        photos = photos,
        tapActions = PhotoWidgetTapActions().coerceTapActions(source = source),
        aspectRatio = enumValueOfOrNull<PhotoWidgetAspectRatio>(aspectRatio) ?: PhotoWidgetAspectRatio.SQUARE,
        customAspectRatio = PhotoWidgetCustomAspectRatio.parse(customAspectRatio)
            ?: PhotoWidgetCustomAspectRatio.DEFAULT,
        shapeId = shapeId,
        shapeRotation = PhotoWidgetShapeRotation.sanitize(shapeRotation ?: PhotoWidgetShapeRotation.DEFAULT),
        cornerRadius = cornerRadius,
        border = photoWidgetBorder,
        colors = PhotoWidgetColors(
            opacity = opacity,
            saturation = saturation,
            brightness = brightness,
        ),
        horizontalOffset = horizontalOffset,
        verticalOffset = verticalOffset,
        padding = padding,
        text = photoWidgetText,
        gifInterval = gifInterval ?: 0,
    )
}

fun PhotoWidget.toPhotoWidgetExport(id: Int): PhotoWidgetExport {
    var borderHex: String? = null
    var borderWidth: Int? = null
    var borderType: String? = null

    var textValue: String? = null
    var textSize: Int? = null
    var textPosition: String? = null
    var textVerticalOffset: Int? = null
    var textHasShadow: Boolean? = null
    var textFontFamily: String? = null
    var textCustomFont: String? = null
    var textColor: String? = null
    var textColorValue: String? = null

    when (border) {
        // Nothing else to export
        is PhotoWidgetBorder.None -> Unit

        is PhotoWidgetBorder.Color -> {
            borderHex = border.colorHex
            borderWidth = border.width
        }

        is PhotoWidgetBorder.Dynamic -> {
            borderWidth = border.width
        }

        is PhotoWidgetBorder.MatchPhoto -> {
            borderWidth = border.width
            borderType = border.type.name
        }
    }

    when (text) {
        // Nothing else to export
        is PhotoWidgetText.None -> Unit

        is PhotoWidgetText.Label, is PhotoWidgetText.FileName -> {
            textValue = (text as? PhotoWidgetText.Label)?.value
            textSize = text.size
            textPosition = text.position.name
            textVerticalOffset = text.verticalOffset
            textHasShadow = text.hasShadow
            textFontFamily = (text.font as? PhotoWidgetTextFont.GoogleFont)?.family
            textCustomFont = (text.font as? PhotoWidgetTextFont.Custom)?.fileName
            textColor = text.color.serializedName
            textColorValue = text.color.serializedValue
        }
    }

    return PhotoWidgetExport(
        id = id,
        source = source.name,
        aspectRatio = aspectRatio.name,
        customAspectRatio = customAspectRatio.formatted,
        shapeId = shapeId,
        shapeRotation = shapeRotation,
        cornerRadius = cornerRadius,
        border = border.serializedName,
        borderHex = borderHex,
        borderWidth = borderWidth,
        borderType = borderType,
        opacity = colors.opacity,
        saturation = colors.saturation,
        brightness = colors.brightness,
        horizontalOffset = horizontalOffset,
        verticalOffset = verticalOffset,
        padding = padding,
        text = text.serializedName,
        textValue = textValue,
        textSize = textSize,
        textPosition = textPosition,
        textVerticalOffset = textVerticalOffset,
        textHasShadow = textHasShadow,
        textFontFamily = textFontFamily,
        textCustomFont = textCustomFont,
        textColor = textColor,
        textColorValue = textColorValue,
        gifInterval = gifInterval,
    )
}
