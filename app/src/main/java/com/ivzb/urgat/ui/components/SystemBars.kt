package com.ivzb.urgat.ui.components

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.window.core.layout.WindowSizeClass

/**
 * Hides the status bar on short windows (e.g. phones in landscape) to leave more vertical space
 * for the content. It can still be revealed by swiping from the top edge.
 */
@Composable
fun HideStatusBarWhenHeightCompact() {
    val activity = LocalActivity.current
    val isHeightCompact = !currentWindowAdaptiveInfoV2().windowSizeClass
        .isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)

    DisposableEffect(activity, isHeightCompact) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }

        if (controller != null && isHeightCompact) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
        }

        onDispose {
            if (controller != null && isHeightCompact) {
                controller.show(WindowInsetsCompat.Type.statusBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            }
        }
    }
}
