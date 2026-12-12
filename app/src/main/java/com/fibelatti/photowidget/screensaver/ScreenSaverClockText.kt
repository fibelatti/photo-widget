package com.fibelatti.photowidget.screensaver

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.fibelatti.photowidget.di.PhotoWidgetEntryPoint
import com.fibelatti.photowidget.di.entryPoint
import com.fibelatti.photowidget.model.PhotoWidgetTextColor
import com.fibelatti.photowidget.model.PhotoWidgetTextFont
import com.fibelatti.photowidget.model.PhotoWidgetTextPosition
import com.fibelatti.photowidget.model.ScreenSaverClock
import com.fibelatti.photowidget.model.verticalPadding
import com.fibelatti.photowidget.platform.ColorPalette
import com.fibelatti.photowidget.platform.TextFontLoader
import com.fibelatti.photowidget.platform.colorForType
import com.fibelatti.photowidget.platform.getDynamicAttributeColor
import com.fibelatti.photowidget.platform.produceColorPaletteState
import com.fibelatti.photowidget.ui.rememberSampleBitmap
import com.fibelatti.ui.component.AutoSizeText
import com.fibelatti.ui.preview.PreviewAll
import com.fibelatti.ui.theme.ExtendedTheme
import java.util.Date
import kotlin.random.Random
import kotlinx.coroutines.delay

/** Space between the clock and the edges of the screen, in dp. */
private const val EDGE_MARGIN: Int = 32

private const val MINUTE_MILLIS: Long = 60_000

/**
 * Furthest the clock moves from its defined position in each direction, in dp, to prevent burn-in.
 * Small enough value so it's not hugely noticeable by users.
 */
private const val BURN_IN_SHIFT: Int = 8

/**
 * The current time, laid out over the screen as configured in [clock].
 *
 * @param scale how much smaller than the screen this is drawn, so previews keep the proportions of
 * the screen saver.
 * @param preventBurnIn whether to move the clock slightly every minute, so it doesn't burn into
 * OLED screens. It moves as the time changes, which draws attention away from the shift.
 */
@Composable
fun ScreenSaverClockText(
    clock: ScreenSaverClock,
    color: Color,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    preventBurnIn: Boolean = false,
) {
    val time: String = rememberCurrentTime()
    val burnInShift: DpOffset = remember(time, preventBurnIn) {
        if (preventBurnIn) {
            DpOffset(
                x = Random.nextInt(-BURN_IN_SHIFT, BURN_IN_SHIFT + 1).dp,
                y = Random.nextInt(-BURN_IN_SHIFT, BURN_IN_SHIFT + 1).dp,
            )
        } else {
            DpOffset.Zero
        }
    }
    val fontFamily: FontFamily = rememberFontFamily(font = clock.font)
    val (topOffset: Int, bottomOffset: Int) = clock.position.verticalPadding(verticalOffset = clock.verticalOffset)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = when (clock.position) {
            PhotoWidgetTextPosition.TOP -> Alignment.TopCenter
            PhotoWidgetTextPosition.CENTER -> Alignment.Center
            PhotoWidgetTextPosition.BOTTOM -> Alignment.BottomCenter
        },
    ) {
        val topPadding: Int = topOffset + if (clock.position == PhotoWidgetTextPosition.TOP) {
            EDGE_MARGIN
        } else {
            0
        }

        val bottomPadding: Int = bottomOffset + if (clock.position == PhotoWidgetTextPosition.BOTTOM) EDGE_MARGIN else 0

        // The size is the largest the clock is drawn at, it shrinks to fit narrower screens
        AutoSizeText(
            text = time,
            modifier = Modifier
                .padding(
                    start = EDGE_MARGIN.dp * scale,
                    top = topPadding.dp * scale,
                    end = EDGE_MARGIN.dp * scale,
                    bottom = bottomPadding.dp * scale,
                )
                .offset(x = burnInShift.x, y = burnInShift.y),
            color = color,
            fontSize = (clock.size * scale).sp,
            minFontSize = (minOf(ScreenSaverClock.SIZE_RANGE.first, clock.size) * scale).sp,
            fontFamily = fontFamily,
            textAlign = TextAlign.Center,
            maxLines = 1,
            style = TextStyle(
                // Matches the shadow of the widget text, see PhotoWidgetText.textToBitmap
                shadow = Shadow(
                    color = Color("#B3000000".toColorInt()),
                    offset = Offset(1f, 0f),
                    blurRadius = 3f,
                ),
            ),
        )
    }
}

