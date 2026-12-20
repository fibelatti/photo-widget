package com.fibelatti.photowidget.screensaver

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fibelatti.photowidget.R
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetLoadStage
import com.fibelatti.photowidget.platform.letIf
import com.fibelatti.photowidget.ui.ShapedPhoto
import com.fibelatti.ui.component.ItemBadge
import com.fibelatti.ui.component.LoadingIndicator
import com.fibelatti.ui.foundation.fadingEdges
import com.fibelatti.ui.icons.AppIcons
import com.fibelatti.ui.icons.Back
import com.fibelatti.ui.icons.Check
import com.fibelatti.ui.preview.PreviewAll
import com.fibelatti.ui.theme.ExtendedTheme

@Composable
fun ScreenSaverSettingsScreen(
    state: ScreenSaverSettingsViewModel.State,
    onNavClick: () -> Unit,
    onWidgetSelect: (appWidgetId: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = stringResource(id = R.string.screen_saver_settings_title))
                },
                navigationIcon = {
                    FilledIconButton(
                        onClick = onNavClick,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            imageVector = AppIcons.Back,
                            contentDescription = null,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { contentPadding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingIndicator(modifier = Modifier.size(64.dp))
                }
            }

            state.widgets.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(id = R.string.screen_saver_settings_empty),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }

            else -> {
                WidgetGrid(
                    widgets = state.widgets,
                    selectedWidgetId = state.selectedWidgetId,
                    onWidgetSelect = onWidgetSelect,
                    contentPadding = contentPadding,
                )
            }
        }
    }
}

@Composable
private fun WidgetGrid(
    widgets: List<Pair<Int, PhotoWidget>>,
    selectedWidgetId: Int,
    onWidgetSelect: (appWidgetId: Int) -> Unit,
    contentPadding: PaddingValues,
) {
    val enforcedShape: Shape = RoundedCornerShape(28.dp)
    val lazyGridState: LazyGridState = rememberLazyGridState()

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 160.dp),
        modifier = Modifier
            .fillMaxSize()
            .fadingEdges(scrollState = lazyGridState),
        state = lazyGridState,
        contentPadding = contentPadding.plus(PaddingValues(all = 16.dp)),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = stringResource(id = R.string.screen_saver_settings_description),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge,
            )
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = stringResource(
                    id = R.string.screen_saver_settings_edit_hint,
                    stringResource(id = R.string.screen_saver_settings_title),
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        items(widgets, key = { (id, _) -> id }) { (id, widget) ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .selectable(
                        selected = id == selectedWidgetId,
                        role = Role.RadioButton,
                        onClick = { onWidgetSelect(id) },
                    ),
                contentAlignment = Alignment.BottomCenter,
            ) {
                ShapedPhoto(
                    photo = widget.currentPhoto,
                    aspectRatio = widget.aspectRatio,
                    customAspectRatio = widget.customAspectRatio,
                    shapeId = widget.shapeId,
                    shapeRotation = widget.shapeRotation,
                    cornerRadius = widget.cornerRadius,
                    modifier = Modifier
                        .fillMaxSize()
                        .letIf(widget.aspectRatio == PhotoWidgetAspectRatio.FILL_WIDGET) {
                            it.clip(enforcedShape)
                        },
                    colors = widget.colors,
                    border = widget.border,
                    isLoading = widget.loadStage < PhotoWidgetLoadStage.CURRENT_PHOTO,
                )

                if (id == selectedWidgetId) {
                    ItemBadge(
                        text = stringResource(id = R.string.screen_saver_settings_selected),
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(all = 8.dp),
                        icon = rememberVectorPainter(AppIcons.Check),
                    )
                }
            }
        }
    }
}

// region Previews
@Composable
@PreviewAll
private fun ScreenSaverSettingsScreenPreview() {
    ExtendedTheme {
        ScreenSaverSettingsScreen(
            state = ScreenSaverSettingsViewModel.State(
                widgets = listOf(1 to PhotoWidget(), 2 to PhotoWidget()),
                selectedWidgetId = 1,
                isLoading = false,
            ),
            onNavClick = {},
            onWidgetSelect = {},
        )
    }
}

@Composable
@PreviewAll
private fun ScreenSaverSettingsScreenEmptyPreview() {
    ExtendedTheme {
        ScreenSaverSettingsScreen(
            state = ScreenSaverSettingsViewModel.State(
                selectedWidgetId = 0,
                isLoading = false,
            ),
            onNavClick = {},
            onWidgetSelect = {},
        )
    }
}
// endregion Previews
