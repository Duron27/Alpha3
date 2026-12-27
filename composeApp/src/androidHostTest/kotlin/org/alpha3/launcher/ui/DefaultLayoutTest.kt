package org.alpha3.launcher.ui

import org.alpha3.gamecontrols.GameControls
import org.alpha3.gamecontrols.GameControlsConfig
import org.alpha3.gamecontrols.controls.ButtonConfigManager
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertTrue

/** The layout the app ships (composeApp/UI) finds its icons in the folder it is installed to. */
class DefaultLayoutTest {
    @Test
    fun shippedIconsResolve() {
        val dir = Files.createTempDirectory("ui").toFile()
        File("UI").copyRecursively(dir, overwrite = true)
        GameControls.install(GameControlsConfig(dir.path, "$dir/test.preferences_pb"))
        val icons = ButtonConfigManager.loadAllButtons().mapNotNull { it.uri }
        assertTrue(icons.isNotEmpty())
        icons.forEach { assertTrue(it.path.startsWith(dir.path) && File(it.path).exists(), "$it") }
        dir.deleteRecursively()
    }
}
