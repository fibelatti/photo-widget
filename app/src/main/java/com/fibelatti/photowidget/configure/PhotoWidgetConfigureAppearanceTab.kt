package com.fibelatti.photowidget.configure

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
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
import com.fibelatti.photowidget.model.LocalPhoto
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetBorder
import com.fibelatti.photowidget.model.PhotoWidgetColors
import com.fibelatti.photowidget.model.PhotoWidgetShapeBuilder
import com.fibelatti.photowidget.model.PhotoWidgetShapeRotation
import com.fibelatti.photowidget.platform.formatPercent
import com.fibelatti.photowidget.platform.formatRangeValue
import com.fibelatti.photowidget.ui.ShapeListItem
import com.fibelatti.ui.component.AppBottomSheet
import com.fibelatti.ui.component.AppSheetState
import com.fibelatti.ui.component.PickerListItem
import com.fibelatti.ui.component.SegmentedColumn
import com.fibelatti.ui.component.SelectionDialogBottomSheet
import com.fibelatti.ui.component.SelectionDialogBottomSheetMode
import com.fibelatti.ui.component.rememberAppSheetState
import com.fibelatti.ui.preview.PreviewAll
import com.fibelatti.ui.theme.ExtendedTheme

@Composable
fun PhotoWidgetConfigureAppearanceTab(
    viewModel: PhotoWidgetConfigureViewModel,
    modifier: Modifier = Modifier,
) {
    val state: PhotoWidgetConfigureState by viewModel.state.collectAsStateWithLifecycle()

    val aspectRatioPickerSheetState: AppSheetState = rememberAppSheetState()
    val customAspectRatioPickerSheetState: AppSheetState = rememberAppSheetState()
    val shapePickerSheetState: AppSheetState = rememberAppSheetState()
    val shapeRotationPickerSheetState: AppSheetState = rememberAppSheetState()
    val cornerRadiusPickerSheetState: AppSheetState = rememberAppSheetState()
    val borderPickerSheetState: AppSheetState = rememberAppSheetState()
    val opacityPickerSheetState: AppSheetState = rememberAppSheetState()
    val saturationPickerSheetState: AppSheetState = rememberAppSheetState()
    val brightnessPickerSheetState: AppSheetState = rememberAppSheetState()
    val offsetPickerSheetState: AppSheetState = rememberAppSheetState()
    val paddingPickerSheetState: AppSheetState = rememberAppSheetState()

    PhotoWidgetConfigureAppearanceTab(
        photoWidget = state.photoWidget,
        onAspectRatioClick = aspectRatioPickerSheetState::showBottomSheet,
        onCustomAspectRatioClick = customAspectRatioPickerSheetState::showBottomSheet,
        onShapeClick = shapePickerSheetState::showBottomSheet,
        onShapeRotationClick = shapeRotationPickerSheetState::showBottomSheet,
        onCornerRadiusClick = cornerRadiusPickerSheetState::showBottomSheet,
        onBorderClick = borderPickerSheetState::showBottomSheet,
        onOpacityClick = opacityPickerSheetState::showBottomSheet,
        onSaturationClick = saturationPickerSheetState::showBottomSheet,
        onBrightnessClick = brightnessPickerSheetState::showBottomSheet,
        onOffsetClick = offsetPickerSheetState::showBottomSheet,
        onPaddingClick = paddingPickerSheetState::showBottomSheet,
        modifier = modifier,
    )

    // region Sheets
    PhotoWidgetAspectRatioBottomSheet(
        sheetState = aspectRatioPickerSheetState,
        onAspectRatioSelect = { newAspectRatio ->
            if (newAspectRatio == PhotoWidgetAspectRatio.CUSTOM) {
                customAspectRatioPickerSheetState.showBottomSheet()
            } else {
                viewModel.setAspectRatio(newAspectRatio)
            }
        },
    )

    CustomAspectRatioBottomSheet(
        sheetState = customAspectRatioPickerSheetState,
        currentValue = state.photoWidget.customAspectRatio,
        onApplyClick = { newValue ->
            viewModel.setAspectRatio(PhotoWidgetAspectRatio.CUSTOM, customAspectRatio = newValue)
        },
    )

    AppBottomSheet(
        sheetState = shapePickerSheetState,
    ) {
        ShapePicker(
            onClick = { newShapeId ->
                viewModel.shapeSelected(newShapeId)
                shapePickerSheetState.hideBottomSheet()
            },
            selectedShapeId = state.photoWidget.shapeId,
            shapeRotation = state.photoWidget.shapeRotation,
        )
    }

    SelectionDialogBottomSheet(
        sheetState = shapeRotationPickerSheetState,
        title = stringResource(id = R.string.widget_defaults_shape_rotation),
        options = PhotoWidgetShapeRotation.values,
        optionName = PhotoWidgetShapeRotation::degreesLabel,
        onOptionSelect = { option: Int ->
            viewModel.shapeRotationSelected(option)
            shapeRotationPickerSheetState.hideBottomSheet()
        },
        mode = SelectionDialogBottomSheetMode.Radio(currentSelection = state.photoWidget.shapeRotation),
    )

    AppBottomSheet(
        sheetState = cornerRadiusPickerSheetState,
    ) {
        CornerRadiusPicker(
            currentValue = state.photoWidget.cornerRadius,
            onApplyClick = { newValue ->
                viewModel.cornerRadiusSelected(newValue)
                cornerRadiusPickerSheetState.hideBottomSheet()
            },
        )
    }

    PhotoWidgetBorderBottomSheet(
        sheetState = borderPickerSheetState,
        currentBorder = state.photoWidget.border,
        onApplyClick = viewModel::borderSelected,
    )

    AppBottomSheet(
        sheetState = opacityPickerSheetState,
    ) {
        OpacityPicker(
            currentValue = state.photoWidget.colors.opacity,
            onApplyClick = { newValue ->
                viewModel.opacitySelected(newValue)
                opacityPickerSheetState.hideBottomSheet()
            },
        )
    }

    PhotoWidgetSaturationBottomSheet(
        sheetState = saturationPickerSheetState,
        currentSaturation = state.photoWidget.colors.saturation,
        onApplyClick = viewModel::saturationSelected,
    )

    PhotoWidgetBrightnessBottomSheet(
        sheetState = brightnessPickerSheetState,
        currentBrightness = state.photoWidget.colors.brightness,
        onApplyClick = viewModel::brightnessSelected,
    )

    AppBottomSheet(
        sheetState = offsetPickerSheetState,
    ) {
        PhotoWidgetOffsetPicker(
            horizontalOffset = state.photoWidget.horizontalOffset,
            verticalOffset = state.photoWidget.verticalOffset,
            onApplyClick = { newHorizontalOffset, newVerticalOffset ->
                viewModel.offsetSelected(newHorizontalOffset, newVerticalOffset)
                offsetPickerSheetState.hideBottomSheet()
            },
        )
    }

    AppBottomSheet(
        sheetState = paddingPickerSheetState,
    ) {
        PhotoWidgetPaddingPicker(
            currentValue = state.photoWidget.padding,
            onApplyClick = { newValue ->
                viewModel.paddingSelected(newValue)
                paddingPickerSheetState.hideBottomSheet()
            },
        )
    }
    // endregion Sheets
}

