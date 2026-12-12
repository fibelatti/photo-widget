package com.fibelatti.photowidget.screensaver

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetLoadStage
import com.fibelatti.photowidget.preferences.UserPreferencesStorage
import com.fibelatti.photowidget.widget.LoadPhotoWidgetUseCase
import com.fibelatti.photowidget.widget.data.PhotoWidgetStorage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class ScreenSaverSettingsViewModel @Inject constructor(
    private val photoWidgetStorage: PhotoWidgetStorage,
    private val loadPhotoWidgetUseCase: LoadPhotoWidgetUseCase,
    private val userPreferencesStorage: UserPreferencesStorage,
) : ViewModel() {

    private val selectedWidgetId: MutableStateFlow<Int> = MutableStateFlow(userPreferencesStorage.screenSaverWidgetId)

    private val eligibleWidgets: Flow<List<Pair<Int, PhotoWidget>>> = photoWidgetStorage.getKnownWidgetIds()
        .mapLatest { ids: List<Int> ->
            ids.mapNotNull { id: Int ->
                loadEligibleWidget(appWidgetId = id)?.let { widget -> id to widget }
            }
        }

    val state: StateFlow<State> = combine(selectedWidgetId, eligibleWidgets) { selectedId, widgets ->
        State(selectedWidgetId = selectedId, widgets = widgets, isLoading = false)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = State(selectedWidgetId = selectedWidgetId.value),
    )

    fun selectWidget(appWidgetId: Int) {
        userPreferencesStorage.screenSaverWidgetId = appWidgetId
        selectedWidgetId.value = appWidgetId
    }

    private suspend fun loadEligibleWidget(appWidgetId: Int): PhotoWidget? {
        // The current photo is enough to preview the widget, the count avoids loading every photo
        val widget: PhotoWidget = loadPhotoWidgetUseCase(appWidgetId = appWidgetId)
            .firstOrNull { it.loadStage >= PhotoWidgetLoadStage.CURRENT_PHOTO }
            ?: return null
        val photoCount: Int = photoWidgetStorage.getWidgetPhotoCountEstimate(appWidgetId = appWidgetId)

        return ifOrNull(widget.canShowInScreenSaver(photoCount)) { widget }
    }

    data class State(
        val selectedWidgetId: Int,
        val widgets: List<Pair<Int, PhotoWidget>> = emptyList(),
        val isLoading: Boolean = true,
    )
}
