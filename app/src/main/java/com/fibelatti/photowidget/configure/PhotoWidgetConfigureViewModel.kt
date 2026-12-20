package com.fibelatti.photowidget.configure

import android.appwidget.AppWidgetManager
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fibelatti.photowidget.R
import com.fibelatti.photowidget.model.DirectorySorting
import com.fibelatti.photowidget.model.GifFrames
import com.fibelatti.photowidget.model.LocalPhoto
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetBorder
import com.fibelatti.photowidget.model.PhotoWidgetCustomAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetCycleMode
import com.fibelatti.photowidget.model.PhotoWidgetLoadStage
import com.fibelatti.photowidget.model.PhotoWidgetLoopingInterval
import com.fibelatti.photowidget.model.PhotoWidgetScreenSaver
import com.fibelatti.photowidget.model.PhotoWidgetSource
import com.fibelatti.photowidget.model.PhotoWidgetTapActions
import com.fibelatti.photowidget.model.PhotoWidgetText
import com.fibelatti.photowidget.model.PhotoWidgetTextFont
import com.fibelatti.photowidget.model.SyncDir
import com.fibelatti.photowidget.model.Time
import com.fibelatti.photowidget.model.coerceTapActions
import com.fibelatti.photowidget.model.coerceText
import com.fibelatti.photowidget.model.copyStyle
import com.fibelatti.photowidget.model.orderedPhotosForDisplay
import com.fibelatti.photowidget.model.photoAspectRatio
import com.fibelatti.photowidget.model.photoIds
import com.fibelatti.photowidget.platform.savedState
import com.fibelatti.photowidget.preferences.UserPreferencesStorage
import com.fibelatti.photowidget.widget.DuplicatePhotoWidgetUseCase
import com.fibelatti.photowidget.widget.LoadPhotoWidgetUseCase
import com.fibelatti.photowidget.widget.PrepareGifPhotosUseCase
import com.fibelatti.photowidget.widget.RestoreWidgetUseCase
import com.fibelatti.photowidget.widget.SanitizeTapActionsUseCase
import com.fibelatti.photowidget.widget.SavePhotoWidgetUseCase
import com.fibelatti.photowidget.widget.data.PhotoWidgetStorage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

