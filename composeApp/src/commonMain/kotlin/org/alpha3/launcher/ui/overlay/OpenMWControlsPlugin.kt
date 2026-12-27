package org.alpha3.launcher.ui.overlay

import org.alpha3.gamecontrols.overlay.OverlayMenuButton
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import org.alpha3.launcher.ui.view.PlatformWebView
import org.alpha3.launcher.ui.view.WebController
import org.alpha3.launcher.utils.Platform
import org.jetbrains.compose.resources.painterResource
import org.alpha3.launcher.resources.enter_url
import org.alpha3.launcher.resources.map_24dp_e8eaed_fill0_wght400_grad0_opsz24
import org.alpha3.launcher.resources.Res
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import org.alpha3.launcher.LauncherState
import org.alpha3.launcher.LauncherState.showWebView
import org.alpha3.launcher.ui.view.hasInternetPermission
import org.alpha3.launcher.utils.GameFilesPreferences
import kotlinx.coroutines.flow.map
import org.alpha3.launcher.utils.TravelMenuPopup
import org.alpha3.gamecontrols.engine.Engine.sendKeyEvent
import org.alpha3.launcher.utils.updateConsoleOutput
import kotlin.math.roundToInt
import org.alpha3.gamecontrols.GameControlsFeatures
import org.alpha3.gamecontrols.MagnifierSettings
import org.alpha3.gamecontrols.controls.UIStateManager
import org.alpha3.launcher.utils.IniFloat
import org.alpha3.launcher.utils.SystemInfo
import org.alpha3.launcher.utils.readIniValues
import androidx.compose.foundation.layout.RowScope
import org.alpha3.gamecontrols.GameControlsPlugin

/**
 * All that is OpenMW's in the shared controls: the world map, effects and travel buttons, the HUD editor, the ReShade
 * panel and the cursor magnifier. The part that needs the running engine's own calls is the platform's (Android:
 * OpenMWSessionPlugin).
 */
object OpenMWControlsPlugin : GameControlsPlugin() {
    override val active: Boolean get() = LauncherState.tempCodeGroup == "OpenMW"
    override val features: GameControlsFeatures get() = GameControlsFeatures(leftStickCovered = LauncherState.showWebView)

    /** The map of Vvardenfell in a web view, with the developer options on. */
    @Composable
    override fun RowScope.MenuStart() {
        val developerOptions by GameFilesPreferences.getPreference(GameFilesPreferences.NEW_FEATURE_ENABLED_KEY, false).collectAsState(initial = false)
        if (!developerOptions || !hasInternetPermission()) return
        OverlayMenuButton(painterResource(Res.drawable.map_24dp_e8eaed_fill0_wght400_grad0_opsz24), "World Map") { showWebView = true }
        if (showWebView) WebViewComponent(onClose = { showWebView = false })
    }

    @Composable
    override fun RowScope.MenuEnd() {
        updateConsoleOutput = {}
        OverlayMenuButton(rememberVectorPainter(Icons.Default.AutoAwesome), "Effects") {
            EffectsPanelState.visible = !EffectsPanelState.visible
        }
        TravelMenuPopup(onKeyEvent = sendKeyEvent)
    }

    /** The game's HUD, moved and resized in edit mode like the controls. */
    @Composable
    override fun UnderControls(containerWidth: Float, containerHeight: Float) {
        if (UIStateManager.editMode) HudLayoutEditor(containerWidth, containerHeight)
    }

    /** The ReShade effects' panel (the Effects button), the game visible beside it. */
    @Composable
    override fun OverControls() {
        if (EffectsPanelState.visible) EffectsPanel()
    }

    /** [Experimental] cursor magnifier in settings.cfg. */
    override suspend fun magnifier(): MagnifierSettings? {
        if (!SystemInfo.services.canMagnify) return null
        val experimental = readIniValues()["Experimental"].orEmpty()
        if (experimental.firstOrNull { it.first == "cursor magnifier" }?.second != true) return null
        fun number(key: String): Float? = when (val v = experimental.firstOrNull { it.first == key }?.second) {
            is IniFloat -> v.text.toFloatOrNull()
            is Int -> v.toFloat()
            else -> null
        }
        return MagnifierSettings(
            zoom = number("cursor magnifier zoom") ?: 2f,
            sizeDp = number("cursor magnifier size") ?: 140f
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebViewComponent(onClose: () -> Unit) {
    var url by remember { mutableStateOf("https://en.uesp.net/wiki/Morrowind:Morrowind") }
    var webController by remember { mutableStateOf<WebController?>(null) }

    // Position state for dragging
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    // Size state
    var width by remember { mutableStateOf(600.dp) }

    run {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopStart
        ) {
            // Draggable surface
            Surface(
                modifier = Modifier
                    .width(width)
                    .fillMaxHeight()
                    .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                    .zIndex(Float.MAX_VALUE),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.LightGray)
                            .height(48.dp)
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        offsetX += dragAmount.x
                                        offsetY += dragAmount.y
                                    }
                                )
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.DragHandle,
                            contentDescription = "Drag Handle",
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .size(36.dp)
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            offsetX += dragAmount.x
                                            offsetY += dragAmount.y
                                        }
                                    )
                                }
                        )
                        Spacer(modifier = Modifier.weight(0.5f))
                        // URL field
                        TextField(
                            value = url,
                            onValueChange = { url = it },
                            modifier = Modifier
                                .weight(2f)
                                .padding(horizontal = 8.dp),
                            label = { Text(stringResource(Res.string.enter_url)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    // Load the new URL in the WebView
                                    webController?.loadUrl(url)
                                }
                            )
                        )
                        Spacer(modifier = Modifier.weight(0.5f))
                        // Keyboard button
                        IconButton(
                            onClick = { Platform.features.showSoftKeyboard() },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Keyboard,
                                contentDescription = "Show Keyboard"
                            )
                        }
                        // Close button
                        IconButton(
                            onClick = {
                                onClose()
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close WebView"
                            )
                        }
                    }

                    // WebView content
                    PlatformWebView(
                        url = url,
                        modifier = Modifier.fillMaxSize(),
                        onController = { webController = it }
                    )
                }
            }
        }
    }
}
