package com.fibelatti.photowidget.configure

import android.appwidget.AppWidgetManager
import android.net.Uri
import androidx.annotation.StringRes
import com.fibelatti.photowidget.R
import com.fibelatti.photowidget.model.LocalPhoto
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetCustomAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetSource
import com.fibelatti.photowidget.model.SyncDir
import com.fibelatti.photowidget.model.photoIds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

data class PhotoWidgetConfigureState(
    val photoWidget: PhotoWidget = PhotoWidget(),
    val selectedPhoto: LocalPhoto? = null,
    val isProcessing: Boolean = true,
    val cropQueue: List<LocalPhoto> = emptyList(),
    val messages: List<Message> = emptyList(),
    val hasEdits: Boolean = false,
    val isDraft: Boolean = false,
    val isSavedDraft: Boolean = false,
    val widgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID,
    val knownWidgets: Map<Int, PhotoWidgetSource> = emptyMap(),
    val inaccessibleDirs: Set<Uri> = emptySet(),
    val isScreenSaverSource: Boolean = false,
) {

    val isImportAvailable: Boolean
        get() = knownWidgets.any { (id, source) -> id != widgetId && source == photoWidget.source }

    sealed class Message {

        data class UserPrompt(
            @StringRes val textRes: Int,
            @StringRes val buttonRes: Int = R.string.photo_widget_action_got_it,
            val textFormatArgs: Array<out Any> = emptyArray(),
        ) : Message() {

            override fun equals(other: Any?): Boolean {
                if (this === other) return true
                if (javaClass != other?.javaClass) return false

                other as UserPrompt

                if (textRes != other.textRes) return false
                if (buttonRes != other.buttonRes) return false
                if (!textFormatArgs.contentEquals(other.textFormatArgs)) return false

                return true
            }

            override fun hashCode(): Int {
                var result = textRes
                result = 31 * result + buttonRes
                result = 31 * result + textFormatArgs.contentHashCode()
                return result
            }
        }

        data class LaunchCrop(
            val source: Uri,
            val destination: Uri,
            val aspectRatio: PhotoWidgetAspectRatio,
            val customAspectRatio: PhotoWidgetCustomAspectRatio,
        ) : Message()

        data class ConfirmCropReset(
            val aspectRatio: PhotoWidgetAspectRatio,
            val customAspectRatio: PhotoWidgetCustomAspectRatio,
        ) : Message()

        data class RequestPin(val transparent: Boolean) : Message()

        data class AddWidget(val appWidgetId: Int, val transparent: Boolean) : Message()

        data object CancelWidget : Message()

        data object DraftSaved : Message()

        data object KeepAliveRequired : Message()

        data object AdvancedScheduleCoerced : Message()
    }
}

// region Ktx

operator fun PhotoWidgetConfigureState.plus(photo: LocalPhoto): PhotoWidgetConfigureState {
    return this + listOf(photo)
}

operator fun PhotoWidgetConfigureState.plus(photos: Collection<LocalPhoto>): PhotoWidgetConfigureState {
    val existingIds: Set<String> = photoWidget.photos.photoIds()
    // Photos are identified by their ID, so a re-picked directory must not add the same photo twice.
    val updatedPhotos: List<LocalPhoto> = photoWidget.photos +
        photos.distinctBy { it.photoId }.filterNot { it.photoId in existingIds }
    val newIds: Set<String> = photos.photoIds()

    return copy(
        photoWidget = photoWidget.copy(
            photos = updatedPhotos,
            currentPhoto = if (photoWidget.currentPhoto == null || updatedPhotos.size == 1) {
                updatedPhotos.firstOrNull()
            } else {
                photoWidget.currentPhoto
            },
            removedPhotos = photoWidget.removedPhotos.filterNot { it.photoId in newIds },
        ),
        selectedPhoto = if (selectedPhoto == null || updatedPhotos.size == 1) {
            updatedPhotos.firstOrNull()
        } else {
            selectedPhoto
        },
    )
}

operator fun PhotoWidgetConfigureState.plus(dir: SyncDir): PhotoWidgetConfigureState {
    return copy(
        photoWidget = photoWidget.copy(
            // Replacing by directory keeps a re-picked directory from being synced twice, which
            // would happen otherwise since its subfolder setting could be different.
            syncedDir = photoWidget.syncedDir.filterNot { it.dir == dir.dir }.plus(dir).toSet(),
        ),
    )
}

/**
 * The photos of the widget being configured, including the ones removed from it.
 */
val PhotoWidgetConfigureState.allPhotos: List<LocalPhoto>
    get() = photoWidget.photos + photoWidget.removedPhotos

/**
 * The photos with a crop that will be reset once the widget is saved.
 */
val PhotoWidgetConfigureState.cropResetPhotoIds: Set<String>
    get() = allPhotos.filter { it.cropReset }.photoIds()

fun PhotoWidgetConfigureState.mapPhotos(transform: (LocalPhoto) -> LocalPhoto): PhotoWidgetConfigureState {
    return copy(
        photoWidget = photoWidget.copy(
            photos = photoWidget.photos.map(transform),
            currentPhoto = photoWidget.currentPhoto?.let(transform),
            removedPhotos = photoWidget.removedPhotos.map(transform),
        ),
        selectedPhoto = selectedPhoto?.let(transform),
    )
}

/**
 * Marks the crops of [photoIds] to be reset once the widget is saved.
 */
fun PhotoWidgetConfigureState.resetCrops(photoIds: Set<String>): PhotoWidgetConfigureState {
    if (photoIds.isEmpty()) return this
    return mapPhotos { photo -> if (photo.photoId in photoIds) photo.copy(cropReset = true) else photo }
}

operator fun PhotoWidgetConfigureState.plus(message: PhotoWidgetConfigureState.Message?): PhotoWidgetConfigureState {
    return copy(messages = (messages + message).filterNotNull())
}

operator fun PhotoWidgetConfigureState.minus(message: PhotoWidgetConfigureState.Message): PhotoWidgetConfigureState {
    return copy(messages = messages - message)
}

operator fun MutableStateFlow<PhotoWidgetConfigureState>.plusAssign(message: PhotoWidgetConfigureState.Message?) {
    update { current -> current + message }
}

operator fun MutableStateFlow<PhotoWidgetConfigureState>.minusAssign(message: PhotoWidgetConfigureState.Message) {
    update { current -> current - message }
}

// endregion Ktx
