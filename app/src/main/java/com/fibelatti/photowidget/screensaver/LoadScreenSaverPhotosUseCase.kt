package com.fibelatti.photowidget.screensaver

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.core.graphics.toColorInt
import com.fibelatti.photowidget.model.GifFrames
import com.fibelatti.photowidget.model.LocalPhoto
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetCycleMode
import com.fibelatti.photowidget.model.PhotoWidgetLoadStage
import com.fibelatti.photowidget.model.PhotoWidgetSource
import com.fibelatti.photowidget.model.PhotoWidgetTextColor
import com.fibelatti.photowidget.model.ScreenSaverBackground
import com.fibelatti.photowidget.model.ScreenSaverClock
import com.fibelatti.photowidget.model.getPhotoPath
import com.fibelatti.photowidget.model.getPhotoVersion
import com.fibelatti.photowidget.model.repeatIntervalAsSeconds
import com.fibelatti.photowidget.model.resolve
import com.fibelatti.photowidget.model.screenSaverBackground
import com.fibelatti.photowidget.model.screenSaverViewOriginalPhoto
import com.fibelatti.photowidget.platform.ColorPalette
import com.fibelatti.photowidget.platform.PhotoDecoder
import com.fibelatti.photowidget.platform.getColorPalette
import com.fibelatti.photowidget.preferences.UserPreferencesStorage
import com.fibelatti.photowidget.widget.LoadPhotoWidgetUseCase
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import timber.log.Timber

/** Size used to decode photos for the sole purpose of extracting its colors. */
private const val PALETTE_MAX_DIMENSION: Int = 256

/**
 * The decoded frames of a GIF take up to the app's memory limit divided by this. Bitmap pixels are
 * allocated outside the Java heap, so the limit only scales the budget to the device.
 */
private const val GIF_FRAMES_MEMORY_DIVISOR: Int = 4

private const val BYTES_PER_PIXEL: Int = 4

/**
 * Loads the photos of the widget selected for the screen saver and emits them one at a time,
 * following the widget's interval and shuffle settings, together with the colors of the background
 * and the clock for each photo. See [PhotoWidgetScreenSaver] for how they are set.
 *
 * GIF widgets are emitted once instead, with all of their frames, which the screen saver plays.
 *
 * The photos are cycled in memory and the screen saver never changes which photo the widget shows
 * nor its display history.
 */
class LoadScreenSaverPhotosUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userPreferencesStorage: UserPreferencesStorage,
    private val loadPhotoWidgetUseCase: LoadPhotoWidgetUseCase,
    private val photoDecoder: PhotoDecoder,
) {

    operator fun invoke(): Flow<ScreenSaverState> = flow {
        val appWidgetId: Int = userPreferencesStorage.screenSaverWidgetId

        Timber.i("Loading screen saver photos %s", mapOf("appWidgetId" to appWidgetId))

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            emit(ScreenSaverState.NoWidget)
            return@flow
        }

        val widget: PhotoWidget? = loadPhotoWidgetUseCase(appWidgetId = appWidgetId)
            .firstOrNull { it.loadStage >= PhotoWidgetLoadStage.CACHED_PHOTOS }
        val cycleMode: PhotoWidgetCycleMode? = widget?.cycleMode

        if (widget == null || !widget.canShowInScreenSaver(photoCount = widget.photos.size)) {
            Timber.w("The screen saver widget can't be displayed")
            emit(ScreenSaverState.WidgetUnavailable)
            return@flow
        }

        when {
            widget.source == PhotoWidgetSource.GIF -> emit(loadGif(widget = widget))

            cycleMode is PhotoWidgetCycleMode.Interval -> emitPhotos(
                widget = widget,
                intervalMillis = cycleMode.loopingInterval.repeatIntervalAsSeconds().seconds.inWholeMilliseconds,
            )
        }
    }

    /**
     * Emits the photos of the widget one at a time, each with its own colors, for as long as the flow
     * is collected.
     */
    private suspend fun FlowCollector<ScreenSaverState>.emitPhotos(widget: PhotoWidget, intervalMillis: Long) {
        val viewOriginalPhoto: Boolean = widget.screenSaverViewOriginalPhoto
        val colors: ScreenSaverColors = widget.screenSaverColors()

        for (photo: LocalPhoto in widget.photoSequence()) {
            val colorPalette: ColorPalette? = ifOrNull(colors.needsPalette) {
                loadColorPalette(photo = photo, viewOriginalPhoto = viewOriginalPhoto)
            }

            emit(
                ScreenSaverState.Photo(
                    photo = photo,
                    viewOriginalPhoto = viewOriginalPhoto,
                    displayDurationMillis = intervalMillis,
                    backgroundColor = colors.backgroundColor(colorPalette = colorPalette),
                    clock = colors.clock,
                    clockColor = colors.clockColor(colorPalette = colorPalette),
                ),
            )
            delay(timeMillis = intervalMillis)
        }
    }

    /**
     * Decodes every frame of the GIF up front, since they change too quickly to be decoded as they
     * are shown. The frames are decoded small enough to fit a memory budget together, and their
     * colors are taken from the first frame only, so they don't flicker while the GIF plays.
     */
    private suspend fun loadGif(widget: PhotoWidget): ScreenSaverState {
        val colors: ScreenSaverColors = widget.screenSaverColors()
        val maxDimension: Int = gifFrameMaxDimension(
            frameCount = widget.photos.size,
            firstFrame = widget.photos.first(),
        )

        Timber.d("Decoding %d GIF frames (maxDimension=%d)", widget.photos.size, maxDimension)

        val frames: List<Bitmap> = coroutineScope {
            widget.photos.map { photo: LocalPhoto ->
                async {
                    photoDecoder.decode(
                        data = photo.getPhotoPath(viewOriginalPhoto = true),
                        maxDimension = maxDimension,
                        version = photo.getPhotoVersion(viewOriginalPhoto = true),
                    )
                }
            }.awaitAll().filterNotNull()
        }

        if (frames.isEmpty()) {
            Timber.w("None of the GIF frames could be decoded")
            return ScreenSaverState.WidgetUnavailable
        }

        Timber.d("Decoded %d GIF frames at %dx%d", frames.size, frames.first().width, frames.first().height)

        val colorPalette: ColorPalette? = ifOrNull(colors.needsPalette) {
            loadColorPalette(photo = widget.photos.first(), viewOriginalPhoto = true)
        }

        return ScreenSaverState.Gif(
            frames = frames,
            frameIntervalMillis = widget.gifInterval.coerceAtLeast(GifFrames.MIN_INTERVAL_MS),
            backgroundColor = colors.backgroundColor(colorPalette = colorPalette),
            clock = colors.clock,
            clockColor = colors.clockColor(colorPalette = colorPalette),
        )
    }

    /**
     * The largest dimension each of [frameCount] frames can be decoded at, assuming square frames,
     * without exceeding the memory budget, the size of the screen, nor the size of [firstFrame], since
     * the decoder would otherwise scale the frames up.
     */
    private suspend fun gifFrameMaxDimension(frameCount: Int, firstFrame: LocalPhoto): Int {
        val budgetBytes: Long = Runtime.getRuntime().maxMemory() / GIF_FRAMES_MEMORY_DIVISOR
        val frameBytes: Long = budgetBytes / frameCount.coerceAtLeast(1)
        val budgetDimension: Int = sqrt(frameBytes.toDouble() / BYTES_PER_PIXEL).toInt()
        val screenDimension: Int = context.resources.displayMetrics.run { max(widthPixels, heightPixels) }
        val frameDimension: Int = firstFrame.originalPhotoPath
            ?.let { path: String -> readMaxDimension(path = path) }
            ?: Int.MAX_VALUE

        return minOf(budgetDimension, screenDimension, frameDimension)
    }

    /** Returns the largest dimension of the image at [path], or `null` when it can't be read. */
    private suspend fun readMaxDimension(path: String): Int? = withContext(Dispatchers.IO) {
        val options: BitmapFactory.Options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, options)

        max(options.outWidth, options.outHeight).takeIf { it > 0 }
    }

    private fun PhotoWidget.screenSaverColors(): ScreenSaverColors {
        return ScreenSaverColors(
            background = screenSaverBackground,
            clock = screenSaver.clock.takeIf { it.enabled },
        )
    }

    /**
     * Resolves the colors of the background and the clock, for photos that have the given colors.
     */
    private inner class ScreenSaverColors(
        val background: ScreenSaverBackground,
        val clock: ScreenSaverClock?,
    ) {

        val needsPalette: Boolean = background is ScreenSaverBackground.MatchPhoto ||
            clock?.color is PhotoWidgetTextColor.Palette

        @ColorInt
        fun backgroundColor(colorPalette: ColorPalette?): Int = when (background) {
            is ScreenSaverBackground.Color -> "#${background.colorHex}".toColorInt()
            is ScreenSaverBackground.MatchPhoto -> colorPalette?.dominantColor ?: Color.BLACK
        }

        @ColorInt
        fun clockColor(colorPalette: ColorPalette?): Int {
            return clock?.color?.resolve(context = context) {
                colorPalette ?: ColorPalette(Color.WHITE, Color.WHITE, Color.WHITE)
            } ?: Color.WHITE
        }
    }

    /**
     * Returns the colors of the photo, or `null` when it can't be decoded.
     */
    private suspend fun loadColorPalette(photo: LocalPhoto, viewOriginalPhoto: Boolean): ColorPalette? {
        val bitmap: Bitmap = photoDecoder.decode(
            data = photo.getPhotoPath(viewOriginalPhoto = viewOriginalPhoto),
            maxDimension = PALETTE_MAX_DIMENSION,
            version = photo.getPhotoVersion(viewOriginalPhoto = viewOriginalPhoto),
        ) ?: return null

        return withContext(Dispatchers.Default) { getColorPalette(bitmap) }
    }

    /**
     * An endless sequence of the widget photos, starting from the one currently shown by the widget.
     * When shuffling, every photo is shown once before any repeats, and a pass never starts with the
     * photo that ended the previous one.
     */
    private fun PhotoWidget.photoSequence(): Sequence<LocalPhoto> = sequence {
        val startIndex: Int = photos.indexOfFirst { it.photoId == currentPhoto?.photoId }.coerceAtLeast(0)

        if (shuffle) {
            var lastPhoto: LocalPhoto = photos[startIndex]
            yield(lastPhoto)

            while (true) {
                val pass: List<LocalPhoto> = photos.shuffled().let { shuffled: List<LocalPhoto> ->
                    if (shuffled.first().photoId == lastPhoto.photoId) shuffled.drop(1) + shuffled.first() else shuffled
                }
                yieldAll(pass)
                lastPhoto = pass.last()
            }
        } else {
            var index: Int = startIndex
            while (true) {
                yield(photos[index])
                index = (index + 1) % photos.size
            }
        }
    }
}

