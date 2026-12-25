package com.fibelatti.photowidget.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.annotation.ColorInt
import com.fibelatti.photowidget.model.LocalPhoto
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.borderPercent
import com.fibelatti.photowidget.model.photoAspectRatio
import com.fibelatti.photowidget.model.resolveColor
import com.fibelatti.photowidget.platform.PhotoDecoder
import com.fibelatti.photowidget.platform.getColorPalette
import com.fibelatti.photowidget.platform.getMaxBitmapWidgetDimension
import com.fibelatti.photowidget.platform.runWithFileOutputStream
import com.fibelatti.photowidget.platform.withPolygonalShape
import com.fibelatti.photowidget.platform.withRoundedCorners
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.measureTime
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber

class PrepareGifPhotosUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val decoder: PhotoDecoder,
) {

    suspend operator fun invoke(
        appWidgetId: Int,
        photoWidget: PhotoWidget,
    ) {
        Timber.i("Preparing gif photos %s", mapOf("appWidgetId" to appWidgetId))

        val maxDimension: Int = context.getMaxBitmapWidgetDimension()
        val semaphore = Semaphore(permits = MAX_CONCURRENT_FRAMES)

        coroutineScope {
            val totalTime: Duration = measureTime {
                val deferred = photoWidget.photos.map { photo ->
                    async {
                        semaphore.withPermit {
                            prepareFrame(photo = photo, photoWidget = photoWidget, maxDimension = maxDimension)
                        }
                    }
                }

                deferred.awaitAll()
            }

            Timber.d("Prepared gif photos in $totalTime")
        }
    }

    private suspend fun prepareFrame(photo: LocalPhoto, photoWidget: PhotoWidget, maxDimension: Int) {
        if (photo.originalPhotoPath == null || photo.croppedPhotoPath == null) return

        val bitmap: Bitmap = decoder.decode(
            data = photo.originalPhotoPath,
            maxDimension = maxDimension,
            cropAspectRatio = photoWidget.aspectRatio
                .photoAspectRatio(customAspectRatio = photoWidget.customAspectRatio),
        ) ?: return

        val borderPercent: Float = photoWidget.border.borderPercent()

        @ColorInt
        val borderColor: Int? = photoWidget.border.resolveColor(
            context = context,
            colorPalette = { getColorPalette(bitmap) },
        )

        Timber.d("Transforming the bitmap")
        val transformedBitmap: Bitmap = if (photoWidget.aspectRatio == PhotoWidgetAspectRatio.SQUARE) {
            bitmap.withPolygonalShape(
                context = context,
                shapeId = photoWidget.shapeId,
                shapeRotation = photoWidget.shapeRotation,
                colors = photoWidget.colors,
                borderColor = borderColor,
                borderPercent = borderPercent,
                maxDimension = maxDimension,
            )
        } else {
            bitmap.withRoundedCorners(
                radius = photoWidget.cornerRadius * context.resources.displayMetrics.density,
                aspectRatio = photoWidget.aspectRatio,
                customAspectRatio = photoWidget.customAspectRatio,
                colors = photoWidget.colors,
                borderColor = borderColor,
                borderPercent = borderPercent,
                maxDimension = maxDimension,
            )
        }

        File(/* pathname = */ photo.croppedPhotoPath).runWithFileOutputStream { fos ->
            transformedBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
    }

    private companion object {

        private const val MAX_CONCURRENT_FRAMES: Int = 4
    }
}
