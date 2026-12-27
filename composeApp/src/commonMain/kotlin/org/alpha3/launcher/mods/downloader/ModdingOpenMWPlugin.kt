package org.alpha3.launcher.mods.downloader

import androidx.compose.ui.graphics.Color
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.alpha3.launcher.ui.view.addCustomLog
import org.alpha3.launcher.utils.Log
import org.alpha3.moddownloader.CustomLists
import org.alpha3.moddownloader.ModDesc
import org.alpha3.moddownloader.ModDownloaderPlugin
import org.alpha3.moddownloader.ModHttp
import org.alpha3.moddownloader.ModListManager

/**
 * modding-openmw.com: its mod lists, the openmw.cfg it generates for each, and the links of the sites its lists use
 * besides Nexus and GitLab (its own files, baturin.org, and mw.modhistory.com through the Wayback Machine).
 */
object ModdingOpenMWPlugin : ModDownloaderPlugin() {
    private const val SITE = "https://modding-openmw.com"

    // The site's guide steps and desktop tools, which are not mods to install
    private val notMods = setOf(
        "Buy and Install Morrowind",
        "Install OpenMW",
        "Set your Site Settings",
        "Folder Deploy Script",
        "How to Install Mods",
        "S3LightFixes",
        "MOMW Tools Pack",
    )

    override val defaultLists = listOf("i-heart-vanilla", "total-overhaul")

    override suspend fun listNames(): List<String> =
        Json.decodeFromString<List<String>>(ModHttp.getText("$SITE/lists/json"))
            .filter { !it.endsWith("-wip") && !it.contains("one-day-morrowind-modernization") }

    override suspend fun fetchList(list: String): List<ModDesc> =
        ModListManager.json.decodeFromString(ModHttp.getText("$SITE/lists/$list/json"))

    override fun accepts(mod: ModDesc) = mod.name !in notMods

    override fun hides(list: String) = list.contains("-wip")

    // ---- the generated openmw.cfg

    private var generated: Pair<String, String>? = null

    /** The openmw.cfg the site generated for [list] in this run, or null when it has none or could not be reached. */
    fun configOf(list: String): String? = generated?.takeIf { it.first == list }?.second

    override suspend fun duringRun(list: String) {
        generated = null
        if (Wabbajack.isWabbajack(list) || CustomLists.isCreated(list)) return
        val config = parseOpenMWConfig(fetchJsonFromUrl("$SITE/api/cfg-generator/$list"))
        val saved = saveConfigToFile("$list.cfg", formatOpenMWConfig(config))
        generated = list to saved.absolutePath
        Log.d("ConfigSave", "Saved to ${saved.absolutePath}")
    }

    // ---- links

    override suspend fun resolve(mod: ModDesc): ModDesc? = when {
        mod.url.startsWith("/") -> ownFile(mod)
        mod.url.contains("web.archive.org") -> modHistory(mod)
        mod.url.startsWith("https://baturin.org") -> {
            val (link, fileName) = baturinLink(mod)
            mod.copy(downloadInfo = mod.downloadInfo.map { it.copy(directDownload = link, fileName = fileName) }, dlUrl = link)
        }
        else -> null
    }

    private fun ownFile(mod: ModDesc): ModDesc {
        val link = "$SITE${mod.url}"
        val fileName = mod.url.substringAfterLast('/').takeIf { it.isNotBlank() } ?: "${mod.slug}.zip"
        // The list may already give a real link (e.g. a GitLab archive) with the mod's page as its url;
        // only entries without one are files hosted on the list's own site.
        return mod.copy(
            downloadInfo = mod.downloadInfo.map { if (!it.directDownload.isNullOrEmpty()) it else it.copy(directDownload = link, fileName = fileName) },
            dlUrl = if (mod.downloadInfo.any { !it.directDownload.isNullOrEmpty() }) mod.dlUrl else link,
        )
    }

    /** baturin.org hosts its mods as morrowind-mods/<fragment of the mod's url, with '_' for '-'>.zip */
    internal fun baturinLink(mod: ModDesc): Pair<String, String> {
        val fragment = mod.url.substringAfterLast("#")
        val name = if (fragment.isNotBlank() && fragment != mod.url) fragment else mod.slug
        val fileName = "${name.replace("-", "_")}.zip"
        return "https://baturin.org/misc/morrowind-mods/$fileName" to fileName
    }

    private suspend fun modHistory(mod: ModDesc): ModDesc {
        val id = mod.url.substringAfterLast('-').takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
        val link = latestCapture("https://web.archive.org/cdx/search/cdx?url=mw.modhistory.com/file.php?id=$id&output=json&sort=descending&limit=1")
        if (link == null) {
            addCustomLog("Archive.org error: Mod not found for ${mod.slug}", textSize = 10, textColor = Color.Red)
            return mod
        }
        addCustomLog("Archive.org Link: $link", textSize = 10, textColor = Color.Cyan)
        val fileName = mod.dlUrl?.replace("/files/", "")
        return mod.copy(downloadInfo = mod.downloadInfo.map { it.copy(directDownload = link, fileName = fileName) })
    }

    /** The newest Wayback Machine capture of the modhistory file the archived page links to. */
    private suspend fun latestCapture(archivedUrl: String): String? = try {
        // The archived page, and the file it mentions
        val file = Regex("""https?://mw\.modhistory\.com/file\.php\?id=\d+""").find(ModHttp.getText(archivedUrl, userAgent = null))?.value
        // Its newest capture
        val captures = file?.let {
            val address = it.replaceFirst("https?://".toRegex(), "").encodeURLParameter()
            Json.parseToJsonElement(ModHttp.getText("https://web.archive.org/cdx/search/cdx?url=$address&output=json&sort=descending&limit=1", userAgent = null)).jsonArray
        }
        if (captures == null || captures.size < 2) null else {
            val capture = captures[1].jsonArray
            "https://web.archive.org/web/${capture[1].jsonPrimitive.content}if_/${capture[2].jsonPrimitive.content}"
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("WebArchive", "No Wayback capture for $archivedUrl: ${e.message}")
        null
    }
}
