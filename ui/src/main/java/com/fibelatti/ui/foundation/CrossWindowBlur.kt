package com.fibelatti.ui.foundation

import android.os.Build
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireView
import androidx.compose.ui.platform.InspectorInfo
import androidx.core.content.getSystemService
import java.util.function.Consumer

/**
 * Snapshot-observable mirror of [WindowManager.isCrossWindowBlurEnabled], kept up to date while at
 * least one [observeCrossWindowBlur] modifier is attached.
 *
 * The system disables cross-window blur when the device can't support it, during battery saver,
 * or when the user turns window blurs off in the developer options.
 *
 * Reading [isEnabled] from a layer or draw block re-runs that block when the value changes,
 * without recomposing.
 */
internal object CrossWindowBlur {

    private val state: MutableState<Boolean> = mutableStateOf(true)

    val isEnabled: Boolean
        get() = state.value

    fun update(isEnabled: Boolean) {
        state.value = isEnabled
    }
}

/**
 * Keeps [CrossWindowBlur] up to date for as long as this modifier is attached.
 */
@RequiresApi(Build.VERSION_CODES.S)
internal fun Modifier.observeCrossWindowBlur(): Modifier = this then CrossWindowBlurObserverElement

@RequiresApi(Build.VERSION_CODES.S)
private data object CrossWindowBlurObserverElement : ModifierNodeElement<CrossWindowBlurObserverNode>() {

    override fun create(): CrossWindowBlurObserverNode = CrossWindowBlurObserverNode()

    override fun update(node: CrossWindowBlurObserverNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "observeCrossWindowBlur"
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private class CrossWindowBlurObserverNode : Modifier.Node() {

    private var windowManager: WindowManager? = null

    private val listener = Consumer<Boolean>(CrossWindowBlur::update)

    override fun onAttach() {
        val windowManager: WindowManager = requireView().context.getSystemService() ?: return

        // The listener's initial callback is posted to the main thread, after the first frame is
        // drawn, so the current value is applied synchronously first.
        CrossWindowBlur.update(windowManager.isCrossWindowBlurEnabled)
        windowManager.addCrossWindowBlurEnabledListener(listener)
        this.windowManager = windowManager
    }

    override fun onDetach() {
        windowManager?.removeCrossWindowBlurEnabledListener(listener)
        windowManager = null
    }
}
