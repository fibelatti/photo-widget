package com.fibelatti.photowidget.configure

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fibelatti.photowidget.R
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetScreenSaver
import com.fibelatti.photowidget.model.PhotoWidgetSource
import com.fibelatti.photowidget.model.ScreenSaverBackground
import com.fibelatti.photowidget.model.ScreenSaverClock
import com.fibelatti.photowidget.model.screenSaverBackground
import com.fibelatti.photowidget.model.screenSaverViewOriginalPhoto
import com.fibelatti.photowidget.screensaver.ScreenSaverClockSample
import com.fibelatti.photowidget.screensaver.canShowInScreenSaver
import com.fibelatti.photowidget.ui.InformationalPanel
import com.fibelatti.ui.component.AppSheetState
import com.fibelatti.ui.component.BooleanListItem
import com.fibelatti.ui.component.PickerListItem
import com.fibelatti.ui.component.SegmentedColumn
import com.fibelatti.ui.component.rememberAppSheetState
import com.fibelatti.ui.preview.PreviewAll
import com.fibelatti.ui.theme.ExtendedTheme

private const val CLOCK_SAMPLE_TEXT = "12:45"

/** Width of the clock previews, in dp. Their height follows the shape of the screen. */
private const val CLOCK_PREVIEW_WIDTH: Int = 140

@Composable
fun PhotoWidgetConfigureScreenSaverTab(
    viewModel: PhotoWidgetConfigureViewModel,
    modifier: Modifier = Modifier,
) {
    val state: PhotoWidgetConfigureState by viewModel.state.collectAsStateWithLifecycle()

    PhotoWidgetConfigureScreenSaverTab(
        photoWidget = state.photoWidget,
        // Checked once the photos are loaded, so the warning doesn't flash while loading
        showUnavailableWarning = !state.isProcessing &&
            !state.photoWidget.canShowInScreenSaver(photoCount = state.photoWidget.photos.size),
        onScreenSaverChange = viewModel::screenSaverChanged,
        modifier = modifier,
    )
}

