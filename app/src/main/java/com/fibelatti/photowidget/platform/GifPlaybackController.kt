package com.fibelatti.photowidget.platform

import android.appwidget.AppWidgetManager
import android.content.Context
import android.net.Uri
import android.os.DeadSystemException
import android.widget.RemoteViews
import com.fibelatti.photowidget.R
import com.fibelatti.photowidget.model.GifFrames
import com.fibelatti.photowidget.model.PhotoWidgetLoadStage
import com.fibelatti.photowidget.model.PhotoWidgetSource
import com.fibelatti.photowidget.widget.LoadPhotoWidgetUseCase
import com.fibelatti.photowidget.widget.PhotoWidgetRemoteViewsBuilder
import com.fibelatti.photowidget.widget.data.PhotoWidgetStorage
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

class GifPlaybackController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val photoWidgetStorage: PhotoWidgetStorage,
    private val loadPhotoWidgetUseCase: LoadPhotoWidgetUseCase,
    private val coroutineScope: CoroutineScope,
) {

    private val widgetManager: AppWidgetManager by lazy { AppWidgetManager.getInstance(context) }

    private val playbackAllowed: MutableStateFlow<Map<Int, Boolean>> = MutableStateFlow(emptyMap())
    private val gifPlaybackJobs: ConcurrentHashMap<Int, Job> = ConcurrentHashMap()

    fun setupWidgetGif(appWidgetId: Int) {
        logger.i("Setting up gif playback %s", mapOf("appWidgetId" to appWidgetId))

        coroutineScope.launch {
            val source: PhotoWidgetSource = photoWidgetStorage.getWidgetSource(appWidgetId = appWidgetId)
            if (source != PhotoWidgetSource.GIF) return@launch

            val shouldPlay: Boolean = !photoWidgetStorage.getWidgetCyclePaused(appWidgetId = appWidgetId)
            playbackAllowed.update { currentMap ->
                currentMap.toMutableMap().apply { put(appWidgetId, shouldPlay) }.toMap()
            }

            val existingJob: Job? = gifPlaybackJobs.remove(appWidgetId)
            existingJob?.cancel()

            gifPlaybackJobs[appWidgetId] = getGifPlaybackJob(
                appWidgetId = appWidgetId,
                packageName = context.packageName,
            )
        }
    }

    fun tearDownWidgetGif(appWidgetId: Int) {
        logger.i("Tearing down gif %s", mapOf("appWidgetId" to appWidgetId))
        gifPlaybackJobs.remove(appWidgetId)?.cancel()
    }

    fun tearDown() {
        logger.i("Tearing down gifs...")

        gifPlaybackJobs.values.forEach { it.cancel() }
        gifPlaybackJobs.clear()
    }

    fun setPlaybackAllowed(value: Boolean, appWidgetId: Int? = null) {
        logger.d("Updating playback allowed %s", mapOf("value" to value, "appWidgetId" to appWidgetId))
        if (appWidgetId == null) {
            coroutineScope.launch {
                playbackAllowed.update { currentMap ->
                    currentMap.mapValues { (key, _) ->
                        value && !photoWidgetStorage.getWidgetCyclePaused(appWidgetId = key)
                    }
                }
            }
        } else {
            playbackAllowed.update { currentMap ->
                currentMap.toMutableMap().apply { put(appWidgetId, value) }.toMap()
            }
        }
    }

    private fun getGifPlaybackJob(appWidgetId: Int, packageName: String): Job {
        return coroutineScope.launch {
            val gifFlow: Flow<GifPlayback> = loadPhotoWidgetUseCase(appWidgetId = appWidgetId)
                .filter { it.loadStage >= PhotoWidgetLoadStage.CACHED_PHOTOS }
                .take(1)
                .map { photoWidget ->
                    val (imageViewId: Int, _) = PhotoWidgetRemoteViewsBuilder.imageViewIdsFor(photoWidget.aspectRatio)

                    GifPlayback(
                        frames = photoWidget.photos.mapNotNull { it.launcherUri },
                        interval = photoWidget.gifInterval,
                        imageViewId = imageViewId,
                    )
                }
            val playbackFlow: Flow<Boolean> = playbackAllowed.map { dict ->
                dict.getOrDefault(appWidgetId, false)
            }

            try {
                combine(flow = gifFlow, flow2 = playbackFlow) { gif: GifPlayback, shouldPlay: Boolean ->
                    gif to shouldPlay
                }.collectLatest { (gif: GifPlayback, shouldPlay: Boolean) ->
                    while (shouldPlay && gif.frames.isNotEmpty()) {
                        gif.frames.forEach { frame: Uri ->
                            val remoteViews = RemoteViews(packageName, R.layout.photo_widget)
                            remoteViews.setImageViewUri(gif.imageViewId, frame)

                            widgetManager.partiallyUpdateAppWidget(appWidgetId, remoteViews)

                            delay(timeMillis = gif.interval.coerceAtLeast(GifFrames.MIN_INTERVAL_MS))
                        }
                    }
                }
            } catch (ex: RuntimeException) {
                // The system server died and the device is restarting it, which also kills this
                // process. Nothing can be recovered, so stop playback instead of crashing first.
                if (ex.cause !is DeadSystemException) throw ex
                logger.w(
                    ex,
                    "System server died; stopping gif playback %s",
                    mapOf("appWidgetId" to appWidgetId),
                )
            }
        }
    }

    private data class GifPlayback(
        val frames: List<Uri>,
        val interval: Long,
        val imageViewId: Int,
    )

    private companion object {

        private val logger: Timber.Tree = Timber.tag("GifPlaybackController")
    }
}
