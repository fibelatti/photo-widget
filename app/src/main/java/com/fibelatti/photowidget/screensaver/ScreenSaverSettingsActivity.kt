package com.fibelatti.photowidget.screensaver

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fibelatti.photowidget.platform.AppTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Lets the user choose which widget [PhotoWidgetDreamService] shows.
 */
@AndroidEntryPoint
class ScreenSaverSettingsActivity : AppCompatActivity() {

    private val viewModel: ScreenSaverSettingsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            AppTheme {
                val state: ScreenSaverSettingsViewModel.State by viewModel.state.collectAsStateWithLifecycle()

                ScreenSaverSettingsScreen(
                    state = state,
                    onNavClick = ::finish,
                    onWidgetSelect = viewModel::selectWidget,
                )
            }
        }
    }

    companion object {

        fun newIntent(context: Context): Intent {
            return Intent(context, ScreenSaverSettingsActivity::class.java)
        }
    }
}
