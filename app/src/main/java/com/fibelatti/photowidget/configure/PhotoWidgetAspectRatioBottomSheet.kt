package com.fibelatti.photowidget.configure

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fibelatti.photowidget.R
import com.fibelatti.photowidget.home.AspectRatioPicker
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.ui.DefaultSheetContent
import com.fibelatti.ui.component.AppBottomSheet
import com.fibelatti.ui.component.AppSheetState

@Composable
fun PhotoWidgetAspectRatioBottomSheet(
    sheetState: AppSheetState,
    onAspectRatioSelect: (PhotoWidgetAspectRatio) -> Unit,
    aspectRatios: List<PhotoWidgetAspectRatio> = PhotoWidgetAspectRatio.entries,
) {
    AppBottomSheet(
        sheetState = sheetState,
    ) {
        AspectRatioPickerContent(
            onAspectRatioSelect = { newAspectRatio ->
                onAspectRatioSelect(newAspectRatio)
                sheetState.hideBottomSheet()
            },
            aspectRatios = aspectRatios,
        )
    }
}

@Composable
private fun AspectRatioPickerContent(
    onAspectRatioSelect: (PhotoWidgetAspectRatio) -> Unit,
    aspectRatios: List<PhotoWidgetAspectRatio>,
) {
    DefaultSheetContent(
        title = stringResource(R.string.photo_widget_aspect_ratio_title),
    ) {
        AspectRatioPicker(
            onAspectRatioSelect = onAspectRatioSelect,
            modifier = Modifier.fillMaxWidth(),
            aspectRatios = aspectRatios,
        )
    }
}
