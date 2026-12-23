package com.fibelatti.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastRoundToInt
import com.fibelatti.ui.foundation.Shapes
import com.fibelatti.ui.icons.AppIcons
import com.fibelatti.ui.icons.Minus
import com.fibelatti.ui.icons.Plus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

/**
 * Picks an integer in [valueRange]: the slider covers the range quickly, and the buttons move by
 * exactly one, repeatedly while held.
 */
@Composable
fun NumberSliderItem(
    value: Int,
    onValueChange: (Int) -> Unit,
    valueRange: IntRange,
    modifier: Modifier = Modifier,
    label: String? = null,
    shape: Shape = Shapes.StandaloneShape,
) {
    val localHapticFeedback: HapticFeedback = LocalHapticFeedback.current
    val interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
    val updateValue: (Int) -> Unit = { newValue ->
        val coercedValue: Int = newValue.coerceIn(valueRange)
        if (coercedValue != value) {
            onValueChange(coercedValue)
            localHapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }

    val sliderState: SliderState = remember(valueRange) {
        SliderState(
            value = value.toFloat(),
            trackRange = valueRange.first.toFloat()..valueRange.last.toFloat(),
        )
    }
    SideEffect { sliderState.value = value.toFloat() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = shape)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RepeatingIconButton(
                icon = AppIcons.Minus,
                onStep = { updateValue(value - 1) },
                enabled = value > valueRange.first,
            )

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (label != null) {
                    Text(
                        text = label,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                Text(
                    text = value.toString(),
                    color = MaterialTheme.colorScheme.primary,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    style = MaterialTheme.typography.titleLarge,
                )
            }

            RepeatingIconButton(
                icon = AppIcons.Plus,
                onStep = { updateValue(value + 1) },
                enabled = value < valueRange.last,
            )
        }

        Slider(
            state = sliderState,
            onValueChange = { newValue -> updateValue(newValue.fastRoundToInt()) },
            modifier = Modifier.systemGestureExclusion(),
            interactionSource = interactionSource,
            thumb = { SliderSmallThumb(interactionSource = interactionSource) },
        )
    }
}

/**
 * Calls [onStep] once when clicked. When held, calls it repeatedly and increasingly faster until
 * released.
 */
@Composable
private fun RepeatingIconButton(
    icon: ImageVector,
    onStep: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val currentOnStep: () -> Unit by rememberUpdatedState(onStep)
    val longPressTimeoutMillis: Long = LocalViewConfiguration.current.longPressTimeoutMillis
    val interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
    // Releasing a held button is also a click, which must not add one more step
    var ignoreNextClick: Boolean by remember { mutableStateOf(false) }

    LaunchedEffect(interactionSource, longPressTimeoutMillis) {
        interactionSource.interactions
            .filterIsInstance<PressInteraction>()
            .collectLatest { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        ignoreNextClick = false
                        delay(timeMillis = longPressTimeoutMillis)
                        ignoreNextClick = true

                        var intervalMillis: Long = REPEAT_INITIAL_INTERVAL_MS
                        while (true) {
                            currentOnStep()
                            delay(timeMillis = intervalMillis)
                            intervalMillis = (intervalMillis * 9 / 10).coerceAtLeast(REPEAT_MIN_INTERVAL_MS)
                        }
                    }

                    // No click follows a canceled press
                    is PressInteraction.Cancel -> ignoreNextClick = false
                }
            }
    }

    FilledTonalIconButton(
        onClick = {
            if (ignoreNextClick) {
                ignoreNextClick = false
            } else {
                currentOnStep()
            }
        },
        shapes = IconButtonDefaults.shapes(),
        modifier = modifier,
        enabled = enabled,
        interactionSource = interactionSource,
    ) {
        Icon(imageVector = icon, contentDescription = null)
    }
}

private const val REPEAT_INITIAL_INTERVAL_MS: Long = 150
private const val REPEAT_MIN_INTERVAL_MS: Long = 40
