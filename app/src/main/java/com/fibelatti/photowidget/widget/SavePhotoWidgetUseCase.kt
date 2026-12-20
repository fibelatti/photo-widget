package com.fibelatti.photowidget.widget

import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetBorder
import com.fibelatti.photowidget.model.PhotoWidgetCycleMode
import com.fibelatti.photowidget.model.PhotoWidgetShapeBuilder
import com.fibelatti.photowidget.model.PhotoWidgetShapeRotation
import com.fibelatti.photowidget.model.PhotoWidgetSource
import com.fibelatti.photowidget.model.PhotoWidgetTapActions
import com.fibelatti.photowidget.model.PhotoWidgetText
import com.fibelatti.photowidget.model.TapActionArea
import com.fibelatti.photowidget.model.canShuffle
import com.fibelatti.photowidget.model.coerceTapActions
import com.fibelatti.photowidget.model.coerceText
import com.fibelatti.photowidget.model.photoCycleEnabled
import com.fibelatti.photowidget.widget.data.PhotoWidgetStorage
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import timber.log.Timber

class SavePhotoWidgetUseCase @Inject constructor(
    private val widgetProviders: WidgetProviders,
    private val photoWidgetStorage: PhotoWidgetStorage,
    private val photoWidgetAlarmManager: PhotoWidgetAlarmManager,
    private val coroutineScope: CoroutineScope,
) {

    suspend operator fun invoke(
        draftWidgetId: Int,
        appWidgetId: Int,
        photoWidget: PhotoWidget,
    ) {
        Timber.i("Saving widget data %s", mapOf("draftWidgetId" to draftWidgetId, "appWidgetId" to appWidgetId))

        saveWidgetContent(draftWidgetId = draftWidgetId, appWidgetId = appWidgetId, photoWidget = photoWidget)
        saveWidgetAppearance(appWidgetId = appWidgetId, photoWidget = photoWidget)
        saveWidgetBehavior(appWidgetId = appWidgetId, photoWidget = photoWidget)

        photoWidgetStorage.saveWidgetText(
            appWidgetId = appWidgetId,
            text = photoWidget.text.coerceText(source = photoWidget.source),
        )

        photoWidgetStorage.saveWidgetGifInterval(appWidgetId = appWidgetId, interval = photoWidget.gifInterval)

        photoWidgetStorage.saveWidgetScreenSaver(appWidgetId = appWidgetId, screenSaver = photoWidget.screenSaver)

        // Last, so the sync reads everything that was just saved, such as the directory sorting
        syncMissingDisplayNames(appWidgetId = appWidgetId, photoWidget = photoWidget)

        // Draft widgets won't have alarms yet...
        if (PhotoWidget.isDraftWidgetId(appWidgetId)) return

        if (photoWidget.photoCycleEnabled) {
            photoWidgetAlarmManager.setup(appWidgetId = appWidgetId)
        } else {
            photoWidgetAlarmManager.cancel(appWidgetId = appWidgetId)
        }
    }

    private suspend fun saveWidgetContent(
        draftWidgetId: Int,
        appWidgetId: Int,
        photoWidget: PhotoWidget,
    ) {
        if (draftWidgetId != appWidgetId) {
            photoWidgetStorage.migrateDraftToWidget(draftWidgetId = draftWidgetId, appWidgetId = appWidgetId)
        }

        photoWidgetStorage.saveWidgetSource(appWidgetId = appWidgetId, source = photoWidget.source)
        photoWidgetStorage.saveWidgetTransparent(appWidgetId = appWidgetId, value = photoWidget.transparent)

        // Transparent widgets have no photos, so there is no content to sync or track. A directory
        // row is still created so the widget is tracked by `getKnownWidgetIds` (e.g. My Widgets).
        if (photoWidget.transparent) {
            photoWidgetStorage.ensureWidgetDirectory(appWidgetId = appWidgetId)
            return
        }

        if (photoWidget.source == PhotoWidgetSource.DIRECTORY) {
            photoWidgetStorage.saveWidgetSyncedDir(appWidgetId = appWidgetId, syncDirs = photoWidget.syncedDir)
        }

        photoWidgetStorage.syncWidgetPhotos(
            appWidgetId = appWidgetId,
            currentPhotos = photoWidgetStorage.applyCropResets(photos = photoWidget.photos),
            removedPhotos = photoWidgetStorage.applyCropResets(photos = photoWidget.removedPhotos),
        )

        val isDraftWidget: Boolean = PhotoWidget.isDraftWidgetId(appWidgetId)
        val currentPhotoId: String? = photoWidgetStorage.getCurrentPhotoId(appWidgetId = appWidgetId)
        val removedPhotoIds: List<String> = photoWidget.removedPhotos.map { it.photoId }

        when (currentPhotoId) {
            null if !isDraftWidget -> {
                photoWidgetStorage.saveDisplayedPhoto(
                    appWidgetId = appWidgetId,
                    photoId = photoWidget.photos.first().photoId,
                )
            }

            in removedPhotoIds if photoWidget.currentPhoto?.photoId != null && !isDraftWidget -> {
                photoWidgetStorage.saveDisplayedPhoto(
                    appWidgetId = appWidgetId,
                    photoId = photoWidget.currentPhoto.photoId,
                )
            }
        }

        when {
            isDraftWidget -> {
                photoWidgetStorage.deletePhotos(
                    appWidgetId = appWidgetId,
                    photoIds = removedPhotoIds,
                )
            }

            photoWidget.source == PhotoWidgetSource.PHOTOS -> {
                photoWidgetStorage.replacePhotosForDeletion(
                    appWidgetId = appWidgetId,
                    photoIds = removedPhotoIds,
                )
            }

            photoWidget.source == PhotoWidgetSource.DIRECTORY -> {
                photoWidgetStorage.replaceExcludedPhotos(
                    appWidgetId = appWidgetId,
                    photoIds = removedPhotoIds,
                )
            }
        }

        // The synced directories, or their subfolder setting, may have changed while configuring the
        // widget. Photos that are no longer part of the source have just been dropped from the
        // database, so their crops would linger with nothing referencing them.
        if (photoWidget.source == PhotoWidgetSource.DIRECTORY && photoWidget.syncedDir.isNotEmpty()) {
            photoWidgetStorage.deleteOrphanedPhotos(
                appWidgetId = appWidgetId,
                keepPhotoIds = photoWidget.photos.map { it.photoId }
                    .plus(removedPhotoIds)
                    .toSet(),
            )
        }
    }

    /**
     * Photos listed before file names were persisted don't have one, so the file name text would be
     * missing until the next periodic sync. Syncing reads them from the source, which can take a
     * while for large directories, so it runs in the background and the widget updates once done.
     *
     * Drafts are skipped since their photos are moved to the new widget ID once it is placed, which
     * a background sync could race against. Saving the placed widget triggers the sync instead.
     */
    private fun syncMissingDisplayNames(appWidgetId: Int, photoWidget: PhotoWidget) {
        val needsDisplayNames: Boolean = photoWidget.text is PhotoWidgetText.FileName &&
            photoWidget.source == PhotoWidgetSource.DIRECTORY &&
            !PhotoWidget.isDraftWidgetId(appWidgetId) &&
            (photoWidget.photos + photoWidget.removedPhotos).any { it.displayName == null }

        if (!needsDisplayNames) return

        Timber.i("Syncing photos to retrieve their file names %s", mapOf("appWidgetId" to appWidgetId))

        coroutineScope.launch {
            if (photoWidgetStorage.syncWidgetPhotos(appWidgetId = appWidgetId)) {
                widgetProviders.updatePhotoWidget(appWidgetId = appWidgetId)
            }
        }
    }

    private fun saveWidgetAppearance(
        appWidgetId: Int,
        photoWidget: PhotoWidget,
    ) {
        photoWidgetStorage.saveWidgetAspectRatio(
            appWidgetId = appWidgetId,
            aspectRatio = photoWidget.aspectRatio,
        )

        photoWidgetStorage.saveWidgetCustomAspectRatio(
            appWidgetId = appWidgetId,
            customAspectRatio = photoWidget.customAspectRatio,
        )

        photoWidgetStorage.saveWidgetShapeId(
            appWidgetId = appWidgetId,
            shapeId = photoWidget.shapeId,
        )

        photoWidgetStorage.saveWidgetShapeRotation(
            appWidgetId = appWidgetId,
            shapeRotation = if (PhotoWidgetShapeBuilder.getShape(shapeId = photoWidget.shapeId).canRotate) {
                photoWidget.shapeRotation
            } else {
                PhotoWidgetShapeRotation.DEFAULT
            },
        )

        photoWidgetStorage.saveWidgetCornerRadius(
            appWidgetId = appWidgetId,
            cornerRadius = if (photoWidget.aspectRatio != PhotoWidgetAspectRatio.FILL_WIDGET) {
                photoWidget.cornerRadius
            } else {
                PhotoWidget.DEFAULT_CORNER_RADIUS
            },
        )

        photoWidgetStorage.saveWidgetBorder(
            appWidgetId = appWidgetId,
            border = if (photoWidget.aspectRatio != PhotoWidgetAspectRatio.FILL_WIDGET) {
                photoWidget.border
            } else {
                PhotoWidgetBorder.None
            },
        )

        photoWidgetStorage.saveWidgetOpacity(
            appWidgetId = appWidgetId,
            opacity = photoWidget.colors.opacity,
        )

        photoWidgetStorage.saveWidgetSaturation(
            appWidgetId = appWidgetId,
            saturation = photoWidget.colors.saturation,
        )

        photoWidgetStorage.saveWidgetBrightness(
            appWidgetId = appWidgetId,
            brightness = photoWidget.colors.brightness,
        )

        if (photoWidget.aspectRatio != PhotoWidgetAspectRatio.FILL_WIDGET) {
            photoWidgetStorage.saveWidgetOffset(
                appWidgetId = appWidgetId,
                horizontalOffset = photoWidget.horizontalOffset,
                verticalOffset = photoWidget.verticalOffset,
            )
        } else {
            photoWidgetStorage.saveWidgetOffset(appWidgetId = appWidgetId, horizontalOffset = 0, verticalOffset = 0)
        }

        photoWidgetStorage.saveWidgetPadding(
            appWidgetId = appWidgetId,
            padding = photoWidget.padding,
        )
    }

    private suspend fun saveWidgetBehavior(
        appWidgetId: Int,
        photoWidget: PhotoWidget,
    ) {
        photoWidgetStorage.saveWidgetShuffle(
            appWidgetId = appWidgetId,
            value = photoWidget.canShuffle && photoWidget.shuffle,
        )

        photoWidgetStorage.saveWidgetSorting(
            appWidgetId = appWidgetId,
            sorting = photoWidget.directorySorting,
        )

        val currentCycleMode: PhotoWidgetCycleMode = photoWidgetStorage.getWidgetCycleMode(appWidgetId = appWidgetId)
        if (photoWidget.cycleMode != currentCycleMode) {
            photoWidgetStorage.saveWidgetNextCycleTime(appWidgetId = appWidgetId, nextCycleTime = null)
        }

        photoWidgetStorage.saveWidgetCycleMode(
            appWidgetId = appWidgetId,
            cycleMode = photoWidget.cycleMode,
        )

        val tapActions: PhotoWidgetTapActions = photoWidget.tapActions.coerceTapActions(source = photoWidget.source)

        photoWidgetStorage.saveWidgetTapAction(
            appWidgetId = appWidgetId,
            tapAction = tapActions.left,
            tapActionArea = TapActionArea.LEFT,
        )
        photoWidgetStorage.saveWidgetTapAction(
            appWidgetId = appWidgetId,
            tapAction = tapActions.center,
            tapActionArea = TapActionArea.CENTER,
        )
        photoWidgetStorage.saveWidgetTapAction(
            appWidgetId = appWidgetId,
            tapAction = tapActions.right,
            tapActionArea = TapActionArea.RIGHT,
        )
    }
}