@HiltViewModel
class PhotoWidgetConfigureViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val userPreferencesStorage: UserPreferencesStorage,
    private val photoWidgetStorage: PhotoWidgetStorage,
    loadPhotoWidgetUseCase: LoadPhotoWidgetUseCase,
    private val sanitizeTapActionsUseCase: SanitizeTapActionsUseCase,
    private val duplicatePhotoWidgetUseCase: DuplicatePhotoWidgetUseCase,
    private val restoreWidgetUseCase: RestoreWidgetUseCase,
    private val savePhotoWidgetUseCase: SavePhotoWidgetUseCase,
    private val prepareGifPhotosUseCase: PrepareGifPhotosUseCase,
    private val pinningCache: PhotoWidgetPinningCache,
    private val scope: CoroutineScope,
) : ViewModel() {

    private val appWidgetId: Int by savedStateHandle.savedState(
        key = AppWidgetManager.EXTRA_APPWIDGET_ID,
        default = AppWidgetManager.INVALID_APPWIDGET_ID,
    )
    private val duplicateFromId: Int? by savedStateHandle.savedState()
    private val restoreFromId: Int? by savedStateHandle.savedState()
    private val backupWidget: PhotoWidget? by savedStateHandle.savedState()
    private val aspectRatio: PhotoWidgetAspectRatio? by savedStateHandle.savedState()
    private val customAspectRatio: PhotoWidgetCustomAspectRatio? by savedStateHandle.savedState()
    private val widgetSource: PhotoWidgetSource? by savedStateHandle.savedState()
    private val transparent: Boolean by savedStateHandle.savedState(default = false)

    /**
     * The actual widget ID used for all storage operations. For new widgets, this is a unique
     * negative draft ID. For existing widgets (or drafts being continued), it matches [appWidgetId].
     */
    private var effectiveWidgetId: Int = appWidgetId

    // Seed the initial state with `transparent` (known synchronously from the intent) so the
    // configure screen resolves the correct start destination on first composition instead of
    // rebuilding the back stack once the widget data loads asynchronously.
    private val _state: MutableStateFlow<PhotoWidgetConfigureState> = MutableStateFlow(
        PhotoWidgetConfigureState(photoWidget = PhotoWidget(transparent = transparent)),
    )
    val state: StateFlow<PhotoWidgetConfigureState> = _state.asStateFlow()

    init {
        Timber.i("Configuring widget %s", mapOf("appWidgetId" to appWidgetId))

        viewModelScope.launch {
            if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
                effectiveWidgetId = photoWidgetStorage.createNewDraftId()
                Timber.d("Assigned draft ID: $effectiveWidgetId")
            }

            val knownWidgets: Map<Int, PhotoWidgetSource> = photoWidgetStorage.getKnownWidgetIds().first()
                .associateWith { photoWidgetStorage.getWidgetSource(it) }
            _state.update { current ->
                current.copy(
                    widgetId = effectiveWidgetId,
                    knownWidgets = knownWidgets,
                    isScreenSaverSource = !PhotoWidget.isDraftWidgetId(effectiveWidgetId) &&
                        effectiveWidgetId == userPreferencesStorage.screenSaverWidgetId,
                )
            }

            val sourceWidget: PhotoWidget? = checkForSourceWidget(
                duplicateFromId = duplicateFromId,
                restoreFromId = restoreFromId,
                backupWidget = backupWidget,
            )

            if (sourceWidget != null) {
                val sanitized: PhotoWidget = sanitizeTapActionsUseCase(
                    appWidgetId = effectiveWidgetId,
                    photoWidget = sourceWidget,
                )

                updateState(photoWidget = sanitized, hasEdits = true)
            } else {
                applyRequestedSource()

                loadPhotoWidgetUseCase(appWidgetId = effectiveWidgetId)
                    .onEach { photoWidget -> updateState(photoWidget = photoWidget, hasEdits = false) }
                    .onCompletion { throwable ->
                        if (throwable != null) return@onCompletion

                        val sanitizedCycleMode: PhotoWidget = sanitizeCycleMode()
                        val sanitizedTapActions: PhotoWidget = sanitizeTapActionsUseCase(
                            appWidgetId = effectiveWidgetId,
                            photoWidget = sanitizedCycleMode,
                        )
                        updateState(photoWidget = sanitizedTapActions, hasEdits = false)

                        trackEdits()
                    }
                    .launchIn(viewModelScope)
            }
        }
    }

    private fun sanitizeCycleMode(): PhotoWidget {
        val current: PhotoWidget = state.value.photoWidget
        val needsChecking: Boolean = current.cycleMode is PhotoWidgetCycleMode.AdvancedSchedule &&
            current.photos.size > PhotoWidgetCycleMode.MAX_ADVANCED_SCHEDULE_PHOTOS

        return if (needsChecking) {
            _state += PhotoWidgetConfigureState.Message.AdvancedScheduleCoerced

            current.copy(
                cycleMode = PhotoWidgetCycleMode.Interval(
                    loopingInterval = PhotoWidgetLoopingInterval(repeatInterval = 15, timeUnit = TimeUnit.MINUTES),
                ),
            )
        } else {
            current
        }
    }

    private suspend fun checkForSourceWidget(
        duplicateFromId: Int?,
        restoreFromId: Int?,
        backupWidget: PhotoWidget?,
    ): PhotoWidget? {
        require(listOfNotNull(duplicateFromId, restoreFromId, backupWidget).size <= 1) {
            "Only one widget source must be provided."
        }

        return when {
            duplicateFromId != null -> {
                Timber.d("Duplicating widget %s", mapOf("duplicateFromId" to duplicateFromId))
                duplicateWidget(originalAppWidgetId = duplicateFromId)
            }

            restoreFromId != null -> {
                Timber.d("Restoring widget %s", mapOf("restoreFromId" to restoreFromId))
                duplicateWidget(originalAppWidgetId = restoreFromId)
            }

            backupWidget != null -> {
                Timber.d("Restoring widget from backup %s", mapOf("backupWidget" to backupWidget))
                runCatching { restoreWidgetUseCase(originalWidget = backupWidget, newAppWidgetId = effectiveWidgetId) }
                    .onFailure {
                        currentCoroutineContext().ensureActive()
                        Timber.e(it, "Failed to restore widget from backup.")
                        _state += PhotoWidgetConfigureState.Message.UserPrompt(
                            textRes = R.string.backup_feedback_restore_error,
                        )
                    }
                    .getOrNull()
            }

            else -> null
        }
    }

    private fun updateState(photoWidget: PhotoWidget, hasEdits: Boolean) {
        val resolvedAspectRatio: PhotoWidgetAspectRatio = aspectRatio ?: photoWidget.aspectRatio
        val inaccessibleDirs: Set<Uri> = photoWidgetStorage.getInaccessibleDirs(syncDirs = photoWidget.syncedDir)
        _state.update { current ->
            current.copy(
                photoWidget = photoWidget.copy(
                    aspectRatio = resolvedAspectRatio,
                    customAspectRatio = customAspectRatio ?: photoWidget.customAspectRatio,
                    cornerRadius = photoWidget.cornerRadius,
                    transparent = transparent || photoWidget.transparent,
                ),
                selectedPhoto = photoWidget.currentPhoto ?: photoWidget.photos.firstOrNull(),
                isProcessing = photoWidget.loadStage < PhotoWidgetLoadStage.CACHED_PHOTOS,
                hasEdits = hasEdits,
                isDraft = PhotoWidget.isDraftWidgetId(effectiveWidgetId),
                // New widgets are opened without an ID, only a saved draft is opened with a draft ID
                isSavedDraft = PhotoWidget.isDraftWidgetId(appWidgetId),
                inaccessibleDirs = inaccessibleDirs,
            )
        }
    }

    private fun trackEdits() {
        viewModelScope.launch {
            state.withIndex().first { (index, value) -> index > 0 && !value.hasEdits }
            _state.update { current -> current.copy(hasEdits = true) }
        }
    }

    fun importFromWidget(widgetId: Int) {
        viewModelScope.launch {
            _state.update { current -> current.copy(isProcessing = true) }

            val photoWidget: PhotoWidget? = duplicateWidget(originalAppWidgetId = widgetId)

            if (photoWidget != null) {
                updateState(photoWidget = photoWidget, hasEdits = true)
            } else {
                _state.update { current -> current.copy(isProcessing = false) }
            }
        }
    }

    /**
     * Copies the widget in [originalAppWidgetId] to the widget being configured.
     *
     * @return the copy, or null if it failed
     */
    private suspend fun duplicateWidget(originalAppWidgetId: Int): PhotoWidget? {
        return runCatching {
            duplicatePhotoWidgetUseCase(originalAppWidgetId = originalAppWidgetId, newAppWidgetId = effectiveWidgetId)
        }.onFailure {
            currentCoroutineContext().ensureActive()
            Timber.e(it, "Failed to copy widget %s", mapOf("originalAppWidgetId" to originalAppWidgetId))
            _state += PhotoWidgetConfigureState.Message.UserPrompt(
                textRes = R.string.photo_widget_configure_copy_widget_error,
            )
        }.getOrNull()
    }

    /**
     * Persists the source requested when the widget was created, so storage resolves photos for it
     * while the draft is configured. GIF still requires the keep alive service, as in [changeSource].
     */
    private suspend fun applyRequestedSource() {
        val requestedSource: PhotoWidgetSource = widgetSource ?: return

        if (requiresKeepAlive(source = requestedSource)) {
            _state += PhotoWidgetConfigureState.Message.KeepAliveRequired
            return
        }

        photoWidgetStorage.saveWidgetSource(appWidgetId = effectiveWidgetId, source = requestedSource)
    }

    private fun requiresKeepAlive(source: PhotoWidgetSource): Boolean {
        return source == PhotoWidgetSource.GIF && !userPreferencesStorage.keepAlive
    }

    fun changeSource(newSource: PhotoWidgetSource) {
        if (requiresKeepAlive(source = newSource)) {
            _state += PhotoWidgetConfigureState.Message.KeepAliveRequired
            return
        }

        viewModelScope.launch {
            photoWidgetStorage.saveWidgetSource(appWidgetId = effectiveWidgetId, source = newSource)
            photoWidgetStorage.loadWidgetPhotos(appWidgetId = effectiveWidgetId)
                .onEach { widgetPhotos ->
                    _state.update { current ->
                        current.copy(
                            photoWidget = current.photoWidget.copy(
                                source = newSource,
                                photos = widgetPhotos.current,
                                currentPhoto = widgetPhotos.current.firstOrNull(),
                                tapActions = current.photoWidget.tapActions.coerceTapActions(source = newSource),
                                text = current.photoWidget.text.coerceText(source = newSource),
                                removedPhotos = widgetPhotos.excluded,
                            ),
                            selectedPhoto = widgetPhotos.current.firstOrNull(),
                            cropQueue = emptyList(),
                        ).resetCrops(photoIds = current.cropResetPhotoIds)
                    }
                }
                .launchIn(this)
        }
    }

    fun confirmKeepAliveForGif() {
        userPreferencesStorage.keepAlive = true
        changeSource(PhotoWidgetSource.GIF)
    }

    fun setAspectRatio(
        photoWidgetAspectRatio: PhotoWidgetAspectRatio,
        customAspectRatio: PhotoWidgetCustomAspectRatio = _state.value.photoWidget.customAspectRatio,
    ) {
        viewModelScope.launch {
            val photoWidget: PhotoWidget = _state.value.photoWidget
            val currentRatio: Float? = photoWidget.aspectRatio.photoAspectRatio(photoWidget.customAspectRatio)
            val newRatio: Float? = photoWidgetAspectRatio.photoAspectRatio(customAspectRatio)

            // GIF frames are always prepared from the original photos, so there are no crops to reset
            val hasAffectedCrops: Boolean = newRatio != currentRatio &&
                photoWidget.source != PhotoWidgetSource.GIF &&
                getCroppedPhotoIds(photos = photoWidget.photos).isNotEmpty()

            if (hasAffectedCrops) {
                _state += PhotoWidgetConfigureState.Message.ConfirmCropReset(
                    aspectRatio = photoWidgetAspectRatio,
                    customAspectRatio = customAspectRatio,
                )
            } else {
                applyAspectRatio(
                    photoWidgetAspectRatio = photoWidgetAspectRatio,
                    customAspectRatio = customAspectRatio,
                )
            }
        }
    }

    fun confirmAspectRatio(message: PhotoWidgetConfigureState.Message.ConfirmCropReset, resetCrops: Boolean) {
        viewModelScope.launch {
            if (resetCrops) {
                val croppedPhotoIds: Set<String> = getCroppedPhotoIds(photos = _state.value.allPhotos)
                _state.update { current -> current.resetCrops(photoIds = croppedPhotoIds) }
            }

            applyAspectRatio(
                photoWidgetAspectRatio = message.aspectRatio,
                customAspectRatio = message.customAspectRatio,
            )
        }
    }

    private suspend fun getCroppedPhotoIds(photos: List<LocalPhoto>): Set<String> {
        return photoWidgetStorage.getCroppedPhotoIds(photos = photos.filterNot { it.cropReset })
    }

    private fun applyAspectRatio(
        photoWidgetAspectRatio: PhotoWidgetAspectRatio,
        customAspectRatio: PhotoWidgetCustomAspectRatio,
    ) {
        _state.update { current ->
            current.copy(
                photoWidget = current.photoWidget.copy(
                    aspectRatio = photoWidgetAspectRatio,
                    customAspectRatio = customAspectRatio,
                    shapeId = if (photoWidgetAspectRatio == PhotoWidgetAspectRatio.SQUARE) {
                        current.photoWidget.shapeId
                    } else {
                        PhotoWidget.DEFAULT_SHAPE_ID
                    },
                    cornerRadius = if (photoWidgetAspectRatio == PhotoWidgetAspectRatio.SQUARE ||
                        photoWidgetAspectRatio == PhotoWidgetAspectRatio.FILL_WIDGET
                    ) {
                        PhotoWidget.DEFAULT_CORNER_RADIUS
                    } else {
                        current.photoWidget.cornerRadius
                    },
                    border = if (photoWidgetAspectRatio == PhotoWidgetAspectRatio.FILL_WIDGET) {
                        PhotoWidgetBorder.None
                    } else {
                        current.photoWidget.border
                    },
                ),
            )
        }
    }

    fun photoPicked(source: List<Uri>) {
        if (source.isEmpty()) return

        viewModelScope.launch {
            state.first { !it.isProcessing }

            val currentState: PhotoWidgetConfigureState = _state.value
            if (currentState.photoWidget.cycleMode is PhotoWidgetCycleMode.AdvancedSchedule) {
                val totalSize: Int = currentState.photoWidget.photos.size + source.size
                if (totalSize > PhotoWidgetCycleMode.MAX_ADVANCED_SCHEDULE_PHOTOS) {
                    _state.update { current ->
                        current.copy(isProcessing = true) + PhotoWidgetConfigureState.Message.UserPrompt(
                            textRes = R.string.photo_widget_configure_too_many_photos_for_advanced_schedule_error,
                            textFormatArgs = arrayOf(PhotoWidgetCycleMode.MAX_ADVANCED_SCHEDULE_PHOTOS),
                        )
                    }
                    return@launch
                }
            }

            _state.update { current -> current.copy(isProcessing = true) }

            val newPhotos = source.map { uri ->
                async {
                    photoWidgetStorage.newWidgetPhoto(
                        appWidgetId = effectiveWidgetId,
                        source = uri,
                    )
                }
            }.awaitAll().filterNotNull()

            val message = ifOrNull(newPhotos.size < source.size) {
                PhotoWidgetConfigureState.Message.UserPrompt(
                    textRes = R.string.photo_widget_configure_import_error,
                )
            }

            val shouldTriggerCrop = newPhotos.isNotEmpty() && newPhotos.size <= 5

            _state.update { current ->
                current.copy(
                    isProcessing = false,
                    cropQueue = if (shouldTriggerCrop) newPhotos else emptyList(),
                ) + newPhotos + message
            }

            if (shouldTriggerCrop) {
                requestCrop(photo = newPhotos.first())
            }
        }
    }

    fun gifPicked(source: Uri?) {
        if (source == null) return

        viewModelScope.launch {
            state.first { !it.isProcessing }

            _state.update { current -> current.copy(isProcessing = true) }

            val existingPhotos = _state.value.photoWidget.photos
            if (existingPhotos.isNotEmpty()) {
                photoWidgetStorage.deletePhotos(
                    appWidgetId = effectiveWidgetId,
                    photoIds = existingPhotos.map { it.photoId },
                )
            }

            val gifFrames: GifFrames = photoWidgetStorage.newWidgetPhotosFromGif(
                appWidgetId = effectiveWidgetId,
                source = source,
            )

            val message = ifOrNull(gifFrames.frames.isEmpty()) {
                PhotoWidgetConfigureState.Message.UserPrompt(
                    textRes = R.string.photo_widget_configure_import_error,
                )
            }

            _state.update { current ->
                current.copy(
                    photoWidget = current.photoWidget.copy(gifInterval = gifFrames.interval),
                    isProcessing = false,
                ) + gifFrames.frames + message
            }
        }
    }

    fun dirPicked(source: Uri?) {
        if (source == null) return

        viewModelScope.launch {
            _state.update { current -> current.copy(isProcessing = true) }

            // Picking a synced folder again, such as to restore access to it, keeps its subfolder setting
            val syncDir: SyncDir = _state.value.photoWidget.syncedDir.firstOrNull { it.dir == source }
                ?: SyncDir(dir = source)
            val newDirPhotos: List<LocalPhoto>? = photoWidgetStorage.getNewDirPhotos(
                syncDir = syncDir,
                sorting = _state.value.photoWidget.directorySorting,
            )
            if (newDirPhotos == null) {
                _state.update { current ->
                    current.copy(isProcessing = false) + PhotoWidgetConfigureState.Message.UserPrompt(
                        textRes = R.string.photo_widget_configure_too_many_photos_error,
                    )
                }

                return@launch
            }

            val currentState: PhotoWidgetConfigureState = _state.value
            if (currentState.photoWidget.cycleMode is PhotoWidgetCycleMode.AdvancedSchedule) {
                val existingIds: Set<String> = currentState.photoWidget.photos.photoIds()
                val totalSize: Int = currentState.photoWidget.photos.size +
                    newDirPhotos.count { it.photoId !in existingIds }
                if (totalSize > PhotoWidgetCycleMode.MAX_ADVANCED_SCHEDULE_PHOTOS) {
                    _state.update { current ->
                        current.copy(isProcessing = false) + PhotoWidgetConfigureState.Message.UserPrompt(
                            textRes = R.string.photo_widget_configure_too_many_photos_for_advanced_schedule_error,
                            textFormatArgs = arrayOf(PhotoWidgetCycleMode.MAX_ADVANCED_SCHEDULE_PHOTOS),
                        )
                    }
                    return@launch
                }
            }

            photoWidgetStorage.takePersistableUriPermission(dirUri = source)

            val updatedState: PhotoWidgetConfigureState = _state.updateAndGet { current ->
                current.copy(
                    isProcessing = false,
                    cropQueue = emptyList(),
                    inaccessibleDirs = current.inaccessibleDirs - source,
                ) + syncDir + newDirPhotos
            }
            photoWidgetStorage.saveWidgetSyncedDir(
                appWidgetId = effectiveWidgetId,
                syncDirs = updatedState.photoWidget.syncedDir,
            )
        }
    }

    fun removeDir(source: Uri) {
        viewModelScope.launch {
            photoWidgetStorage.removeSyncedDir(appWidgetId = effectiveWidgetId, dirUri = source)

            reloadDirPhotos(syncedDir = _state.value.photoWidget.syncedDir.filterNot { it.dir == source })
        }
    }

    fun changeSyncDirSubdirectories(source: Uri, subdirectories: Boolean) {
        val updatedSyncedDir: Set<SyncDir> = _state.value.photoWidget.syncedDir
            .map { syncDir ->
                if (syncDir.dir == source) syncDir.copy(subdirectories = subdirectories) else syncDir
            }
            .toSet()

        // Updated eagerly so the picker reflects the choice while the photos are reloaded, and
        // persisted before reloading because the photos are resolved from the preferences.
        _state.update { current ->
            current.copy(photoWidget = current.photoWidget.copy(syncedDir = updatedSyncedDir))
        }
        photoWidgetStorage.saveWidgetSyncedDir(appWidgetId = effectiveWidgetId, syncDirs = updatedSyncedDir)

        reloadDirPhotos(syncedDir = updatedSyncedDir)
    }

    private fun reloadDirPhotos(syncedDir: Collection<SyncDir>) {
        photoWidgetStorage.loadWidgetPhotos(appWidgetId = effectiveWidgetId)
            .onEach { widgetPhotos ->
                _state.update { current ->
                    current.copy(
                        photoWidget = current.photoWidget.copy(
                            photos = widgetPhotos.current,
                            currentPhoto = widgetPhotos.current.firstOrNull(),
                            syncedDir = syncedDir.toSet(),
                            removedPhotos = widgetPhotos.excluded,
                        ),
                        // The previewed photo can be one that the source stopped including, so it
                        // is only kept while it is still part of the widget.
                        selectedPhoto = current.selectedPhoto
                            ?.takeIf { photo -> widgetPhotos.current.any { it.photoId == photo.photoId } }
                            ?: widgetPhotos.current.firstOrNull(),
                        isProcessing = false,
                        cropQueue = emptyList(),
                    ).resetCrops(photoIds = current.cropResetPhotoIds)
                }
            }
            .launchIn(viewModelScope)
    }

    fun previewPhoto(photo: LocalPhoto) {
        _state.update { current -> current.copy(selectedPhoto = photo) }
    }

    fun requestCrop(photo: LocalPhoto) {
        viewModelScope.launch {
            val (source, destination) = photoWidgetStorage.getCropSources(
                appWidgetId = effectiveWidgetId,
                localPhoto = photo,
            )

            _state.update { current ->
                current.copy(
                    photoWidget = current.photoWidget.copy(
                        photos = current.photoWidget.photos.map { it.copy(cropping = it.photoId == photo.photoId) },
                    ),
                ) + PhotoWidgetConfigureState.Message.LaunchCrop(
                    source = source,
                    destination = destination,
                    aspectRatio = current.photoWidget.aspectRatio,
                    customAspectRatio = current.photoWidget.customAspectRatio,
                )
            }
        }
    }

    fun photoCropped(cropOutputPath: String, destinationPath: String) {
        val cropping: LocalPhoto = _state.value.photoWidget.photos.firstOrNull { it.cropping } ?: return

        viewModelScope.launch {
            val saved: Boolean = photoWidgetStorage.saveCroppedPhoto(
                sourcePath = cropOutputPath,
                destinationPath = destinationPath,
            )

            if (saved) {
                updateCroppedPhoto(cropping = cropping, path = destinationPath)
            } else {
                cropCancelled()
            }
        }
    }

    private fun updateCroppedPhoto(cropping: LocalPhoto, path: String) {
        val currentTimeMillis = System.currentTimeMillis()
        val updateMatchingPhoto = { photo: LocalPhoto ->
            if (photo.photoId == cropping.photoId) {
                photo.copy(
                    croppedPhotoPath = path,
                    cropping = false,
                    cropReset = false,
                    timestamp = currentTimeMillis,
                )
            } else {
                photo
            }
        }

        _state.update { current ->
            current.mapPhotos(updateMatchingPhoto).copy(
                cropQueue = current.cropQueue.filterNot { it.photoId == cropping.photoId },
            )
        }

        val cropQueue = _state.value.cropQueue
        if (cropQueue.isNotEmpty()) {
            requestCrop(photo = cropQueue.first())
        }
    }

    fun cropCancelled() {
        _state.update { current -> current.copy(cropQueue = emptyList()) }
    }

    fun removePhoto(photo: LocalPhoto) {
        _state.update { current ->
            val removedPhoto = current.photoWidget.photos.firstOrNull { it.photoId == photo.photoId }
            val updatedPhotos = current.photoWidget.photos.filterNot { it.photoId == photo.photoId }
            val newIndex = current.photoWidget.photos.indexOfFirst { it.photoId == photo.photoId }
                .coerceAtMost(updatedPhotos.size - 1)

            val updatedCycleMode = if (current.photoWidget.cycleMode is PhotoWidgetCycleMode.AdvancedSchedule) {
                current.photoWidget.cycleMode.copy(
                    schedule = current.photoWidget.cycleMode.schedule
                        .toMutableMap()
                        .apply { remove(photo.photoId) }
                        .toMap(),
                )
            } else {
                current.photoWidget.cycleMode
            }

            current.copy(
                photoWidget = current.photoWidget.copy(
                    photos = updatedPhotos,
                    currentPhoto = if (current.photoWidget.currentPhoto?.photoId == photo.photoId) {
                        updatedPhotos.getOrNull(newIndex)
                    } else {
                        current.photoWidget.currentPhoto
                    },
                    removedPhotos = current.photoWidget.removedPhotos.let { removedPhotos ->
                        if (removedPhoto != null) removedPhotos + removedPhoto else removedPhotos
                    },
                    cycleMode = updatedCycleMode,
                ),
                selectedPhoto = if (current.selectedPhoto?.photoId == photo.photoId) {
                    updatedPhotos.getOrNull(newIndex)
                } else {
                    current.selectedPhoto
                },
            )
        }
    }

    fun restorePhoto(photo: LocalPhoto) {
        _state.update { current -> current + photo }
    }

    fun deletePhotoPermanently(photo: LocalPhoto) {
        _state.update { current ->
            current.copy(
                photoWidget = current.photoWidget.copy(
                    removedPhotos = current.photoWidget.removedPhotos.filterNot { it.photoId == photo.photoId },
                ),
            )
        }
    }

    fun moveLeft(photo: LocalPhoto) {
        move {
            val currentIndex = indexOfFirst { it.photoId == photo.photoId }
            val newIndex = currentIndex.minus(1).coerceAtLeast(0)

            add(newIndex, removeAt(currentIndex))
        }
    }

    fun moveRight(photo: LocalPhoto) {
        move {
            val currentIndex = indexOfFirst { it.photoId == photo.photoId }
            val newIndex = currentIndex.plus(1).coerceAtMost(size - 1)

            add(newIndex, removeAt(currentIndex))
        }
    }

    private fun move(moveOp: MutableList<LocalPhoto>.() -> Unit) {
        _state.update { current ->
            current.copy(
                photoWidget = current.photoWidget.copy(
                    photos = current.photoWidget.photos.toMutableList().apply(moveOp),
                ),
            )
        }
    }

    fun reorderPhotos(photos: List<LocalPhoto>) {
        _state.update { current ->
            current.copy(
                photoWidget = current.photoWidget.copy(
                    photos = photos,
                ),
            )
        }
    }

    fun cycleModeSelected(cycleMode: PhotoWidgetCycleMode) {
        _state.update { current ->
            current.copy(photoWidget = current.photoWidget.copy(cycleMode = cycleMode))
        }
    }

    fun setPhotoScheduledTime(photoId: String, time: Time) {
        var didError = false

        updateAdvancedSchedule {
            if (time in values) {
                didError = true
                return@updateAdvancedSchedule
            }

            put(photoId, time)
        }

        if (didError) {
            _state.update { current ->
                current + PhotoWidgetConfigureState.Message.UserPrompt(
                    textRes = R.string.photo_widget_configure_cycle_mode_advanced_schedule_existing_time,
                )
            }
        }
    }

    fun clearPhotoScheduledTime(photoId: String) {
        updateAdvancedSchedule {
            remove(photoId)
        }
    }

    fun applyEvenSplitSchedule() {
        _state.update { current ->
            if (current.photoWidget.cycleMode !is PhotoWidgetCycleMode.AdvancedSchedule) return

            val photos: List<LocalPhoto> = current.photoWidget.orderedPhotosForDisplay().ifEmpty { return }
            val n: Int = photos.size
            val updatedSchedule = HashMap<String, Time>(n)

            for (i in 0 until n) {
                val totalMinutes = i * 24 * 60 / n
                updatedSchedule[photos[i].photoId] = Time(hour = totalMinutes / 60, minute = totalMinutes % 60)
            }

            current.copy(
                photoWidget = current.photoWidget.copy(
                    cycleMode = current.photoWidget.cycleMode.copy(schedule = updatedSchedule),
                ),
            )
        }
    }

    private inline fun updateAdvancedSchedule(crossinline block: MutableMap<String, Time>.() -> Unit) {
        _state.update { current ->
            if (current.photoWidget.cycleMode !is PhotoWidgetCycleMode.AdvancedSchedule) return

            val cycleMode: PhotoWidgetCycleMode.AdvancedSchedule = current.photoWidget.cycleMode
            val updatedSchedule: Map<String, Time> = cycleMode.schedule.toMutableMap()
                .apply(block)
                .toMap()

            current.copy(
                photoWidget = current.photoWidget.copy(
                    cycleMode = cycleMode.copy(schedule = updatedSchedule),
                ),
            )
        }
    }

    fun saveGifFrameInterval(interval: Long) {
        _state.update { current ->
            current.copy(photoWidget = current.photoWidget.copy(gifInterval = interval))
        }
    }

    fun saveShuffle(value: Boolean) {
        _state.update { current ->
            current.copy(photoWidget = current.photoWidget.copy(shuffle = value))
        }
    }

    fun saveSorting(sorting: DirectorySorting) {
        viewModelScope.launch {
            val updatedPhotos: List<LocalPhoto> = withContext(Dispatchers.Default) {
                _state.value.photoWidget.photos.let { photos ->
                    when (sorting) {
                        DirectorySorting.NEWEST_FIRST -> photos.sortedByDescending { it.timestamp }
                        DirectorySorting.OLDEST_FIRST -> photos.sortedBy { it.timestamp }
                    }
                }
            }

            _state.update { current ->
                current.copy(
                    photoWidget = current.photoWidget.copy(
                        photos = updatedPhotos,
                        directorySorting = sorting,
                    ),
                )
            }
        }
    }

    fun screenSaverChanged(screenSaver: PhotoWidgetScreenSaver) {
        _state.update { current ->
            current.copy(photoWidget = current.photoWidget.copy(screenSaver = screenSaver))
        }
    }

    fun tapActionSelected(tapActions: PhotoWidgetTapActions) {
        _state.update { current ->
            current.copy(photoWidget = current.photoWidget.copy(tapActions = tapActions))
        }
    }

    fun shapeSelected(shapeId: String) {
        _state.update { current ->
            current.copy(photoWidget = current.photoWidget.copy(shapeId = shapeId))
        }
    }

    fun shapeRotationSelected(shapeRotation: Int) {
        _state.update { current ->
            current.copy(photoWidget = current.photoWidget.copy(shapeRotation = shapeRotation))
        }
    }

    fun cornerRadiusSelected(cornerRadius: Int) {
        _state.update { current ->
            current.copy(photoWidget = current.photoWidget.copy(cornerRadius = cornerRadius))
        }
    }

    fun borderSelected(border: PhotoWidgetBorder) {
        _state.update { current ->
            current.copy(photoWidget = current.photoWidget.copy(border = border))
        }
    }

    fun opacitySelected(opacity: Float) {
        _state.update { current ->
            current.copy(
                photoWidget = current.photoWidget.copy(
                    colors = current.photoWidget.colors.copy(opacity = opacity),
                ),
            )
        }
    }

    fun saturationSelected(saturation: Float) {
        _state.update { current ->
            current.copy(
                photoWidget = current.photoWidget.copy(
                    colors = current.photoWidget.colors.copy(saturation = saturation),
                ),
            )
        }
    }

    fun brightnessSelected(brightness: Float) {
        _state.update { current ->
            current.copy(
                photoWidget = current.photoWidget.copy(
                    colors = current.photoWidget.colors.copy(brightness = brightness),
                ),
            )
        }
    }

    fun offsetSelected(horizontalOffset: Int, verticalOffset: Int) {
        _state.update { current ->
            current.copy(
                photoWidget = current.photoWidget.copy(
                    horizontalOffset = horizontalOffset,
                    verticalOffset = verticalOffset,
                ),
            )
        }
    }

    fun paddingSelected(padding: Int) {
        _state.update { current ->
            current.copy(
                photoWidget = current.photoWidget.copy(
                    padding = padding,
                ),
            )
        }
    }

    fun photoWidgetTextChanged(photoWidgetText: PhotoWidgetText) {
        _state.update { current ->
            current.copy(
                photoWidget = current.photoWidget.copy(
                    text = photoWidgetText,
                ),
            )
        }
    }

    fun customFontPicked(source: Uri?) {
        if (source == null) return

        viewModelScope.launch {
            _state.update { current -> current.copy(isProcessing = true) }

            val font: PhotoWidgetTextFont? = photoWidgetStorage.newWidgetFont(
                appWidgetId = effectiveWidgetId,
                source = source,
            )

            _state.update { current ->
                val text: PhotoWidgetText = current.photoWidget.text

                when {
                    font == null -> {
                        current.copy(isProcessing = false) + PhotoWidgetConfigureState.Message.UserPrompt(
                            textRes = R.string.photo_widget_configure_text_font_custom_error,
                        )
                    }

                    text !is PhotoWidgetText.None -> {
                        current.copy(
                            photoWidget = current.photoWidget.copy(text = text.copyStyle(font = font)),
                            isProcessing = false,
                        )
                    }

                    else -> current.copy(isProcessing = false)
                }
            }
        }
    }

    fun addNewWidget() {
        val currentState = _state.value

        // Transparent widgets have no photos by design, so the empty-photo checks don't apply.
        val requiresPhotos: Boolean = !currentState.photoWidget.transparent

        when {
            // Without photos there's no widget
            requiresPhotos && currentState.photoWidget.photos.isEmpty() && currentState.isDraft -> {
                _state += PhotoWidgetConfigureState.Message.CancelWidget
            }

            requiresPhotos && currentState.photoWidget.photos.isEmpty() -> {
                _state += PhotoWidgetConfigureState.Message.UserPrompt(
                    textRes = R.string.photo_widget_configure_missing_photos_error,
                )
            }

            // The user started configuring from within the app, request to pin, but they might cancel
            currentState.isDraft -> {
                scope.launch {
                    if (currentState.photoWidget.source == PhotoWidgetSource.GIF) {
                        _state.update { current -> current.copy(isProcessing = true) }

                        prepareGifPhotosUseCase(appWidgetId = effectiveWidgetId, photoWidget = currentState.photoWidget)
                    }

                    pinningCache.populate(pendingWidget = currentState.photoWidget, draftWidgetId = effectiveWidgetId)

                    _state.update { current ->
                        current.copy(isProcessing = false) +
                            PhotoWidgetConfigureState.Message.RequestPin(transparent = current.photoWidget.transparent)
                    }
                }
            }

            // The user started configuring from the home screen, it will be added automatically
            else -> {
                scope.launch {
                    _state.update { current -> current.copy(isProcessing = true) }

                    if (currentState.photoWidget.source == PhotoWidgetSource.GIF) {
                        prepareGifPhotosUseCase(appWidgetId = appWidgetId, photoWidget = currentState.photoWidget)
                    }

                    withContext(NonCancellable) {
                        savePhotoWidgetUseCase(
                            draftWidgetId = effectiveWidgetId,
                            appWidgetId = appWidgetId,
                            photoWidget = currentState.photoWidget,
                        )
                    }

                    _state.update { current ->
                        current.copy(isProcessing = false) +
                            PhotoWidgetConfigureState.Message.AddWidget(
                                appWidgetId = appWidgetId,
                                transparent = current.photoWidget.transparent,
                            )
                    }
                }
            }
        }
    }

    fun widgetAdded(addedWidgetId: Int) {
        val restoredId: Int = restoreFromId ?: return

        // The restored widget replaces the original, including as the screen saver source
        if (userPreferencesStorage.screenSaverWidgetId == restoredId) {
            userPreferencesStorage.screenSaverWidgetId = addedWidgetId
        }

        scope.launch {
            withContext(NonCancellable) {
                photoWidgetStorage.deleteWidgetData(appWidgetId = restoredId)
            }
        }
    }

    fun saveDraft() {
        scope.launch {
            _state.update { current -> current.copy(isProcessing = true) }

            withContext(NonCancellable) {
                savePhotoWidgetUseCase(
                    draftWidgetId = effectiveWidgetId,
                    appWidgetId = effectiveWidgetId,
                    photoWidget = state.value.photoWidget,
                )
            }

            _state.update { current ->
                current.copy(isProcessing = false) + PhotoWidgetConfigureState.Message.DraftSaved
            }
        }
    }

    fun discardDraft() {
        scope.launch {
            withContext(NonCancellable) {
                photoWidgetStorage.deleteWidgetData(appWidgetId = effectiveWidgetId)
            }
        }
    }

    fun pinRequestFailed() {
        pinningCache.clear()
    }

    fun messageHandled(message: PhotoWidgetConfigureState.Message) {
        _state -= message
    }
}
