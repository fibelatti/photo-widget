@file:Suppress("unused")

package com.fibelatti.ui.foundation

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.min

inline fun Modifier.conditional(
    predicate: Boolean,
    ifTrue: Modifier.() -> Modifier,
    ifFalse: Modifier.() -> Modifier = { this },
): Modifier = if (predicate) then(ifTrue(Modifier)) else then(ifFalse(Modifier))

val DefaultEdgeSize: Dp = 32.dp

fun Modifier.gradientEdges(
    scrollState: ScrollState,
    topEdgeHeight: Dp = DefaultEdgeSize,
    bottomEdgeHeight: Dp = DefaultEdgeSize,
    isEnabled: () -> Boolean = { true },
): Modifier {
    return this then Modifier
        .graphicsLayer {
            compositingStrategy = if (isEnabled()) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        }
        .drawWithContent {
            drawContent()

            if (!isEnabled()) return@drawWithContent

            val currentScrollPosition = scrollState.value.toFloat()
            val topGradientHeight = min(topEdgeHeight.toPx(), currentScrollPosition)

            if (topGradientHeight > 0f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black),
                        startY = currentScrollPosition,
                        endY = currentScrollPosition + topGradientHeight,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }

            val bottomEndY = size.height - scrollState.maxValue + currentScrollPosition
            val remainingScrollDistance = scrollState.maxValue - currentScrollPosition
            val bottomGradientHeight = min(bottomEdgeHeight.toPx(), remainingScrollDistance)

            if (bottomGradientHeight > 0f) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Black, Color.Transparent),
                        startY = bottomEndY - bottomGradientHeight,
                        endY = bottomEndY,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
}