@Composable
fun PhotoWidgetConfigureAppearanceTab(
    photoWidget: PhotoWidget,
    onAspectRatioClick: () -> Unit,
    onCustomAspectRatioClick: () -> Unit,
    onShapeClick: () -> Unit,
    onShapeRotationClick: () -> Unit,
    onCornerRadiusClick: () -> Unit,
    onBorderClick: () -> Unit,
    onOpacityClick: () -> Unit,
    onSaturationClick: () -> Unit,
    onBrightnessClick: () -> Unit,
    onOffsetClick: () -> Unit,
    onPaddingClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        item { shape: Shape ->
            PickerListItem(
                headlineText = stringResource(id = R.string.photo_widget_aspect_ratio_title),
                currentValue = stringResource(id = photoWidget.aspectRatio.label),
                onClick = onAspectRatioClick,
                shape = shape,
            )
        }

        if (photoWidget.aspectRatio == PhotoWidgetAspectRatio.CUSTOM) {
            item { shape: Shape ->
                PickerListItem(
                    headlineText = stringResource(id = R.string.photo_widget_aspect_ratio_custom_title),
                    currentValue = photoWidget.customAspectRatio.formatted,
                    onClick = onCustomAspectRatioClick,
                    shape = shape,
                )
            }
        }

        if (photoWidget.aspectRatio == PhotoWidgetAspectRatio.SQUARE) {
            item { shape: Shape ->
                ShapeListItem(
                    headlineText = stringResource(id = R.string.widget_defaults_shape),
                    currentValue = photoWidget.shapeId,
                    shapeRotation = photoWidget.shapeRotation,
                    onClick = onShapeClick,
                    shape = shape,
                )
            }

            if (PhotoWidgetShapeBuilder.getShape(shapeId = photoWidget.shapeId).canRotate) {
                item { shape: Shape ->
                    PickerListItem(
                        headlineText = stringResource(id = R.string.widget_defaults_shape_rotation),
                        currentValue = PhotoWidgetShapeRotation.degreesLabel(photoWidget.shapeRotation),
                        onClick = onShapeRotationClick,
                        shape = shape,
                    )
                }
            }
        } else if (photoWidget.aspectRatio != PhotoWidgetAspectRatio.FILL_WIDGET) {
            item { shape: Shape ->
                PickerListItem(
                    headlineText = stringResource(id = R.string.widget_defaults_corner_radius),
                    currentValue = photoWidget.cornerRadius.toString(),
                    onClick = onCornerRadiusClick,
                    shape = shape,
                )
            }
        }

        if (photoWidget.aspectRatio != PhotoWidgetAspectRatio.FILL_WIDGET) {
            item { shape: Shape ->
                val currentValue: String = buildString {
                    append(stringResource(photoWidget.border.label))

                    when (photoWidget.border) {
                        is PhotoWidgetBorder.None -> Unit

                        is PhotoWidgetBorder.Color -> {
                            append(" (#${photoWidget.border.colorHex.toUpperCase(LocalLocale.current)})")
                        }

                        is PhotoWidgetBorder.Dynamic -> {
                            append(" (${stringResource(photoWidget.border.type.label)})")
                        }

                        is PhotoWidgetBorder.MatchPhoto -> {
                            append(" (${stringResource(photoWidget.border.type.label)})")
                        }
                    }
                }

                PickerListItem(
                    headlineText = stringResource(R.string.photo_widget_configure_border),
                    currentValue = currentValue,
                    onClick = onBorderClick,
                    shape = shape,
                )
            }
        }

        item { shape: Shape ->
            PickerListItem(
                headlineText = stringResource(id = R.string.widget_defaults_opacity),
                currentValue = formatPercent(value = photoWidget.colors.opacity, fractionDigits = 0),
                onClick = onOpacityClick,
                shape = shape,
            )
        }

        item { shape: Shape ->
            PickerListItem(
                headlineText = stringResource(R.string.widget_defaults_saturation),
                currentValue = formatRangeValue(
                    value = PhotoWidgetColors.pickerSaturation(photoWidget.colors.saturation),
                ),
                onClick = onSaturationClick,
                shape = shape,
            )
        }

        item { shape: Shape ->
            PickerListItem(
                headlineText = stringResource(R.string.widget_defaults_brightness),
                currentValue = formatRangeValue(value = photoWidget.colors.brightness),
                onClick = onBrightnessClick,
                shape = shape,
            )
        }

        if (photoWidget.aspectRatio != PhotoWidgetAspectRatio.FILL_WIDGET) {
            item { shape: Shape ->
                PickerListItem(
                    headlineText = stringResource(id = R.string.photo_widget_configure_offset),
                    currentValue = stringResource(
                        id = R.string.photo_widget_configure_offset_current_values,
                        photoWidget.horizontalOffset,
                        photoWidget.verticalOffset,
                    ),
                    onClick = onOffsetClick,
                    shape = shape,
                )
            }
        }

        item { shape: Shape ->
            PickerListItem(
                headlineText = stringResource(id = R.string.photo_widget_configure_padding),
                currentValue = photoWidget.padding.toString(),
                onClick = onPaddingClick,
                shape = shape,
            )
        }
    }
}

