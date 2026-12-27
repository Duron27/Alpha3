package org.alpha3.launcher

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import org.alpha3.launcher.paths.OpenMWPaths
import org.alpha3.launcher.resources.Res
import org.alpha3.launcher.resources.cpu_usage
import org.alpha3.launcher.utils.stringRes

/** The launcher's own state. That of the on-screen controls is [org.alpha3.gamecontrols.controls.UIStateManager]. */
object LauncherState {
    var useNavmesh by mutableStateOf(false)

    /** A navmesh is being generated outside the progress screen (Mod Tools); the game must not start meanwhile. */
    var navmeshBusy by mutableStateOf(false)

    // This is needed for now in Activities
    var tempCodeGroup by mutableStateOf("OpenMW")
    val gameList = arrayOf("OpenMW", "Dethrace", "UQM")
    // "fork" or "upstream", see GameFilesPreferences.OPENMW_ENGINE_KEY
    var openmwEngine by mutableStateOf("upstream")
    val openmwEngines = arrayOf("fork", "upstream")
    /** False when the build ships stock OpenMW only (Android -PALPHA3_OPENMW_FORK=OFF): the engine is then always "upstream". */
    var forkEngineAvailable by mutableStateOf(true)
    val useUpstreamEngine: Boolean get() = tempCodeGroup == "OpenMW" && openmwEngine == "upstream"
    var uqmVersion by mutableStateOf("0.8.4")
    /** "Ignore controllers in the launcher": the launcher's controller checks report none, so options a controller hides stay. SDL still sees it. */
    var ignoreController by mutableStateOf(false)
    /** Text for the "UQM game info" box of the overlay bar; the Android app supplies it (it reads the engine over JNI). */
    var uqmInfoProvider: (() -> String)? = null
    var uqmInfoText by mutableStateOf("")
    var isUqmInfoEnabled by mutableStateOf(false)
    val userUI by derivedStateOf {
        "${OpenMWPaths.USER_FILE_STORAGE}/${tempCodeGroup}/ui"
    }

    val memoryInfoFlow = MutableStateFlow("")
    val cpuUsageFlow = MutableStateFlow(0)
    var cpuUsageText by mutableStateOf("${stringRes(Res.string.cpu_usage)}: 0%")
    var languageSet by mutableStateOf("en")
    val logMessagesFlow = MutableStateFlow("")
    var logMessagesText by mutableStateOf("")
    var isAppLoggingEnabled by mutableStateOf(false)
    var customCFG by mutableStateOf(false)

    // webview hook, overlay.kt line 444
    var showWebView by mutableStateOf(false)

    // Colors
    val customColor = Color(0xFF1f1e23)
    val transparentBlack = Color(alpha = 0.6f, red = 0f, green = 0f, blue = 0f)
    val transparent = Color(alpha = 0.0f, red = 0f, green = 0f, blue = 0f)
    val darkGray = Color(alpha = 0.6f, red = 0f, green = 0f, blue = 0f)
    //val lightGray = Color(alpha = 0.4f, red = 0f, green = 0f, blue = 0f)
    val gold = Color(202, 165, 96)

    // Add the shared states
    var memoryInfoText by mutableStateOf("")
    var batteryStatus by mutableStateOf("")
    var isMemoryInfoEnabled by mutableStateOf(false)
    var isBatteryStatusEnabled by mutableStateOf(false)
    var isLoggingEnabled by mutableStateOf(false)
    var isPerformanceHudEnabled by mutableStateOf(false)

    var logcatLevel by mutableStateOf("V")
    // this is for MainPage.kt
    var showLogCat by mutableStateOf(false)
    var isTabExpanded by mutableStateOf(false)

    var isLogcatEnabled by mutableStateOf(false)
    val expandedSections = mutableStateListOf<String>()
    /** The terminal tab is on screen: the floating Play button keeps off it (its corner is the terminal's). */
    var terminalShown by mutableStateOf(false)
    
    // Performance History (last 30 seconds)
    var totalMemoryMB by mutableLongStateOf(0L)
    var cpuBusiestThread by mutableIntStateOf(0)
    var gpuClockMhz by mutableIntStateOf(0)
    var gpuModelName by mutableStateOf("")
    var ioReadMiBs by mutableFloatStateOf(0f)
    var ioWriteMiBs by mutableFloatStateOf(0f)
    /** The engine's last frame intervals in milliseconds, oldest first (empty until a game is running). */
    val frameTimes = MutableStateFlow<List<Float>>(emptyList())
    /** The intervals between frames sent to the screen, generated ones included; empty where the engine has no such list. */
    val shownFrameTimes = MutableStateFlow<List<Float>>(emptyList())
    /** The GPU's load in percent from the Vulkan renderer's own timing (-1: none, as under OpenGL ES). */
    val gpuBusyFromRenderer = MutableStateFlow(-1)
    val cpuHistory = MutableStateFlow<List<Int>>(emptyList())
    val gpuHistory = MutableStateFlow<List<Int>>(emptyList())
    val memoryHistory = MutableStateFlow<List<Long>>(emptyList()) // MB
    val cpuTempHistory = MutableStateFlow<List<Int>>(emptyList())
    val gpuTempHistory = MutableStateFlow<List<Int>>(emptyList())
}
