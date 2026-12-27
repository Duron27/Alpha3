package org.alpha3.launcher.utils

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toPath
import org.alpha3.gamecontrols.ControlPreferences
import org.alpha3.launcher.paths.OpenMWPaths

/** Single app wide preference store, shared by Android and iOS. */
val dataStore: DataStore<Preferences> by lazy {
    PreferenceDataStoreFactory.createWithPath(
        produceFile = { "${OpenMWPaths.USER_FILE_STORAGE}/game_files_prefs.preferences_pb".toPath() }
    )
}

object GameFilesPreferences {
    val GAME_FILES_URI_KEY = stringPreferencesKey("game_files_uri")
    val NEXUS_API_KEY = stringPreferencesKey("nexus_api_key")
    val IS_NEXUS_PREMIUM = booleanPreferencesKey("nexus_is_premium")
    val IS_NEXUS_VALIDATED = booleanPreferencesKey("nexus_is_validated")
    val UI_HIDDEN_STATE_KEY = ControlPreferences.UI_HIDDEN_STATE_KEY
    val VIBRATION_STATE_KEY = ControlPreferences.VIBRATION_STATE_KEY
    val MATCH_ICON_COLOR_KEY = ControlPreferences.MATCH_ICON_COLOR_KEY
    val RESOLUTION_X_KEY = intPreferencesKey("resolution_x")
    val RESOLUTION_Y_KEY = intPreferencesKey("resolution_y")
    val ICON_GLOW_KEY = ControlPreferences.ICON_GLOW_KEY
    val ARG_LINE_KEY = stringPreferencesKey("argLine")
    val ENV_LINE_KEY = stringPreferencesKey("envLine")
    val USER_OPTIONS_KEY = stringPreferencesKey("userOptions")
    // The Launch options dialog: the environment variables and command line options switched on or off (see
    // org.alpha3.launcher.launch). ARG_LINE_KEY, ENV_LINE_KEY and USER_OPTIONS_KEY above are the old single lines, read once to migrate.
    val LAUNCH_ENV_KEY = stringPreferencesKey("launchEnv")
    val LAUNCH_ARGS_KEY = stringPreferencesKey("launchArgs")
    val LAUNCH_ARGS_CUSTOM_KEY = stringPreferencesKey("launchArgsCustom")
    val AUTO_MOUSE_MODE_KEY = ControlPreferences.AUTO_MOUSE_MODE_KEY
    val DISABLE_SWAPPY_KEY = booleanPreferencesKey("disableSwappy")
    val FRAME_GENERATION_KEY = booleanPreferencesKey("frameGeneration")
    /** The gamepad keyboard (an on-screen keyboard for the game's text boxes, driven by a gamepad): on unless turned off. */
    val GAMEPAD_KEYBOARD_KEY = booleanPreferencesKey("gamepadKeyboard")
    /** Frames shown per rendered one with frame generation on: 2, 3 or 4 (OPENMW_FRAMEGEN_FRAMES is one less). */
    val FRAME_GENERATION_MULTIPLIER_KEY = intPreferencesKey("frameGenerationMultiplier")
    /** The stock OpenMW engine's OpenGL renderer: "gles" (the device's driver), "angle" (ANGLE, on Vulkan on Android and on Metal on iOS), "zink" (Mesa Zink on Vulkan), "vulkan" (Android's native Vulkan renderer) or "metal" (iOS's native Metal renderer, its default). */
    val GL_RENDERER_KEY = stringPreferencesKey("glRenderer")
    /** Zink frame pacing: the share of each frame's interval (50 to 100 percent) a frame may take before it gets a longer one. */
    val ZINK_FRAME_BUDGET_KEY = intPreferencesKey("zinkFrameBudget")
    val USE_FREEDRENO = booleanPreferencesKey("useFreedreno")
    val DRIVER_DEBUG_ENVS = stringPreferencesKey("driverDebugEnvs")
    /** Id of the GPU driver to load, [org.alpha3.launcher.utils.GpuDrivers.BUILTIN_ID] for the bundled one. */
    val SELECTED_GPU_DRIVER = stringPreferencesKey("selectedGpuDriver")
    val MOD_LISTS_SYNCED_AT = longPreferencesKey("modListsSyncedAt")
    val USE_VIRTUAL_KB = ControlPreferences.USE_VIRTUAL_KB
    /** Delete a mod's downloaded archive from CACHE once it is extracted and its list actions have run. */
    val DELETE_ARCHIVES_KEY = booleanPreferencesKey("deleteArchivesAfterInstall")
    val CODE_GROUP_KEY = stringPreferencesKey("whichGame")
    // Which OpenMW the "OpenMW" game starts: "fork" (clockwork, Vulkan) or "upstream" (stock OpenMW, OpenGL only)
    val OPENMW_ENGINE_KEY = stringPreferencesKey("openmwEngine")
    val BUTTON_GROUP_SWITCH_KEY = ControlPreferences.BUTTON_GROUP_SWITCH_KEY
    val SELECTED_ANIMATION_KEY = ControlPreferences.SELECTED_ANIMATION_KEY
    val SELECTED_MOUSE_KEYS = ControlPreferences.SELECTED_MOUSE_KEYS
    val ALLOWED_TO_TEXT_EDITOR = stringPreferencesKey("allowed_to_edit")
    val NEW_FEATURE_ENABLED_KEY = booleanPreferencesKey("new_feature_enabled")
    /** Experimental: generate navmesh.db with the Kotlin port instead of the native openmw-navmeshtool. */
    val KOTLIN_NAVMESH_KEY = booleanPreferencesKey("kotlin_navmesh")
    val TRANSLATION_ENABLED_KEY = ControlPreferences.TRANSLATION_ENABLED_KEY
    val BACKGROUND_ANIMATION_KEY = stringPreferencesKey("background_animation")
    // Settings > Appearance: the launcher theme (ui/theme/LauncherThemes.kt), and its animations held still
    val UI_THEME_KEY = stringPreferencesKey("ui_theme")
    val REDUCE_MOTION_KEY = booleanPreferencesKey("reduce_motion")
    val LANGUAGE_KEY = stringPreferencesKey("language")
    val SUPPORTED_LANGUAGES = stringPreferencesKey("supported_languages")
    val WHATS_NEW_KEY = booleanPreferencesKey("whats_new")
    val AUTO_RUN = ControlPreferences.AUTO_RUN
    // Off: no left thumbstick, a finger anywhere on the left half of the screen walks instead
    val ENABLE_LEFT_THUMBSTICK = ControlPreferences.ENABLE_LEFT_THUMBSTICK
    val HIDE_SYSTEM_BARS = booleanPreferencesKey("hide_system_bars")
    val SCREEN_STAY_ON = booleanPreferencesKey("screen_stay_on")
    val IGNORE_CONTROLLER_KEY = booleanPreferencesKey("ignore_controller")
    val TUTORIAL_KEY = ControlPreferences.TUTORIAL_KEY
    val MENU_CORNER_KEY = ControlPreferences.MENU_CORNER_KEY


