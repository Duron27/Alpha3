package org.alpha3.launcher

import org.alpha3.launcher.LauncherState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeUIViewController
import org.alpha3.gamecontrols.GameControls
import org.alpha3.launcher.ui.overlay.alpha3ControlsConfig
import kotlinx.coroutines.delay
import org.alpha3.gamecontrols.overlay.GameplayScreen
import org.alpha3.launcher.utils.SystemInfo
import kotlin.time.Duration.Companion.milliseconds
import org.alpha3.launcher.ui.theme.OpenMWTheme
import platform.UIKit.UIColor

/**
 * The in-game controls shown in a transparent window above the engine's SDL view; the same Compose UI
 * Android overlays on its SDL surface. Called from Swift once the engine is about to start.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun GameplayViewController() = ComposeUIViewController(configure = { opaque = false }) {
    remember { GameControls.install(alpha3ControlsConfig(IosEngineBridge())) }
    remember { if (SystemInfo.services !is IosSystemServices) SystemInfo.services = IosSystemServices() }
    // the engine's frame intervals feed the performance hub (Android: EngineActivity.FrameTimeWatcher)
    LaunchedEffect(LauncherState.isPerformanceHudEnabled) {
        while (LauncherState.isPerformanceHudEnabled) {
            LauncherState.frameTimes.value = IosFrameTimes.read()
            delay(500.milliseconds)
        }
    }
    OpenMWTheme(darkTheme = true) {
        GameplayScreen(
            pointCoordinates = true, // SDL's on iOS
            forwardTouches = true,
            landscapeOnly = true,
            prepare = { installDefaultUi() }
        )
    }
}.also {
    it.view.backgroundColor = UIColor.clearColor
    SystemKeyboard.host = it
}
