package com.fibelatti.photowidget.screensaver

import android.animation.ValueAnimator
import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.fibelatti.photowidget.R
import com.fibelatti.photowidget.model.ScreenSaverClock
import com.fibelatti.photowidget.model.getPhotoPath
import com.fibelatti.photowidget.model.getPhotoVersion
import com.fibelatti.photowidget.ui.AsyncPhotoViewer
import com.fibelatti.ui.component.LoadingIndicator
import com.fibelatti.ui.preview.PreviewAll
import com.fibelatti.ui.theme.ExtendedTheme
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.delay

private const val CROSSFADE_DURATION: Int = 1_000

/**
 * How much larger than its resting size a photo gets while panning. Small enough that the motion
 * is barely noticeable, while still moving every pixel over time to prevent burn-in.
 */
private const val KEN_BURNS_MAX_SCALE: Float = 1.2f

/**
 * How long each Ken Burns motion of a GIF lasts. A GIF stays on screen for as long as the screen
 * saver is on, so its motions are chained instead of tied to a photo.
 */
private const val GIF_KEN_BURNS_DURATION: Int = 30_000

@Composable
fun ScreenSaverScreen(
    state: ScreenSaverState,
    modifier: Modifier = Modifier,
) {
    val backgroundColor: Color by animateColorAsState(
        targetValue = if (state is ScreenSaverState.Content) Color(state.backgroundColor) else Color.Black,
        animationSpec = tween(durationMillis = CROSSFADE_DURATION),
        label = "ScreenSaverBackground",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(color = backgroundColor),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            targetState = state,
            animationSpec = tween(durationMillis = CROSSFADE_DURATION),
            label = "ScreenSaverCrossfade",
        ) { current: ScreenSaverState ->
            when (current) {
                is ScreenSaverState.Loading -> LoadingIndicator()

                is ScreenSaverState.NoWidget -> {
                    ScreenSaverMessage(text = stringResource(R.string.screen_saver_no_widget))
                }

                is ScreenSaverState.WidgetUnavailable -> {
                    ScreenSaverMessage(text = stringResource(R.string.screen_saver_widget_unavailable))
                }

                is ScreenSaverState.Photo -> {
                    AsyncPhotoViewer(
                        data = current.photo.getPhotoPath(viewOriginalPhoto = current.viewOriginalPhoto),
                        version = current.photo.getPhotoVersion(viewOriginalPhoto = current.viewOriginalPhoto),
                        isLoading = false,
                        contentScale = ContentScale.Inside,
                        modifier = Modifier
                            .fillMaxSize()
                            .kenBurns(
                                key = current,
                                durationMillis = current.displayDurationMillis + CROSSFADE_DURATION,
                            ),
                        constraintMode = AsyncPhotoViewer.BitmapSizeConstraintMode.UNCONSTRAINED,
                    )
                }

                is ScreenSaverState.Gif -> {
                    GifPlayer(
                        frames = current.frames,
                        frameIntervalMillis = current.frameIntervalMillis,
                        modifier = Modifier
                            .fillMaxSize()
                            .continuousKenBurns(key = current, segmentDurationMillis = GIF_KEN_BURNS_DURATION),
                    )
                }
            }
        }

        val clock: ScreenSaverClock? = (state as? ScreenSaverState.Content)?.clock
        if (state is ScreenSaverState.Content && clock != null) {
            val clockColor: Color by animateColorAsState(
                targetValue = Color(state.clockColor),
                animationSpec = tween(durationMillis = CROSSFADE_DURATION),
                label = "ScreenSaverClockColor",
            )

            ScreenSaverClockText(
                clock = clock,
                color = clockColor,
                modifier = Modifier.safeDrawingPadding(),
                preventBurnIn = true,
            )
        }
    }
}

/**
 * Slowly zooms and pans the content across [durationMillis], from one random framing to another.
 * Each [key] starts a new motion.
 *
 * Skipped while animations are disabled at the OS level (developer options / battery-saver /
 * accessibility), where the motion would complete instantly and the content would jump straight to
 * its final framing.
 */
@Composable
private fun Modifier.kenBurns(key: Any, durationMillis: Long): Modifier {
    val animatorsEnabled: Boolean = remember(key) { ValueAnimator.areAnimatorsEnabled() }
    if (!animatorsEnabled) return this

    val motion: KenBurnsMotion = remember(key) { KenBurnsMotion.random() }
    val progress: Animatable<Float, *> = remember(key) { Animatable(initialValue = 0f) }

    LaunchedEffect(key) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMillis.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                easing = LinearEasing,
            ),
        )
    }

    return kenBurnsLayer(motion = { motion }, fraction = { progress.value })
}

/**
 * Like [kenBurns], but never settles. Each motion lasts [segmentDurationMillis] and starts from
 * the framing where the previous one ended, so the content keeps moving without jumps.
 */
