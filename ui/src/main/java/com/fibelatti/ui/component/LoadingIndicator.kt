@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.fibelatti.ui.component

import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.graphics.shapes.RoundedPolygon
import com.fibelatti.ui.preview.PreviewAll
import com.fibelatti.ui.theme.ExtendedTheme

/**
 * A contained, indeterminate loading indicator that morphs between [LoadingIndicator.Polygons].
 */
@Composable
fun LoadingIndicator(
    modifier: Modifier = Modifier,
) {
    ContainedLoadingIndicator(
        modifier = modifier,
        polygons = LoadingIndicator.Polygons,
    )
}

object LoadingIndicator {

    val Polygons: List<RoundedPolygon> = listOf(
        MaterialShapes.SoftBurst,
        MaterialShapes.Cookie9Sided,
        MaterialShapes.Pentagon,
        MaterialShapes.Pill,
        MaterialShapes.Sunny,
        MaterialShapes.Cookie4Sided,
        MaterialShapes.Oval,
        MaterialShapes.Gem,
        MaterialShapes.Clover8Leaf,
        MaterialShapes.Puffy,
        MaterialShapes.Diamond,
        MaterialShapes.SoftBoom,
        MaterialShapes.Flower,
    )
}

@Composable
@PreviewAll
private fun LoadingIndicatorPreview() {
    ExtendedTheme {
        LoadingIndicator()
    }
}