sealed interface ScreenSaverState {

    data object Loading : ScreenSaverState

    /** No widget was chosen in the screen saver settings. */
    data object NoWidget : ScreenSaverState

    /**
     * The chosen widget no longer meets [canShowInScreenSaver], e.g. it was removed from the home
     * screen or its settings changed.
     */
    data object WidgetUnavailable : ScreenSaverState

    /** What the screen saver shows of the widget, over a background and below an optional clock. */
    sealed interface Content : ScreenSaverState {

        @get:ColorInt
        val backgroundColor: Int
        val clock: ScreenSaverClock?

        @get:ColorInt
        val clockColor: Int
    }

    data class Photo(
        val photo: LocalPhoto,
        val viewOriginalPhoto: Boolean,
        val displayDurationMillis: Long,
        @ColorInt override val backgroundColor: Int,
        override val clock: ScreenSaverClock?,
        @ColorInt override val clockColor: Int,
    ) : Content

    data class Gif(
        val frames: List<Bitmap>,
        val frameIntervalMillis: Long,
        @ColorInt override val backgroundColor: Int,
        override val clock: ScreenSaverClock?,
        @ColorInt override val clockColor: Int,
    ) : Content
}

fun PhotoWidget.canShowInScreenSaver(photoCount: Int): Boolean {
    return !transparent &&
        (source == PhotoWidgetSource.GIF || cycleMode is PhotoWidgetCycleMode.Interval) &&
        deletionTimestamp <= 0L &&
        photoCount > 1
}
