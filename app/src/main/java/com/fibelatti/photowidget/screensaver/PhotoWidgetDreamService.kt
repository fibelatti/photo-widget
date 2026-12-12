package com.fibelatti.photowidget.screensaver

import android.service.dreams.DreamService
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.fibelatti.photowidget.preferences.UserPreferences
import com.fibelatti.photowidget.preferences.UserPreferencesStorage
import com.fibelatti.ui.theme.ExtendedTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Shows the photos of the widget selected in [ScreenSaverSettingsActivity] while the system screen
 * saver is on.
 *
 * [DreamService] provides no lifecycle or saved state owner, which Compose requires, so the service
 * acts as both: it is resumed while dreaming, which is also when the photos are collected.
 */
@AndroidEntryPoint
class PhotoWidgetDreamService : DreamService(), SavedStateRegistryOwner, LifecycleOwner {

    @Inject
    lateinit var loadScreenSaverPhotosUseCase: LoadScreenSaverPhotosUseCase

    @Inject
    lateinit var userPreferencesStorage: UserPreferencesStorage

    private val savedStateRegistryController: SavedStateRegistryController = SavedStateRegistryController.create(this)

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    override val lifecycle: Lifecycle
        field: LifecycleRegistry = LifecycleRegistry(this)

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(savedState = null)
        lifecycle.currentState = Lifecycle.State.CREATED
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()

        isInteractive = false
        isFullscreen = true
        isScreenBright = true

        val decorView: View = window.decorView
        decorView.setViewTreeLifecycleOwner(this)
        decorView.setViewTreeSavedStateRegistryOwner(this)

        setContentView(
            ComposeView(this).apply {
                setContent { DreamContent() }
            },
        )
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        lifecycle.currentState = Lifecycle.State.RESUMED
    }

    override fun onDreamingStopped() {
        lifecycle.currentState = Lifecycle.State.CREATED
        super.onDreamingStopped()
    }

    override fun onDestroy() {
        // The platform stops the dream from `super.onDestroy()` if it is still running, which moves the
        // lifecycle back to CREATED, so it can only be destroyed afterwards.
        super.onDestroy()
        lifecycle.currentState = Lifecycle.State.DESTROYED
    }

    @Composable
    private fun DreamContent() {
        val state: ScreenSaverState by remember { loadScreenSaverPhotosUseCase() }
            .collectAsStateWithLifecycle(initialValue = ScreenSaverState.Loading)

        val userPreferences: UserPreferences by userPreferencesStorage.userPreferences.collectAsStateWithLifecycle()

        ExtendedTheme(
            darkTheme = true,
            dynamicColor = userPreferences.dynamicColors,
            useTrueBlack = userPreferences.useTrueBlack,
        ) {
            ScreenSaverScreen(state = state)
        }
    }
}
