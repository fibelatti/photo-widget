package com.fibelatti.photowidget.configure

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.graphics.drawable.toDrawable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.fibelatti.photowidget.R
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetCustomAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetCycleMode
import com.fibelatti.photowidget.model.PhotoWidgetSource
import com.fibelatti.photowidget.platform.AppTheme
import com.fibelatti.photowidget.platform.KeepAliveService
import com.fibelatti.photowidget.platform.isForeignContentUri
import com.fibelatti.photowidget.platform.setIdentifierCompat
import com.fibelatti.photowidget.platform.showMaterialAlertDialog
import com.fibelatti.photowidget.widget.PhotoWidgetProvider
import com.fibelatti.photowidget.widget.TransparentWidgetProvider
import com.fibelatti.photowidget.widget.WidgetProviders
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import timber.log.Timber

@AndroidEntryPoint
class PhotoWidgetConfigureActivity : AppCompatActivity() {

    @Inject
    lateinit var widgetProviders: WidgetProviders

    private val viewModel: PhotoWidgetConfigureViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Set the result to "CANCELED". This will cause the widget host to cancel
        // out of the widget placement if the user presses the back button.
        setResult(RESULT_CANCELED)

        // Let the system composite the real wallpaper (including live wallpapers) behind the
        // window so the widget preview can be shown directly on top of it. A transparent window
        // background is required, otherwise the opaque windowBackground paints over the wallpaper.
        // Only the preview area is left transparent; every other screen keeps an opaque background.
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())

        // When launched by the system widget picker there is no `transparent` extra, only the bound
        // provider tells us the widget type. Detect it here, before the ViewModel reads the intent.
        // Other cases (e.g. restoring a deleted widget) are resolved by the ViewModel itself.
        if (!intent.transparent && intent.appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            val boundProvider: String? = AppWidgetManager.getInstance(this)
                .getAppWidgetInfo(intent.appWidgetId)?.provider?.className
            if (boundProvider == TransparentWidgetProvider::class.java.name) {
                intent.transparent = true
            }
        }

        setContent {
            AppTheme {
                val state: PhotoWidgetConfigureState by viewModel.state.collectAsStateWithLifecycle()

                PhotoWidgetConfigureScreen(
                    viewModel = viewModel,
                    isUpdating = intent.appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID,
                    onBack = ::handleBackPress,
                )

                SideEffect(state.messages) {
                    state.messages.firstOrNull()?.let(::handleMessage)
                }
            }
        }

        // The pinned callback can arrive while the launcher is in front and this activity is stopped,
        // so this must keep collecting until the activity is destroyed.
        lifecycleScope.launch {
            widgetPinned.collect { appWidgetId: Int ->
                Timber.i("Widget pinned %s", mapOf("appWidgetId" to appWidgetId))

                Toast.makeText(
                    /* context = */ this@PhotoWidgetConfigureActivity,
                    /* resId = */ R.string.photo_widget_configure_widget_pinned,
                    /* duration = */ Toast.LENGTH_SHORT,
                ).show()

                widgetAdded(appWidgetId = appWidgetId)
            }
        }

        checkIntent()
    }

    private fun checkIntent() {
        intent.sharedPhotos
            ?.filter { uri: Uri -> uri.isForeignContentUri(context = this) }
            ?.let(viewModel::photoPicked)
    }

    private fun handleBackPress() {
        val stateValue: PhotoWidgetConfigureState = viewModel.state.value
        when {
            stateValue.isDraft && stateValue.hasEdits -> showSaveDraftDialog()

            stateValue.hasEdits -> showExitConfirmationDialog()

            else -> {
                if (stateValue.isDraft && !stateValue.isSavedDraft) {
                    viewModel.discardDraft()
                }
                finish()
            }
        }
    }

    private fun showSaveDraftDialog() {
        showMaterialAlertDialog {
            setMessage(R.string.photo_widget_configure_save_draft_prompt)
            setPositiveButton(R.string.photo_widget_action_yes) { _, _ ->
                viewModel.saveDraft()
            }
            setNegativeButton(R.string.photo_widget_action_no) { _, _ ->
                viewModel.discardDraft()
                finish()
            }
        }
    }

    private fun showExitConfirmationDialog() {
        showMaterialAlertDialog {
            setMessage(
                if (intent.restoreFromId != null || intent.backupWidget != null) {
                    R.string.photo_widget_configure_navigate_back_warning_restore
                } else {
                    R.string.photo_widget_configure_navigate_back_warning
                },
            )
            setPositiveButton(R.string.photo_widget_action_yes) { _, _ ->
                finish()
            }
            setNegativeButton(R.string.photo_widget_action_no) { _, _ -> }
        }
    }

    private fun handleMessage(message: PhotoWidgetConfigureState.Message) {
        when (message) {
            is PhotoWidgetConfigureState.Message.UserPrompt -> {
                showMaterialAlertDialog {
                    if (message.textFormatArgs.isEmpty()) {
                        setMessage(message.textRes)
                    } else {
                        setMessage(getString(message.textRes, *message.textFormatArgs))
                    }
                    setPositiveButton(message.buttonRes) { _, _ -> }
                    setOnDismissListener { viewModel.messageHandled(message = message) }
                }
            }

            is PhotoWidgetConfigureState.Message.LaunchCrop -> {
                // Do nothing, handled by PhotoWidgetConfigureScreen
            }

            is PhotoWidgetConfigureState.Message.ConfirmCropReset -> {
                showMaterialAlertDialog {
                    setMessage(R.string.photo_widget_configure_reset_crops_prompt)
                    setPositiveButton(R.string.photo_widget_configure_reset_crops_action_reset) { _, _ ->
                        viewModel.confirmAspectRatio(message = message, resetCrops = true)
                    }
                    setNegativeButton(R.string.photo_widget_configure_reset_crops_action_keep) { _, _ ->
                        viewModel.confirmAspectRatio(message = message, resetCrops = false)
                    }
                    setNeutralButton(R.string.photo_widget_action_cancel) { _, _ -> }
                    setOnDismissListener { viewModel.messageHandled(message = message) }
                }
            }

            is PhotoWidgetConfigureState.Message.RequestPin -> {
                requestPin(transparent = message.transparent)
                viewModel.messageHandled(message = message)
            }

            is PhotoWidgetConfigureState.Message.AddWidget -> {
                addNewWidget(appWidgetId = message.appWidgetId, transparent = message.transparent)
                viewModel.messageHandled(message = message)
            }

            is PhotoWidgetConfigureState.Message.CancelWidget -> {
                viewModel.discardDraft()
                viewModel.messageHandled(message = message)
                finish()
            }

            is PhotoWidgetConfigureState.Message.DraftSaved -> {
                viewModel.messageHandled(message = message)
                finish()
            }

            is PhotoWidgetConfigureState.Message.KeepAliveRequired -> {
                showMaterialAlertDialog {
                    setMessage(R.string.photo_widget_keep_alive_service_required_for_gif)
                    setPositiveButton(R.string.photo_widget_action_continue) { _, _ ->
                        viewModel.confirmKeepAliveForGif()
                        KeepAliveService.tryStart(this@PhotoWidgetConfigureActivity)
                    }
                    setNegativeButton(R.string.photo_widget_action_cancel) { _, _ -> }
                    setOnDismissListener { viewModel.messageHandled(message = message) }
                }
            }

            is PhotoWidgetConfigureState.Message.AdvancedScheduleCoerced -> {
                showMaterialAlertDialog {
                    setMessage(
                        getString(
                            R.string.photo_widget_configure_cycle_mode_advanced_schedule_coerced,
                            PhotoWidgetCycleMode.MAX_ADVANCED_SCHEDULE_PHOTOS,
                        ),
                    )
                    setPositiveButton(R.string.photo_widget_action_got_it) { _, _ -> }
                    setOnDismissListener { viewModel.messageHandled(message = message) }
                }
            }
        }
    }

    private fun addNewWidget(appWidgetId: Int, transparent: Boolean) {
        widgetAdded(appWidgetId = appWidgetId)
        if (transparent) {
            widgetProviders.updateTransparentWidget(appWidgetId = appWidgetId)
        } else {
            widgetProviders.updatePhotoWidget(appWidgetId = appWidgetId)
        }
    }

    private fun widgetAdded(appWidgetId: Int) {
        viewModel.widgetAdded(addedWidgetId = appWidgetId)

        val resultValue = Intent().apply {
            this.appWidgetId = appWidgetId
        }

        setResult(RESULT_OK, resultValue)

        finish()
    }

    private fun requestPin(transparent: Boolean) {
        if (lifecycle.currentState != Lifecycle.State.RESUMED) {
            return
        }

        val callbackIntent = Intent(this, PhotoWidgetPinnedReceiver::class.java).apply {
            setIdentifierCompat("$PIN_REQUEST_CODE")
        }
        val successCallback = PendingIntent.getBroadcast(
            /* context = */ this,
            /* requestCode = */ PIN_REQUEST_CODE,
            /* intent = */ callbackIntent,
            /* flags = */ PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val provider: Class<*> = if (transparent) {
            TransparentWidgetProvider::class.java
        } else {
            PhotoWidgetProvider::class.java
        }

        Timber.d("Invoking AppWidgetManager#requestPinAppWidget")
        try {
            AppWidgetManager.getInstance(this).requestPinAppWidget(
                /* provider = */ ComponentName(this, provider),
                /* extras = */ null,
                /* successCallback = */ successCallback,
            )
        } catch (e: RuntimeException) {
            // Some OEM builds report pinning as supported but fail inside the system service, e.g.
            // ZTE's ShortcutService hook dereferences a ShortcutInfo that is null for widget requests.
            Timber.e(e, "AppWidgetManager#requestPinAppWidget failed")
            viewModel.pinRequestFailed()

            showMaterialAlertDialog {
                setTitle(R.string.photo_widget_home_pinning_not_supported_title)
                setMessage(R.string.photo_widget_home_pinning_not_supported_message)
                setPositiveButton(R.string.photo_widget_action_got_it) { _, _ -> }
            }
        }
    }

    companion object {

        private const val PIN_REQUEST_CODE = 1001

        /**
         * Emits the ID of a widget that was pinned. There is no replay so that a stale event can't
         * finish an activity opened later.
         */
        private val widgetPinned: MutableSharedFlow<Int> = MutableSharedFlow()

        suspend fun notifyWidgetPinned(appWidgetId: Int) {
            widgetPinned.emit(appWidgetId)
        }

        fun newWidgetIntent(
            context: Context,
            aspectRatio: PhotoWidgetAspectRatio? = null,
            customAspectRatio: PhotoWidgetCustomAspectRatio? = null,
            source: PhotoWidgetSource? = null,
            sharedPhotos: List<Uri>? = null,
        ): Intent {
            return Intent(context, PhotoWidgetConfigureActivity::class.java).apply {
                if (aspectRatio != null) this.aspectRatio = aspectRatio
                if (customAspectRatio != null) this.customAspectRatio = customAspectRatio
                if (source != null) this.widgetSource = source
                if (sharedPhotos != null) this.sharedPhotos = sharedPhotos
            }
        }

        fun newTransparentWidgetIntent(context: Context): Intent {
            return Intent(context, PhotoWidgetConfigureActivity::class.java).apply {
                this.transparent = true
            }
        }

        fun editWidgetIntent(context: Context, appWidgetId: Int): Intent {
            return Intent(context, PhotoWidgetConfigureActivity::class.java).apply {
                setIdentifierCompat("$appWidgetId")
                this.appWidgetId = appWidgetId
            }
        }

        fun duplicateWidgetIntent(context: Context, appWidgetId: Int): Intent {
            return Intent(context, PhotoWidgetConfigureActivity::class.java).apply {
                this.duplicateFromId = appWidgetId
            }
        }

        fun restoreWidgetIntent(context: Context, appWidgetId: Int): Intent {
            return Intent(context, PhotoWidgetConfigureActivity::class.java).apply {
                this.restoreFromId = appWidgetId
            }
        }

        fun importWidgetIntent(context: Context, photoWidget: PhotoWidget): Intent {
            return Intent(context, PhotoWidgetConfigureActivity::class.java).apply {
                this.backupWidget = photoWidget
            }
        }
    }
}