@Composable
fun PhotoWidgetConfigureScreenSaverTab(
    photoWidget: PhotoWidget,
    showUnavailableWarning: Boolean,
    onScreenSaverChange: (PhotoWidgetScreenSaver) -> Unit,
    modifier: Modifier = Modifier,
) {
    val screenSaver: PhotoWidgetScreenSaver = photoWidget.screenSaver
    val clock: ScreenSaverClock = screenSaver.clock
    val background: ScreenSaverBackground = photoWidget.screenSaverBackground
    val onClockChange: (ScreenSaverClock) -> Unit = { newValue: ScreenSaverClock ->
        onScreenSaverChange(screenSaver.copy(clock = newValue))
    }

    val backgroundSheetState: AppSheetState = rememberAppSheetState()
    val clockColorSheetState: AppSheetState = rememberAppSheetState()
    val clockFontSheetState: AppSheetState = rememberAppSheetState()
    val clockSizeSheetState: AppSheetState = rememberAppSheetState()
    val clockOffsetSheetState: AppSheetState = rememberAppSheetState()

    val isGoogleFontsAvailable: Boolean = rememberIsGoogleFontsAvailable()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        AnimatedVisibility(
            visible = showUnavailableWarning,
            modifier = Modifier.fillMaxWidth(),
        ) {
            InformationalPanel(
                text = stringResource(R.string.screen_saver_settings_widget_unavailable_warning),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
            )
        }

        SegmentedColumn {
            item(visible = photoWidget.source != PhotoWidgetSource.GIF) { shape: Shape ->
                BooleanListItem(
                    headlineText = stringResource(R.string.photo_widget_configure_tap_action_view_original_photo),
                    currentValue = photoWidget.screenSaverViewOriginalPhoto,
                    onValueChange = { newValue: Boolean ->
                        onScreenSaverChange(screenSaver.copy(viewOriginalPhoto = newValue))
                    },
                    shape = shape,
                )
            }

            item { shape: Shape ->
                PickerListItem(
                    headlineText = stringResource(R.string.photo_widget_configure_tap_action_viewer_background_color),
                    currentValue = when (background) {
                        is ScreenSaverBackground.MatchPhoto -> {
                            stringResource(R.string.screen_saver_settings_background_match_photo)
                        }

                        is ScreenSaverBackground.Color -> "#${background.colorHex.toUpperCase(LocalLocale.current)}"
                    },
                    onClick = backgroundSheetState::showBottomSheet,
                    shape = shape,
                )
            }

            item { shape: Shape ->
                BooleanListItem(
                    headlineText = stringResource(R.string.screen_saver_settings_show_clock),
                    currentValue = clock.enabled,
                    onValueChange = { newValue: Boolean -> onClockChange(clock.copy(enabled = newValue)) },
                    shape = shape,
                )
            }

            item(key = "clock_color", visible = clock.enabled) { shape: Shape ->
                PickerListItem(
                    headlineText = stringResource(R.string.photo_widget_configure_text_color),
                    currentValue = clock.color.displayValue(),
                    onClick = clockColorSheetState::showBottomSheet,
                    shape = shape,
                )
            }

            item(key = "clock_font", visible = clock.enabled) { shape: Shape ->
                PickerListItem(
                    headlineText = stringResource(R.string.photo_widget_configure_text_font),
                    currentValue = clock.font.displayValue(),
                    onClick = clockFontSheetState::showBottomSheet,
                    shape = shape,
                )
            }

            item(key = "clock_size", visible = clock.enabled) { shape: Shape ->
                PickerListItem(
                    headlineText = stringResource(R.string.photo_widget_configure_text_size),
                    currentValue = clock.size.toString(),
                    onClick = clockSizeSheetState::showBottomSheet,
                    shape = shape,
                )
            }

            item(key = "clock_offset", visible = clock.enabled) { shape: Shape ->
                PickerListItem(
                    headlineText = stringResource(R.string.photo_widget_configure_text_vertical_offset),
                    currentValue = "${stringResource(clock.position.label)} (${clock.verticalOffset})",
                    onClick = clockOffsetSheetState::showBottomSheet,
                    shape = shape,
                )
            }
        }
    }

    // region Sheets
    PhotoWidgetViewerBackgroundColorBottomSheet(
        sheetState = backgroundSheetState,
        currentColorHex = (background as? ScreenSaverBackground.Color)?.colorHex,
        onApplyClick = { newValue: String ->
            onScreenSaverChange(screenSaver.copy(background = ScreenSaverBackground.Color(colorHex = newValue)))
        },
        onResetClick = { onScreenSaverChange(screenSaver.copy(background = ScreenSaverBackground.MatchPhoto)) },
        resetLabel = R.string.screen_saver_settings_background_match_photo,
    )

    PhotoWidgetTextColorPicker(
        appSheetState = clockColorSheetState,
        currentValue = clock.color,
        font = clock.font,
        onApplyClick = { newValue -> onClockChange(clock.copy(color = newValue)) },
    )

    PhotoWidgetTextFontPicker(
        appSheetState = clockFontSheetState,
        currentValue = clock.font,
        text = CLOCK_SAMPLE_TEXT,
        isGoogleFontsAvailable = isGoogleFontsAvailable,
        onOptionSelect = { newValue -> onClockChange(clock.copy(font = newValue)) },
        onChooseCustomFontClick = null,
    )

    PhotoWidgetTextSizePicker(
        appSheetState = clockSizeSheetState,
        currentValue = clock.size,
        onApplyClick = { newValue -> onClockChange(clock.copy(size = newValue)) },
        sizeRange = ScreenSaverClock.SIZE_RANGE,
        preview = { size: Int ->
            ScreenSaverClockSample(
                clock = clock.copy(size = size),
                modifier = Modifier.width(CLOCK_PREVIEW_WIDTH.dp),
            )
        },
    )

    PhotoWidgetVerticalOffsetPicker(
        appSheetState = clockOffsetSheetState,
        currentPosition = clock.position,
        currentOffset = clock.verticalOffset,
        onApplyClick = { newPosition, newOffset ->
            onClockChange(clock.copy(position = newPosition, verticalOffset = newOffset))
        },
        offsetRange = ScreenSaverClock.VERTICAL_OFFSET_RANGE,
        preview = { position, offset ->
            ScreenSaverClockSample(
                clock = clock.copy(position = position, verticalOffset = offset),
                modifier = Modifier.width(CLOCK_PREVIEW_WIDTH.dp),
            )
        },
    )
    // endregion Sheets
}

// region Previews
@PreviewAll
@Composable
private fun PhotoWidgetConfigureScreenSaverTabPreview() {
    ExtendedTheme {
        PhotoWidgetConfigureScreenSaverTab(
            photoWidget = PhotoWidget(
                screenSaver = PhotoWidgetScreenSaver(clock = ScreenSaverClock(enabled = true)),
            ),
            showUnavailableWarning = true,
            onScreenSaverChange = {},
            modifier = Modifier.safeDrawingPadding(),
        )
    }
}
// endregion Previews