/**
 * The clock over the sample photo, on a frame shaped like the screen. The clock is scaled down along
 * with the frame, so it shows how much of the screen it takes.
 */
@Composable
fun ScreenSaverClockSample(
    clock: ScreenSaverClock,
    modifier: Modifier = Modifier,
) {
    val sampleBitmap: Bitmap = rememberSampleBitmap()
    val screenSize: DpSize = LocalWindowInfo.current.containerDpSize
    val colorPalette: ColorPalette? by produceColorPaletteState(bitmap = sampleBitmap)

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(ratio = screenSize.width / screenSize.height)
            .clip(MaterialTheme.shapes.medium)
            .background(color = Color.Black),
    ) {
        Image(
            bitmap = remember(sampleBitmap) { sampleBitmap.asImageBitmap() },
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
        )

        ScreenSaverClockText(
            clock = clock,
            color = Color(rememberSampleColor(color = clock.color, colorPalette = colorPalette)),
            scale = maxWidth / screenSize.width,
        )
    }
}

@Composable
private fun rememberSampleColor(color: PhotoWidgetTextColor, colorPalette: ColorPalette?): Int {
    val localContext: Context = LocalContext.current

    return remember(color, colorPalette, localContext) {
        when (color) {
            is PhotoWidgetTextColor.Colored -> "#${color.colorHex}".toColorInt()
            is PhotoWidgetTextColor.Dynamic -> localContext.getDynamicAttributeColor(color.type.colorAttr)
            is PhotoWidgetTextColor.Palette -> colorPalette?.colorForType(color.type) ?: android.graphics.Color.WHITE
        }
    }
}

/**
 * The current time in the system format, 12 or 24 hours, updated at the start of every minute.
 */
@Composable
private fun rememberCurrentTime(): String {
    val localContext: Context = LocalContext.current
    val time: String by produceState(initialValue = formatTime(context = localContext)) {
        while (true) {
            delay(timeMillis = MINUTE_MILLIS - System.currentTimeMillis() % MINUTE_MILLIS)
            value = formatTime(context = localContext)
        }
    }

    return time
}

private fun formatTime(context: Context): String = DateFormat.getTimeFormat(context).format(Date())

@Composable
private fun rememberFontFamily(font: PhotoWidgetTextFont): FontFamily {
    val localContext: Context = LocalContext.current
    val localInspectionMode: Boolean = LocalInspectionMode.current
    val textFontLoader: TextFontLoader? = remember {
        ifOrNull(!localInspectionMode) { entryPoint<PhotoWidgetEntryPoint>(localContext).textFontLoader() }
    }

    val typeface: Typeface? by produceState(initialValue = textFontLoader?.peekTypeface(font = font), font) {
        if (textFontLoader != null) {
            value = textFontLoader.getTypeface(font = font)
        }
    }

    return remember(typeface) { typeface?.let(::FontFamily) ?: FontFamily.Default }
}

// region Previews
@Composable
@PreviewAll
private fun ScreenSaverClockPreviewPreview() {
    ExtendedTheme {
        ScreenSaverClockSample(
            clock = ScreenSaverClock(enabled = true),
            modifier = Modifier
                .padding(16.dp)
                .width(200.dp),
        )
    }
}
// endregion Previews
