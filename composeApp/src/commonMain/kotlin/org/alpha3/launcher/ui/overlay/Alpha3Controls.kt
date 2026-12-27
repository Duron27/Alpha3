package org.alpha3.launcher.ui.overlay

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.graphics.Color
import org.alpha3.gamecontrols.GameControlsConfig
import org.alpha3.gamecontrols.GameControlsHost
import org.alpha3.gamecontrols.MagnifierCursor
import org.alpha3.gamecontrols.engine.EngineBridge
import org.alpha3.gamecontrols.util.Uri
import org.alpha3.launcher.LauncherState
import org.alpha3.launcher.ui.page.setting.ToggleFeatureSwitch
import org.alpha3.launcher.ui.view.BackgroundAnimation
import org.alpha3.launcher.ui.view.addCustomLog
import org.alpha3.launcher.utils.CustomIconPickerButton
import org.alpha3.launcher.utils.GameFilesPreferences
import org.alpha3.launcher.utils.Log
import org.alpha3.launcher.utils.Platform
import org.alpha3.launcher.utils.SystemInfo
import org.alpha3.launcher.utils.TranslateText
import org.alpha3.launcher.utils.dataStore

// How Alpha3 uses the shared on-screen controls (https://github.com/Duron27/gamecontrols): its paths, services and plugins.

/** Each game has its own layout folder; the settings are in the launcher's store. */
fun alpha3ControlsConfig(engine: EngineBridge? = null) = GameControlsConfig(
    layoutDir = { LauncherState.userUI },
    preferences = dataStore,
    engine = engine,
    host = Alpha3ControlsHost,
    plugins = listOf(OpenMWControlsPlugin, UqmControlsPlugin, DethraceControlsPlugin, LauncherBoxesPlugin),
)

private object Alpha3ControlsHost : GameControlsHost() {
    override fun vibrate(amplitude: Int, duration: Long) = SystemInfo.services.vibrate(amplitude, duration)
    override fun displaySize(): Pair<Int, Int> = SystemInfo.services.deviceRealSize()
    override val supportsVirtualGamepad: Boolean get() = Platform.features.supportsVirtualGamepad
    override fun showSoftKeyboard() = Platform.features.showSoftKeyboard()

    @Composable
    override fun IconPicker(buttonId: Int, buttonUri: MutableState<Uri?>, containerWidth: Float, containerHeight: Float) =
        CustomIconPickerButton(buttonId, buttonUri, containerWidth, containerHeight)

    @Composable
    override fun TranslateLabel(text: String, onResult: (String) -> Unit) = TranslateText(text, onResult)

    override val hasSettings: Boolean get() = true
    @Composable
    override fun Settings() = ToggleFeatureSwitch()
    @Composable
    override fun LayoutBackground() = BackgroundAnimation()

    override fun showMagnifier(x: Float, y: Float, sizePx: Int, zoom: Float, cursor: MagnifierCursor?) =
        SystemInfo.services.showMagnifier(x, y, sizePx, zoom, cursor)
    override fun hideMagnifier() = SystemInfo.services.hideMagnifier()

    override suspend fun onTutorialFinished() =
        GameFilesPreferences.setPreference(GameFilesPreferences.WHATS_NEW_KEY, false)
    override fun closeScreen() = Platform.features.finishHost()

    override fun log(message: String, color: Color) = addCustomLog(message, textSize = 10, textColor = color)
    override fun debugLog(tag: String, message: String, error: Throwable?) {
        if (error != null) Log.e(tag, message, error) else Log.d(tag, message)
    }
}
