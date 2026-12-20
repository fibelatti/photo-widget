package com.fibelatti.photowidget.configure

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fibelatti.photowidget.R
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetCustomAspectRatio
import com.fibelatti.photowidget.platform.withRoundedCorners
import com.fibelatti.photowidget.ui.DefaultSheetContent
import com.fibelatti.photowidget.ui.DefaultSheetFooterButtons
import com.fibelatti.photowidget.ui.rememberSampleBitmap
import com.fibelatti.ui.component.AppBottomSheet
import com.fibelatti.ui.component.AppSheetState
import com.fibelatti.ui.component.NumberSliderItem
import com.fibelatti.ui.foundation.Shapes
import com.fibelatti.ui.foundation.dpToPx
import com.fibelatti.ui.preview.PreviewAll
import com.fibelatti.ui.theme.ExtendedTheme

@Composable
fun CustomAspectRatioBottomSheet(
    sheetState: AppSheetState,
    currentValue: PhotoWidgetCustomAspectRatio,
    onApplyClick: (newValue: PhotoWidgetCustomAspectRatio) -> Unit,
) {
    AppBottomSheet(
        sheetState = sheetState,
    ) {
        CustomAspectRatioPicker(
            currentValue = currentValue,
            onApplyClick = { newValue ->
                onApplyClick(newValue)
                sheetState.hideBottomSheet()
            },
        )
    }
}

@Composable
private fun CustomAspectRatioPicker(
    currentValue: PhotoWidgetCustomAspectRatio,
    onApplyClick: (newValue: PhotoWidgetCustomAspectRatio) -> Unit,
    modifier: Modifier = Modifier,
) {
    DefaultSheetContent(
        title = stringResource(id = R.string.photo_widget_aspect_ratio_custom_title),
        modifier = modifier,
    ) {
        var width: Int by rememberSaveable(currentValue) { mutableIntStateOf(currentValue.width) }
        var height: Int by rememberSaveable(currentValue) { mutableIntStateOf(currentValue.height) }
        val value = PhotoWidgetCustomAspectRatio(width = width, height = height)

        val sampleBitmap: Bitmap = rememberSampleBitmap()
        val cornerRadius: Float = PhotoWidget.DEFAULT_CORNER_RADIUS.dpToPx()

        Image(
            bitmap = remember(sampleBitmap, cornerRadius, value) {
                sampleBitmap.withRoundedCorners(
                    radius = cornerRadius,
                    aspectRatio = PhotoWidgetAspectRatio.CUSTOM,
                    customAspectRatio = value,
                ).asImageBitmap()
            },
            contentDescription = null,
            modifier = Modifier.size(200.dp),
        )

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            NumberSliderItem(
                value = width,
                onValueChange = { newValue -> width = newValue },
                valueRange = PhotoWidgetCustomAspectRatio.SIDE_RANGE,
                label = stringResource(id = R.string.photo_widget_aspect_ratio_custom_width),
                shape = Shapes.TopShape,
            )

            NumberSliderItem(
                value = height,
                onValueChange = { newValue -> height = newValue },
                valueRange = PhotoWidgetCustomAspectRatio.SIDE_RANGE,
                label = stringResource(id = R.string.photo_widget_aspect_ratio_custom_height),
                shape = Shapes.BottomShape,
            )
        }

        DefaultSheetFooterButtons(
            onApplyClick = { onApplyClick(value) },
            onResetClick = {
                width = PhotoWidgetCustomAspectRatio.DEFAULT.width
                height = PhotoWidgetCustomAspectRatio.DEFAULT.height
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )
    }
}

@Composable
@PreviewAll
private fun CustomAspectRatioPickerPreview() {
    ExtendedTheme {
        CustomAspectRatioPicker(
            currentValue = PhotoWidgetCustomAspectRatio(width = 16, height = 9),
            onApplyClick = {},
        )
    }
}