    val KEYBOARD_BACKLIGHT = ControlPreferences.KEYBOARD_BACKLIGHT
    val KEYBOARD_THEME = ControlPreferences.KEYBOARD_THEME
    val KEYBOARD_WIDTH = ControlPreferences.KEYBOARD_WIDTH
    val KEYBOARD_HEIGHT = ControlPreferences.KEYBOARD_HEIGHT
    val KEYBOARD_X = ControlPreferences.KEYBOARD_X
    val KEYBOARD_Y = ControlPreferences.KEYBOARD_Y

    // Android 15 bug where game files not detected when launching
    val BYPASS_GAME_FILES_KEY = booleanPreferencesKey("bypass_game_files_check")

    // Developer Options
    val AVOID_RESOLUTION_INSERTION = booleanPreferencesKey("avoidInsertion")

    // Mouse Settings
    val OFFSET_X_MOUSE = ControlPreferences.OFFSET_X_MOUSE
    val OFFSET_Y_MOUSE = ControlPreferences.OFFSET_Y_MOUSE
    val SENSITIVITY_MOUSE = ControlPreferences.SENSITIVITY_MOUSE

    val SENSITIVITY_RT = ControlPreferences.SENSITIVITY_RT

    val BUTTON_SHAPE = ControlPreferences.BUTTON_SHAPE

    // Enable Virtual Left Thumbstick
    val VIRTUAL_LEFT_THUMBSTICK = ControlPreferences.VIRTUAL_LEFT_THUMBSTICK
    val VIRTUAL_RIGHT_THUMBSTICK = ControlPreferences.VIRTUAL_RIGHT_THUMBSTICK

    fun <T> getPreference(key: Preferences.Key<T>, defaultValue: T): Flow<T> {
        return dataStore.data.map { preferences ->
            preferences[key] ?: defaultValue
        }
    }

    fun <T> getNullablePreference(key: Preferences.Key<T>): Flow<T?> {
        return dataStore.data.map { preferences ->
            preferences[key]
        }
    }

    suspend fun <T> setPreference(key: Preferences.Key<T>, value: T) {
        dataStore.edit { preferences ->
            preferences[key] = value
        }
    }

    suspend fun <T> setNullablePreference(key: Preferences.Key<T>, value: T?) {
        dataStore.edit { preferences ->
            if (value != null) {
                preferences[key] = value
            } else {
                preferences.remove(key)
            }
        }
    }
}