@Composable
private fun Modifier.continuousKenBurns(key: Any, segmentDurationMillis: Int): Modifier {
    val animatorsEnabled: Boolean = remember(key) { ValueAnimator.areAnimatorsEnabled() }
    if (!animatorsEnabled) return this

    var motion: KenBurnsMotion by remember(key) { mutableStateOf(KenBurnsMotion.random()) }
    val progress: Animatable<Float, *> = remember(key) { Animatable(initialValue = 0f) }

    LaunchedEffect(key) {
        while (true) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = segmentDurationMillis, easing = LinearEasing),
            )
            motion = motion.next()
            progress.snapTo(targetValue = 0f)
        }
    }

    return kenBurnsLayer(motion = { motion }, fraction = { progress.value })
}

/**
 * Frames the content at [fraction] of [motion]. Both are read while drawing, so the motion doesn't
 * cause recompositions.
 */
private fun Modifier.kenBurnsLayer(motion: () -> KenBurnsMotion, fraction: () -> Float): Modifier {
    return graphicsLayer {
        val currentMotion: KenBurnsMotion = motion()
        val currentFraction: Float = fraction()
        val scale: Float = lerp(currentMotion.startScale, currentMotion.endScale, currentFraction)
        // The content can move as far as it grew on each side, so its edges never come into view
        val maxShift: Float = (scale - 1f) / 2

        scaleX = scale
        scaleY = scale
        translationX = lerp(currentMotion.startFocusX, currentMotion.endFocusX, currentFraction) *
            maxShift * size.width
        translationY = lerp(currentMotion.startFocusY, currentMotion.endFocusY, currentFraction) *
            maxShift * size.height
    }
}

/**
 * The framing at each end of a Ken Burns motion. Focus values range from -1 to 1, and say how far
 * towards each edge the content is shifted, relative to how much it grew.
 */
private class KenBurnsMotion(
    val startScale: Float,
    val endScale: Float,
    val startFocusX: Float,
    val startFocusY: Float,
    val endFocusX: Float,
    val endFocusY: Float,
) {

    /** Continues from where this motion ends, zooming the other way, towards a random point. */
    fun next(): KenBurnsMotion {
        return KenBurnsMotion(
            startScale = endScale,
            endScale = startScale,
            startFocusX = endFocusX,
            startFocusY = endFocusY,
            endFocusX = randomFocus(),
            endFocusY = randomFocus(),
        )
    }

    companion object {

        /** Zooms either in or out, between two random points. */
        fun random(): KenBurnsMotion {
            val zoomIn: Boolean = Random.nextBoolean()

            return KenBurnsMotion(
                startScale = if (zoomIn) 1f else KEN_BURNS_MAX_SCALE,
                endScale = if (zoomIn) KEN_BURNS_MAX_SCALE else 1f,
                startFocusX = randomFocus(),
                startFocusY = randomFocus(),
                endFocusX = randomFocus(),
                endFocusY = randomFocus(),
            )
        }

        private fun randomFocus(): Float = Random.nextFloat() * 2 - 1
    }
}

/**
 * Loops through [frames], showing each for [frameIntervalMillis]. The current frame is only read
 * while drawing, so advancing it doesn't cause recompositions.
 */
@Composable
private fun GifPlayer(
    frames: List<Bitmap>,
    frameIntervalMillis: Long,
    modifier: Modifier = Modifier,
) {
    var frameIndex: Int by remember(frames) { mutableIntStateOf(0) }
    val painter: GifFramePainter = remember(frames) {
        GifFramePainter(frames = frames.map(Bitmap::asImageBitmap), frameIndex = { frameIndex })
    }

    LaunchedEffect(frames, frameIntervalMillis) {
        while (true) {
            delay(timeMillis = frameIntervalMillis)
            frameIndex = (frameIndex + 1) % frames.size
        }
    }

    Image(
        painter = painter,
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
}

private class GifFramePainter(
    private val frames: List<ImageBitmap>,
    private val frameIndex: () -> Int,
) : Painter() {

    override val intrinsicSize: Size = frames.first().run { Size(width.toFloat(), height.toFloat()) }

    override fun DrawScope.onDraw() {
        drawImage(
            image = frames[frameIndex()],
            dstSize = IntSize(width = size.width.roundToInt(), height = size.height.roundToInt()),
        )
    }
}

@Composable
private fun ScreenSaverMessage(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(all = 32.dp),
            color = Color.White,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
@PreviewAll
private fun ScreenSaverScreenNoWidgetPreview() {
    ExtendedTheme(darkTheme = true) {
        ScreenSaverScreen(state = ScreenSaverState.NoWidget)
    }
}

@Composable
@PreviewAll
private fun ScreenSaverScreenWidgetUnavailablePreview() {
    ExtendedTheme(darkTheme = true) {
        ScreenSaverScreen(state = ScreenSaverState.WidgetUnavailable)
    }
}
