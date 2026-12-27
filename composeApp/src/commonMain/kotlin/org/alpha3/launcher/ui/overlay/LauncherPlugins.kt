package org.alpha3.launcher.ui.overlay

import org.alpha3.gamecontrols.overlay.DraggableBox
import org.alpha3.launcher.resources.cpu_usage
import org.alpha3.launcher.resources.Res
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.alpha3.launcher.LauncherState
import org.alpha3.launcher.LauncherState.cpuUsageFlow
import org.alpha3.launcher.LauncherState.logMessagesFlow
import org.alpha3.launcher.LauncherState.memoryInfoFlow
import org.alpha3.launcher.ui.view.LogRepository
import org.alpha3.launcher.ui.view.LogsBox
import org.alpha3.launcher.ui.view.PerformanceHud
import org.alpha3.launcher.ui.view.getBatteryStatus
import org.alpha3.launcher.ui.view.startLoggingUpdates
import org.alpha3.launcher.ui.view.startResourceInfoUpdates
import org.alpha3.launcher.utils.stringRes
import kotlin.time.Duration.Companion.milliseconds
import org.alpha3.gamecontrols.GameControlsFeatures
import org.alpha3.gamecontrols.StickVisibility
import androidx.compose.foundation.layout.ColumnScope
import org.alpha3.gamecontrols.GameControlsPlugin

data class MemoryInfo(
    val totalMemory: String,
    val availableMemory: String,
    val usedMemory: String,
    val totalBytes: Long = 0,
    val availableBytes: Long = 0
)

/** Games that take the buttons and the left stick, and nothing from the mouse. */
private val buttonsOnly = GameControlsFeatures(
    cursor = false,
    leftStick = StickVisibility.ALWAYS,
    rightStick = StickVisibility.NEVER,
    touchAreas = false,
    buttonsMoveMouse = false,
    blockTouches = true,
)

object DethraceControlsPlugin : GameControlsPlugin() {
    override val active: Boolean get() = LauncherState.tempCodeGroup == "Dethrace"
    override val features: GameControlsFeatures get() = buttonsOnly
}

/** The Ur-Quan Masters: the pointer and its stick while the ImGui menu is up, and the game info box. */
object UqmControlsPlugin : GameControlsPlugin() {
    override val active: Boolean get() = LauncherState.tempCodeGroup == "UQM"

    // libuqm answers isMouseShown while its menu is up
    override val features: GameControlsFeatures get() = buttonsOnly.copy(cursor = true, rightStick = StickVisibility.WITH_CURSOR)

    @Composable
    override fun ColumnScope.InfoBoxes() {
        // UQM game info: refreshed once a second while its box is on
        LaunchedEffect(LauncherState.isUqmInfoEnabled) {
            while (LauncherState.isUqmInfoEnabled) {
                LauncherState.uqmInfoText = LauncherState.uqmInfoProvider?.invoke().orEmpty()
                delay(1000.milliseconds)
            }
            LauncherState.uqmInfoText = ""
        }

        if (LauncherState.isUqmInfoEnabled) {
            DraggableBox(initialWidth = 280f, initialHeight = 170f, followBottom = false) { fontSize, textColor, _, _ ->
                Text(
                    text = LauncherState.uqmInfoText,
                    color = textColor,
                    fontSize = fontSize.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

/** The launcher's boxes, over any game: memory, battery, performance and logs, where the player turned them on. */
object LauncherBoxesPlugin : GameControlsPlugin() {
    @OptIn(DelicateCoroutinesApi::class)
    @Composable
    override fun ColumnScope.InfoBoxes() {
        LaunchedEffect(LauncherState.isPerformanceHudEnabled) {
            startResourceInfoUpdates()
        }

        // Collect in your UI layer
        LaunchedEffect(LauncherState.isMemoryInfoEnabled) {
            if (LauncherState.isMemoryInfoEnabled) {
                startResourceInfoUpdates()
            }
            launch {
                memoryInfoFlow.collect { memoryInfoText ->
                    LauncherState.memoryInfoText = memoryInfoText
                }
            }
            launch {
                cpuUsageFlow.collect { cpuUsage ->
                    LauncherState.cpuUsageText = "${stringRes(Res.string.cpu_usage)}: $cpuUsage%"
                }
            }
        }

        // Battery Status LaunchedEffect
        LaunchedEffect(LauncherState.isBatteryStatusEnabled) {
            while (LauncherState.isBatteryStatusEnabled) {
                LauncherState.batteryStatus = getBatteryStatus()
                delay(2000.milliseconds)
            }
            LauncherState.batteryStatus = ""
        }

        // Collect in your UI layer
        LaunchedEffect(LauncherState.isLoggingEnabled) {
            if (LauncherState.isLoggingEnabled) {
                startLoggingUpdates()
            }
            launch {
                logMessagesFlow.collect { logMessages ->
                    LauncherState.logMessagesText = logMessages
                }
            }
        }

        if (LauncherState.isMemoryInfoEnabled) {
            DraggableBox { fontSize, textColor, _, _ ->
                Text(
                    text = LauncherState.memoryInfoText,
                    color = textColor,
                    fontSize = fontSize.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
        if (LauncherState.isBatteryStatusEnabled) {
            DraggableBox { fontSize, textColor, _, _ ->
                Text(
                    text = LauncherState.batteryStatus,
                    color = textColor,
                    fontSize = fontSize.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
        if (LauncherState.isLoggingEnabled) {
            DraggableBox { fontSize, textColor, _, _ ->
                Text(
                    text = LauncherState.logMessagesText,
                    color = textColor,
                    fontSize = fontSize.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
        if (LauncherState.isPerformanceHudEnabled) {
            DraggableBox { fontSize, _, boxWidth, boxHeight ->
                PerformanceHud(boxWidth, boxHeight, fontSize)
            }
        }
        if (LauncherState.isAppLoggingEnabled) {
            DraggableBox { fontSize, _, boxWidth, boxHeight ->
                LogsBox(logs = LogRepository.logs, fontSize = fontSize, boxWidth = boxWidth, boxHeight = boxHeight)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = LauncherState.logMessagesText,
                    fontSize = fontSize.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
