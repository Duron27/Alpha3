package org.alpha3.launcher

import org.alpha3.moddownloader.modDatabaseBuilder
import org.alpha3.moddownloader.ModDownloader
import org.alpha3.moddownloader.IosModDownloaderHost
import org.alpha3.launcher.mods.downloader.alpha3DownloaderConfig
import org.alpha3.launcher.mods.downloader.LibArchive
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import org.alpha3.gamecontrols.GameControls
import org.alpha3.launcher.globals.PlayBridge
import org.alpha3.launcher.ui.overlay.alpha3ControlsConfig
import org.alpha3.launcher.utils.Platform as PlatformHost
import org.alpha3.launcher.utils.SystemInfo

@OptIn(ExperimentalFoundationApi::class)
fun MainViewController(
    onPlay: (() -> Unit)? = null,
    onResetSettings: (() -> Unit)? = null
) = ComposeUIViewController {
    PlatformHost.features = IosPlatformFeatures()
    remember { SystemInfo.services = IosSystemServices() }
    remember { GameControls.install(alpha3ControlsConfig()) }
    remember { ModDownloader.install(alpha3DownloaderConfig(IosModDownloaderHost(), LibArchive) { modDatabaseBuilder("Alpha3") }) }
    // The launcher's backgrounds/icons load from userUI too, so install them before the first frame.
    remember { installDefaultUi() }
    PlayBridge.onPlay = onPlay
    PlayBridge.onResetSettings = onResetSettings
    App()
}
