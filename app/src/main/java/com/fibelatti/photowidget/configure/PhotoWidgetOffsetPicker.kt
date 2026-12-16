package com.fibelatti.photowidget.configure

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fibelatti.photowidget.R
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.ui.DefaultSheetContent
import com.fibelatti.photowidget.ui.DefaultSheetFooterButtons
import com.fibelatti.photowidget.ui.LocalSamplePhoto
import com.fibelatti.photowidget.ui.WidgetPositionViewer
import com.fibelatti.ui.component.NumberSliderItem
import com.fibelatti.ui.foundation.Shapes
import com.fibelatti.ui.preview.PreviewAll
import com.fibelatti.ui.theme.ExtendedTheme

@Composable
fun PhotoWidgetOffsetPicker(
    horizontalOffset: Int,
    verticalOffset: Int,
    onApplyClick: (newHorizontalOffset: Int, newVerticalOffset: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    DefaultSheetContent(
        title = stringResource(id = R.string.photo_widget_configure_offset),
        modifier = modifier,
    ) {
        // Saved offsets can be out of range, and are only replaced when applying
        var horizontalValue: Int by rememberSaveable(horizontalOffset) {
            mutableIntStateOf(horizontalOffset.coerceIn(PhotoWidget.OFFSET_RANGE))
        }
        var verticalValue: Int by rememberSaveable(verticalOffset) {
            mutableIntStateOf(verticalOffset.coerceIn(PhotoWidget.OFFSET_RANGE))
        }

        PhotoWidgetOffsetViewer(
            horizontalValue = horizontalValue,
            verticalValue = verticalValue,
        )

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            NumberSliderItem(
                value = horizontalValue,
                onValueChange = { newValue -> horizontalValue = newValue },
                valueRange = PhotoWidget.OFFSET_RANGE,
                label = stringResource(id = R.string.photo_widget_configure_offset_current_horizontal),
                shape = Shapes.TopShape,
            )

            NumberSliderItem(
                value = verticalValue,
                onValueChange = { newValue -> verticalValue = newValue },
                valueRange = PhotoWidget.OFFSET_RANGE,
                label = stringResource(id = R.string.photo_widget_configure_offset_current_vertical),
                shape = Shapes.BottomShape,
            )
        }

        DefaultSheetFooterButtons(
            onApplyClick = { onApplyClick(horizontalValue, verticalValue) },
            onResetClick = {
                horizontalValue = 0
                verticalValue = 0
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun PhotoWidgetOffsetViewer(
    horizontalValue: Int,
    verticalValue: Int,
    modifier: Modifier = Modifier,
) {
    WidgetPositionViewer(
        photoWidget = PhotoWidget(
            currentPhoto = LocalSamplePhoto.current,
            verticalOffset = verticalValue,
            horizontalOffset = horizontalValue,
        ),
        modifier = modifier
            .padding(16.dp)
            .width(200.dp)
            .aspectRatio(.75f),
    )
}

@Composable
@PreviewAll
private fun OffsetPickerPreview() {
    ExtendedTheme {
        PhotoWidgetOffsetPicker(
            horizontalOffset = 0,
            verticalOffset = 0,
            onApplyClick = { _, _ -> },
        )
    }
}
