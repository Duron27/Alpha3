package org.alpha3.launcher.mods.downloader

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.decodeFromJsonElement
import okio.Path.Companion.toPath
import org.alpha3.launcher.tools.ModAction
import org.alpha3.moddownloader.DownloadInfo
import org.alpha3.moddownloader.ModDesc
import org.alpha3.moddownloader.ModDownloader
import org.alpha3.moddownloader.ModDownloaderConfig
import org.alpha3.moddownloader.ModDownloaderHost
import org.alpha3.moddownloader.ModGame
import org.alpha3.moddownloader.ModListManager
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What Alpha3 adds to the mod downloader for Morrowind. */
class DownloaderPluginsTest {
    private val dir = Files.createTempDirectory("downloader").toFile()

    @BeforeTest
    fun install() = ModDownloader.install(
        ModDownloaderConfig(
            game = ModGame("morrowind", 100, "Morrowind"),
            storageDir = { dir.path },
            preferences = PreferenceDataStoreFactory.createWithPath { "$dir/test.preferences_pb".toPath() },
            database = { error("not needed") },
            host = object : ModDownloaderHost {
                override fun openNexusPage(url: String) {}
                override fun openSignIn(url: String) {}
                override fun openLink(url: String, label: String, fileName: String?) {}
            },
            plugins = listOf(ModdingOpenMWPlugin, WabbajackPlugin, OpenMWListsPlugin),
        )
    )

    @AfterTest
    fun clean() { dir.deleteRecursively() }

    @Test
    fun listsOffered() =
        assertEquals(listOf("i-heart-vanilla", "total-overhaul", "path-of-the-incarnate"), ModListManager.availableLists.toList())

    private fun resolve(mod: ModDesc) = runBlocking { ModdingOpenMWPlugin.resolve(mod) }

    @Test
    fun siteLinks() {
        val own = resolve(ModDesc(slug = "a", url = "/files/a.7z", downloadInfo = listOf(DownloadInfo(fileName = "x"))))!!
        assertEquals("https://modding-openmw.com/files/a.7z", own.dlUrl)
        assertEquals("a.7z", own.downloadInfo.single().fileName)

        // A link the list states is kept
        val stated = ModDesc(slug = "a", url = "/mods/a/", downloadInfo = listOf(DownloadInfo(fileName = "x.zip", directDownload = "https://gitlab.com/x.zip")))
        assertEquals(stated, resolve(stated))

        val baturin = resolve(ModDesc(slug = "a", url = "https://baturin.org/misc/morrowind-mods/#some-mod", downloadInfo = listOf(DownloadInfo())))!!
        assertEquals("https://baturin.org/misc/morrowind-mods/some_mod.zip", baturin.downloadInfo.single().directDownload)

        assertNull(resolve(ModDesc(url = "https://gitlab.com/a/b")))
    }

    @Test
    fun guideStepsAreNoMods() {
        assertFalse(ModdingOpenMWPlugin.accepts(ModDesc(name = "Install OpenMW")))
        assertTrue(ModdingOpenMWPlugin.accepts(ModDesc(name = "Tamriel Rebuilt")))
        assertTrue(ModdingOpenMWPlugin.hides("something-wip"))
    }

    /** The site's JSON through the library's classes to the actions this app runs. */
    @Test
    fun actions() {
        val json = """[{"name":"M","slug":"m","download_info":[{"file_name":"m.7z","extract_to":"M","actions":[
            {"action":"clean","path":"M/m.esp","arguments":["clean","--all"]},{"action":"copy","srcs":["a","b"],"dst":"c","force":true}]}]}]"""
        val info = ModListManager.json.decodeFromString<List<ModDesc>>(json).single().downloadInfo.single().forList("l")
        val actions = info.actionsFor("l").map { ModListManager.json.decodeFromJsonElement<ModAction>(it) }
        assertEquals(listOf("clean", "copy"), actions.map { it.action })
        assertEquals(listOf("a", "b"), actions[1].srcs)
        assertEquals(true, actions[1].force)
    }

    @Test
    fun mergingALoadOrder() {
        val order = listOf("data=\"\${GAME}\"", "fallback-archive=Morrowind.bsa", "content=Morrowind.esm", "#content=Off.esp")
        val found = listOf("data=\"\${MODS}/Nexus/A\"", "fallback-archive=A.bsa", "content=A.esp", "content=off.esp")
        assertEquals(
            listOf("data=\"\${GAME}\"", "data=\"\${MODS}/Nexus/A\"", "fallback-archive=Morrowind.bsa", "fallback-archive=A.bsa",
                "content=Morrowind.esm", "content=A.esp", "#content=Off.esp").sorted(),
            OpenMWLists.merge(order, found).sorted(),
        )
    }

    @Test
    fun wabbajackPaths() {
        val moved = Wabbajack.movePaths(
            listOf("data=\"C:\\MO2\\mods\\A\"", "data=\"D:\\Morrowind\\Data Files\"", "data=\"C:\\MO2\\overwrite\"", "content=A.esp"), "/root", "/game/Data Files")
        assertEquals(listOf("data=\"/root/mods/A\"", "data=\"/game/Data Files\"", "data=\"/root/overwrite\"", "content=A.esp"), moved)
    }
}
