@file:OptIn(kotlinx.coroutines.InternalCoroutinesApi::class) // EngineActivity is marked with it

package org.openmw

import org.alpha3.launcher.LauncherState
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.alpha3.launcher.ui.view.addCustomLog
import org.alpha3.launcher.ui.view.vibrateHelper
import org.alpha3.launcher.utils.GameFilesPreferences
import kotlin.time.Duration.Companion.milliseconds
import org.alpha3.gamecontrols.GameControlsPlugin

/** The part of OpenMW's controls plugin that reads the running engine over JNI: start-up messages, frame times, hits. */
class OpenMWSessionPlugin(private val activity: EngineActivity, private val startedAt: Long) : GameControlsPlugin() {
    override val active: Boolean get() = LauncherState.tempCodeGroup == "OpenMW"

    @Composable
    override fun UnderControls(containerWidth: Float, containerHeight: Float) {
        val vibration by remember {
            GameFilesPreferences.getPreference(GameFilesPreferences.VIBRATION_STATE_KEY, "true").map { it.toBoolean() }
        }.collectAsState(initial = true)

        StartupStatus(startedAt = startedAt)
        if (LauncherState.isPerformanceHudEnabled) FrameTimeWatcher(activity)
        DamageWatcher(activity) { damage ->
            Log.d("OpenMW-Launcher", "Player took $damage damage!")
            addCustomLog("Ouch! Took $damage damage", textSize = 10, textColor = Color.Red)
            if (vibration) {
                // from 50 (light hit) up to 255 (massive hit), for 100 to 300 ms
                vibrateHelper((damage * 8).toInt().coerceIn(50, 255), (damage * 5).toLong().coerceIn(100L, 300L))
            }
        }
    }
}

@Composable
private fun FrameTimeWatcher(activity: EngineActivity) {
    LaunchedEffect(Unit) {
        while (true) {
            runCatching { LauncherState.frameTimes.value = activity.omwGetFrameTimes().toList() }
            runCatching { LauncherState.shownFrameTimes.value = activity.omwGetShownFrameTimes().toList() }
            runCatching { LauncherState.gpuBusyFromRenderer.value = activity.omwGetGpuBusy() }
            delay(500.milliseconds)
        }
    }
}

@Composable
private fun DamageWatcher(activity: EngineActivity, onDamageTaken: (amount: Float) -> Unit) {
    var lastHealth by remember { mutableFloatStateOf(-1f) }

    LaunchedEffect(Unit) {
        while (true) {
            // not once per frame: that would wake the UI thread at the display rate for as long as the game runs
            run {
                runCatching {
                    if (activity.omwIsGameRunning()) {
                        val currentHealth = activity.omwGetPlayerHealthCurrent()
                        
                        // Initialize lastHealth if this is the first frame
                        if (lastHealth == -1f) {
                            lastHealth = currentHealth
                        } else {
                            // If current health is less than last frame's health, we took damage!
                            if (currentHealth < lastHealth) {
                                val damageAmount = lastHealth - currentHealth
                                onDamageTaken(damageAmount)
                            }
                            lastHealth = currentHealth
                        }
                    } else {
                        lastHealth = -1f // Reset when game is not running
                    }
                }
            }
            delay(100.milliseconds)
        }
    }
}