fun Modifier.gradientEdges(
    scrollState: ScrollableState,
    startEdgeSize: () -> Dp = { DefaultEdgeSize },
    endEdgeSize: () -> Dp = { DefaultEdgeSize },
    isHorizontal: Boolean = false,
    isEnabled: () -> Boolean = { true },
): Modifier {
    return this then Modifier
        .graphicsLayer {
            compositingStrategy = if (isEnabled()) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        }
        .drawWithContent {
            drawContent()

            if (!isEnabled()) return@drawWithContent

            if (scrollState.canScrollBackward) {
                drawRect(
                    brush = if (isHorizontal) {
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.Black),
                            startX = 0f,
                            endX = startEdgeSize().toPx(),
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black),
                            startY = 0f,
                            endY = startEdgeSize().toPx(),
                        )
                    },
                    blendMode = BlendMode.DstIn,
                )
            }

            if (scrollState.canScrollForward) {
                drawRect(
                    brush = if (isHorizontal) {
                        Brush.horizontalGradient(
                            colors = listOf(Color.Black, Color.Transparent),
                            startX = size.width - endEdgeSize().toPx(),
                            endX = size.width,
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(Color.Black, Color.Transparent),
                            startY = size.height - endEdgeSize().toPx(),
                            endY = size.height,
                        )
                    },
                    blendMode = BlendMode.DstIn,
                )
            }
        }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun Modifier.blurredEdges(
    scrollState: ScrollState,
    topEdgeHeight: Dp = DefaultEdgeSize,
    bottomEdgeHeight: Dp = DefaultEdgeSize,
    maxRadius: Dp = 16.dp,
    isEnabled: () -> Boolean = { true },
): Modifier {
    return this then Modifier.blur {
        if (!isEnabled()) return@blur

        val totalHeight = size.height.toPx()
        if (totalHeight <= 0f) return@blur

        val currentScrollPosition = scrollState.value.toFloat()
        val topGradientHeight = min(topEdgeHeight.toPx(), currentScrollPosition)

        val bottomEndY = totalHeight - scrollState.maxValue + currentScrollPosition
        val remainingScrollDistance = scrollState.maxValue - currentScrollPosition
        val bottomGradientHeight = min(bottomEdgeHeight.toPx(), remainingScrollDistance)

        if (topGradientHeight <= 0f && bottomGradientHeight <= 0f) return@blur

        fun fraction(y: Float): Float = (y / totalHeight).coerceIn(0f, 1f)

        val stops = buildList {
            if (topGradientHeight > 0f) {
                add(BlurStop(fraction = 0f, radius = maxRadius))
                add(BlurStop(fraction = fraction(currentScrollPosition), radius = maxRadius))
                add(BlurStop(fraction = fraction(currentScrollPosition + topGradientHeight), radius = 0.dp))
            } else {
                add(BlurStop(fraction = 0f, radius = 0.dp))
            }

            if (bottomGradientHeight > 0f) {
                add(BlurStop(fraction = fraction(bottomEndY - bottomGradientHeight), radius = 0.dp))
                add(BlurStop(fraction = fraction(bottomEndY), radius = maxRadius))
                add(BlurStop(fraction = 1f, radius = maxRadius))
            } else {
                add(BlurStop(fraction = 1f, radius = 0.dp))
            }
        }

        blurRadiusSpec = BlurRadiusSpec.verticalGradient(stops = stops)
        edgeTreatment = BlurredEdgeTreatment.Unbounded
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun Modifier.blurredEdges(
    scrollState: ScrollableState,
    startEdgeSize: () -> Dp = { DefaultEdgeSize },
    endEdgeSize: () -> Dp = { DefaultEdgeSize },
    maxRadius: Dp = 16.dp,
    isHorizontal: Boolean = false,
    isEnabled: () -> Boolean = { true },
): Modifier {
    return this then Modifier.blur {
        if (!isEnabled()) return@blur

        val totalSize = if (isHorizontal) size.width else size.height
        if (totalSize <= 0.dp) return@blur

        val canScrollBackward = scrollState.canScrollBackward
        val canScrollForward = scrollState.canScrollForward

        if (!canScrollBackward && !canScrollForward) return@blur

        val stops = buildList {
            if (canScrollBackward) {
                add(BlurStop(fraction = 0f, radius = maxRadius))
                add(BlurStop(fraction = (startEdgeSize() / totalSize).coerceIn(0f, 1f), radius = 0.dp))
            } else {
                add(BlurStop(fraction = 0f, radius = 0.dp))
            }

            if (canScrollForward) {
                add(BlurStop(fraction = (1f - endEdgeSize() / totalSize).coerceIn(0f, 1f), radius = 0.dp))
                add(BlurStop(fraction = 1f, radius = maxRadius))
            } else {
                add(BlurStop(fraction = 1f, radius = 0.dp))
            }
        }

        blurRadiusSpec = if (isHorizontal) {
            BlurRadiusSpec.horizontalGradient(stops = stops)
        } else {
            BlurRadiusSpec.verticalGradient(stops = stops)
        }
        edgeTreatment = BlurredEdgeTreatment.Unbounded
    }
}

fun Modifier.fadingEdges(
    scrollState: ScrollState,
    topEdgeHeight: Dp = DefaultEdgeSize,
    bottomEdgeHeight: Dp = DefaultEdgeSize,
    maxBlurRadius: Dp = 16.dp,
): Modifier {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        observeCrossWindowBlur()
            .blurredEdges(
                scrollState = scrollState,
                topEdgeHeight = topEdgeHeight,
                bottomEdgeHeight = bottomEdgeHeight,
                maxRadius = maxBlurRadius,
                isEnabled = { CrossWindowBlur.isEnabled },
            )
            .gradientEdges(
                scrollState = scrollState,
                topEdgeHeight = topEdgeHeight,
                bottomEdgeHeight = bottomEdgeHeight,
                isEnabled = { !CrossWindowBlur.isEnabled },
            )
    } else {
        gradientEdges(
            scrollState = scrollState,
            topEdgeHeight = topEdgeHeight,
            bottomEdgeHeight = bottomEdgeHeight,
        )
    }
}

fun Modifier.fadingEdges(
    scrollState: ScrollableState,
    startEdgeSize: () -> Dp = { DefaultEdgeSize },
    endEdgeSize: () -> Dp = { DefaultEdgeSize },
    maxBlurRadius: Dp = 16.dp,
    isHorizontal: Boolean = false,
): Modifier {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        observeCrossWindowBlur()
            .blurredEdges(
                scrollState = scrollState,
                startEdgeSize = startEdgeSize,
                endEdgeSize = endEdgeSize,
                maxRadius = maxBlurRadius,
                isHorizontal = isHorizontal,
                isEnabled = { CrossWindowBlur.isEnabled },
            )
            .gradientEdges(
                scrollState = scrollState,
                startEdgeSize = startEdgeSize,
                endEdgeSize = endEdgeSize,
                isHorizontal = isHorizontal,
                isEnabled = { !CrossWindowBlur.isEnabled },
            )
    } else {
        gradientEdges(
            scrollState = scrollState,
            startEdgeSize = startEdgeSize,
            endEdgeSize = endEdgeSize,
            isHorizontal = isHorizontal,
        )
    }
}
