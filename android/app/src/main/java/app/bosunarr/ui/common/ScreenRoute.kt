package app.bosunarr.ui.common

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.runtime.Composable
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable

/**
 * `composable<T>` for every pushed (non-tab) screen. It uses the NavHost's default transitions (see `AppRoot`).
 * During a predictive back gesture the NavHost seeks those transitions with the finger, so the gesture previews
 * the screen underneath without any per-screen code.
 */
inline fun <reified T : Any> NavGraphBuilder.screen(noinline content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit) {
    composable<T> { entry -> content(entry) }
}
