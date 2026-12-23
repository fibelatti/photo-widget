package com.fibelatti.ui.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastRoundToInt
import com.fibelatti.ui.foundation.Shapes

@Composable
fun SliderItem(
    state: SliderState,
    displayValueTransformation: (Float) -> String,
    modifier: Modifier = Modifier,
    onValueChange: ((Float) -> Unit)? = null,
    shape: Shape = Shapes.StandaloneShape,
) {
    val localHapticFeedback: HapticFeedback = LocalHapticFeedback.current
    val interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
    SideEffect(state.value.fastRoundToInt()) {
        localHapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }

    ListItem(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ListItem.MinHeight)
            .clip(shape),
        trailingContent = {
            SliderLabel(
                text = displayValueTransformation(state.value),
                rangeStartText = displayValueTransformation(state.trackRange.start),
                rangeEndText = displayValueTransformation(state.trackRange.endInclusive),
            )
        },
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        content = {
            Slider(
                state = state,
                onValueChange = { newValue ->
                    state.value = newValue
                    onValueChange?.invoke(newValue)
                },
                modifier = Modifier.systemGestureExclusion(),
                interactionSource = interactionSource,
                thumb = { SliderSmallThumb(interactionSource = interactionSource) },
            )
        },
    )
}

/**
 * Takes the width of the longest of [rangeStartText] and [rangeEndText], so that the slider next to
 * it doesn't resize while dragging.
 */
@Composable
private fun SliderLabel(
    text: String,
    rangeStartText: String,
    rangeEndText: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.widthIn(max = 120.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        SliderLabelText(
            // The font is monospaced, so the longest text is also the widest
            text = maxOf(rangeStartText, rangeEndText, compareBy(String::length)),
            modifier = Modifier
                .alpha(0f)
                .clearAndSetSemantics {},
        )

        SliderLabelText(text = text)
    }
}

@Composable
private fun SliderLabelText(
    text: String,
    modifier: Modifier = Modifier,
) {
    AutoSizeText(
        text = text,
        modifier = modifier,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.End,
        fontFamily = FontFamily.Monospace,
        maxLines = 1,
        style = MaterialTheme.typography.bodyMediumEmphasized,
    )
}