// region Previews
@PreviewAll
@Composable
private fun PhotoWidgetConfigureAppearanceTabPreview() {
    ExtendedTheme {
        PhotoWidgetConfigureAppearanceTab(
            photoWidget = PhotoWidget(
                photos = List(10) { index -> LocalPhoto(photoId = "photo-$index") },
                aspectRatio = PhotoWidgetAspectRatio.ROUNDED_SQUARE,
            ),
            onAspectRatioClick = {},
            onCustomAspectRatioClick = {},
            onShapeClick = {},
            onShapeRotationClick = {},
            onCornerRadiusClick = {},
            onBorderClick = {},
            onOpacityClick = {},
            onSaturationClick = {},
            onBrightnessClick = {},
            onOffsetClick = {},
            onPaddingClick = {},
            modifier = Modifier.safeDrawingPadding(),
        )
    }
}

@PreviewAll
@Composable
private fun PhotoWidgetConfigureAppearanceTabShapePreview() {
    ExtendedTheme {
        PhotoWidgetConfigureAppearanceTab(
            photoWidget = PhotoWidget(
                photos = List(10) { index -> LocalPhoto(photoId = "photo-$index") },
                aspectRatio = PhotoWidgetAspectRatio.SQUARE,
            ),
            onAspectRatioClick = {},
            onCustomAspectRatioClick = {},
            onShapeClick = {},
            onShapeRotationClick = {},
            onCornerRadiusClick = {},
            onBorderClick = {},
            onOpacityClick = {},
            onSaturationClick = {},
            onBrightnessClick = {},
            onOffsetClick = {},
            onPaddingClick = {},
            modifier = Modifier.safeDrawingPadding(),
        )
    }
}

@PreviewAll
@Composable
private fun PhotoWidgetConfigureAppearanceTabFillPreview() {
    ExtendedTheme {
        PhotoWidgetConfigureAppearanceTab(
            photoWidget = PhotoWidget(
                photos = List(10) { index -> LocalPhoto(photoId = "photo-$index") },
                aspectRatio = PhotoWidgetAspectRatio.FILL_WIDGET,
            ),
            onAspectRatioClick = {},
            onCustomAspectRatioClick = {},
            onShapeClick = {},
            onShapeRotationClick = {},
            onCornerRadiusClick = {},
            onBorderClick = {},
            onOpacityClick = {},
            onSaturationClick = {},
            onBrightnessClick = {},
            onOffsetClick = {},
            onPaddingClick = {},
            modifier = Modifier.safeDrawingPadding(),
        )
    }
}
// endregion Previews
