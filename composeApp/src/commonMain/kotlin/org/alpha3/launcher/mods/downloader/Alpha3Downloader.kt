package org.alpha3.launcher.mods.downloader

import androidx.compose.ui.graphics.Color
import androidx.room.RoomDatabase
import org.alpha3.launcher.LauncherState
import org.alpha3.launcher.paths.OpenMWPaths
import org.alpha3.launcher.ui.view.addCustomLog
import org.alpha3.launcher.ui.view.getMessages
import org.alpha3.launcher.utils.Log
import org.alpha3.launcher.utils.MToast
import org.alpha3.launcher.utils.SystemInfo
import org.alpha3.launcher.utils.dataStore
import org.alpha3.moddownloader.ArchiveReader
import org.alpha3.moddownloader.ModDatabase
import org.alpha3.moddownloader.ModDownloader
import org.alpha3.moddownloader.ModDownloaderColors
import org.alpha3.moddownloader.ModDownloaderConfig
import org.alpha3.moddownloader.ModDownloaderHost
import org.alpha3.moddownloader.ModGame
import org.alpha3.moddownloader.platformArchives

// How Alpha3 uses the shared mod downloader (https://github.com/Duron27/moddownloader): its game, paths, services and plugins.

/** The downloads, mods, lists and generated configs live here. */
internal val modStorage get() = ModDownloader.storageDir
internal val modCache get() = ModDownloader.cacheDir

/** [platform] is the platform's browser and background work, [database] where it keeps the mod database. */
fun alpha3DownloaderConfig(
    platform: ModDownloaderHost,
    archives: ArchiveReader? = platformArchives,
    database: () -> RoomDatabase.Builder<ModDatabase>,
) = ModDownloaderConfig(
    game = ModGame(domain = "morrowind", nexusId = 100, name = "Morrowind"),
    storageDir = { "${OpenMWPaths.USER_FILE_STORAGE}/OpenMW" },
    preferences = dataStore,
    database = database,
    host = Alpha3DownloaderHost(platform),
    plugins = listOf(ModdingOpenMWPlugin, WabbajackPlugin, OpenMWListsPlugin),
    archives = archives,
    colors = ModDownloaderColors(accent = LauncherState.gold, surface = LauncherState.customColor),
    appName = "Alpha3",
    userAgent = "Alpha3/2.71",
)

/** The platform's host, with messages going to the launcher's own log and toasts. */
private class Alpha3DownloaderHost(platform: ModDownloaderHost) : ModDownloaderHost by platform {
    override fun toast(message: String, long: Boolean) = MToast(message, long)
    override fun log(message: String, color: Color) = addCustomLog(message, textSize = 10, textColor = color)
    override fun logMessages(): List<String>? = getMessages()
    override fun debugLog(level: Char, tag: String, message: String, error: Throwable?) {
        when (level) {
            'e' -> Log.e(tag, message, error)
            'w' -> Log.w(tag, message, error)
            'i' -> Log.i(tag, message)
            else -> Log.d(tag, message)
        }
    }
    override fun freeSpace(path: String): Long? = SystemInfo.services.availableStorageBytes()
}
