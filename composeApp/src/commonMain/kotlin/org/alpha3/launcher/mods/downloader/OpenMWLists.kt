package org.alpha3.launcher.mods.downloader

import kotlinx.coroutines.flow.first
import org.alpha3.launcher.io.File
import org.alpha3.launcher.paths.OpenMWPaths
import org.alpha3.launcher.paths.Profiles
import org.alpha3.launcher.utils.GameFilesPreferences
import org.alpha3.moddownloader.CustomLists
import org.alpha3.moddownloader.ModDesc
import org.alpha3.moddownloader.ModDownloader

/**
 * The openmw.cfg of mod lists. A list made in the app keeps its load order in [org.alpha3.moddownloader.SharedModList.cfg]
 * as openmw.cfg lines: mod folders are written as `${MODS}/<category>/<folder>` and the game's Data Files as `${GAME}`, so
 * the list works on any device, and a line starting with `#` is switched off. The run writes the openmw.cfg from it. A
 * site's list has a generated config instead, which does not know the mods added to it by hand; they are added once a
 * run is done ([finishConfig]).
 */
object OpenMWLists {
    const val MODS = "\${MODS}"
    const val GAME = "\${GAME}"

    private fun fileSafe(name: String) = name.replace(Regex("[/\\\\:*?\"<>|]"), "_")

    /** The load order of a new list: the game's own files only. */
    fun vanillaCfg() = listOf(
        "data=\"$GAME\"",
        "fallback-archive=Morrowind.bsa",
        "fallback-archive=Tribunal.bsa",
        "fallback-archive=Bloodmoon.bsa",
        "content=Morrowind.esm",
        "content=Tribunal.esm",
        "content=Bloodmoon.esm",
    )

    /** The game's Data Files folder, for `${GAME}`. */
    suspend fun gameDataFiles(): String? =
        GameFilesPreferences.getNullablePreference(GameFilesPreferences.GAME_FILES_URI_KEY).first()?.let { "$it/Data Files" }

    fun expand(line: String, game: String?): String =
        line.replace(MODS, "$modStorage/Mods").let { if (game != null) it.replace(GAME, game) else it }

    /**
     * Once a run of [list] is done: a list made in the app gets its openmw.cfg written from its load order (with
     * what its mods brought that the order does not have yet added to it); a site's list gets the mods added to it
     * by hand added to its generated cfg at [sitePath]. Returns the cfg to install, or null when there is none.
     */
    fun finishConfig(list: String, sitePath: String?, game: String?): String? {
        if (Wabbajack.isWabbajack(list)) return Wabbajack.finishConfig(list, game)
        val own = CustomLists.load(list)
        if (own == null) {
            if (sitePath == null || !File(sitePath).isFile) return sitePath
            val added = CustomLists.modsOf(list)
            if (added.isEmpty()) return sitePath
            val cfg = File(sitePath)
            val lines = cfg.readLines().dropLastWhile { it.isBlank() }
            val merged = merge(lines, found(added).map { expand(it, game) })
            if (merged != lines) cfg.writeText(merged.joinToString("\n", postfix = "\n"))
            return sitePath
        }
        val order = merge(own.cfg, found(own.mods))
        if (order != own.cfg) CustomLists.saveCfg(list, order)
        val out = File(modStorage, "${fileSafe(list)}.cfg")
        out.writeText(render(order, game))
        return out.path
    }

    /** A complete openmw.cfg from a load order: the game's fallback values from the default profile, then the order. */
    fun render(order: List<String>, game: String?): String {
        val base = File(OpenMWPaths.BASE_CONFIG, "openmw.cfg")
        val fallback = if (base.isFile) base.readLines().filter {
            val t = it.trim()
            t.startsWith("fallback=") || t.startsWith("encoding=")
        } else emptyList()
        return buildString {
            append("# Made by Alpha3 from the mod list's load order. Arrange it in the mod downloader's list organizer.\n\n")
            fallback.forEach { append(it).append('\n') }
            append('\n')
            order.forEach { append(expand(it, game)).append('\n') }
        }
    }

    /**
     * Puts a list's load order into the openmw.cfg of the profile it was installed to, if it was, so the game uses
     * the organizer's order without another run. Returns that file, or null.
     */
    fun applyToProfile(list: String, game: String?): String? {
        val own = CustomLists.load(list) ?: return null
        val target = File(Profiles.folderOf(Profiles.sanitize(list)), "openmw.cfg")
        if (!target.isFile) return null
        target.writeText(render(own.cfg, game))
        return target.path
    }

    /** What the unpacked files of [mods] bring: data folders, archives and plugins, as cfg lines. */
    fun found(mods: List<ModDesc>): List<String> {
        val lines = mutableListOf<String>()
        for (mod in mods) for (info in mod.downloadInfo) {
            for (root in dataRoots(File(ModDownloader.modFolder(mod, info)))) {
                val inside = root.path.removePrefix("$modStorage/Mods")
                lines += "data=\"$MODS$inside\""
                for (child in root.listFiles().orEmpty().filter { it.isFile }.sortedWith(LoadOrder.fileOrder)) {
                    val ext = child.name.substringAfterLast('.', "").lowercase()
                    if (ext == "bsa") lines += "fallback-archive=${child.name}"
                    else if (ext in LoadOrder.contentExtensions) lines += "content=${child.name}"
                }
            }
        }
        return lines
    }

    /**
     * [order] with the lines of [found] that it lacks: data folders after its last data folder, archives after its
     * last archive, plugins at the end. A line it has switched off (`#...`) counts as had.
     */
    fun merge(order: List<String>, found: List<String>): List<String> {
        val key = { line: String -> line.trim().removePrefix("#").trim().lowercase() }
        val have = order.map(key).toMutableSet()
        val haveContent = order.map(key).filter { it.startsWith("content=") }.map { it.substringAfter('=').trim() }.toMutableSet()
        val lines = order.toMutableList()
        val data = mutableListOf<String>()
        val archives = mutableListOf<String>()
        val content = mutableListOf<String>()
        for (line in found) {
            val k = key(line)
            when {
                k in have -> {}
                k.startsWith("data=") -> data += line
                k.startsWith("fallback-archive=") -> archives += line
                k.startsWith("content=") -> if (haveContent.add(k.substringAfter('='))) content += line
            }
            have += k
        }
        fun insertAfterLast(prefix: String, new: List<String>) {
            if (new.isEmpty()) return
            val at = lines.indexOfLast { key(it).startsWith(prefix) }
            if (at >= 0) lines.addAll(at + 1, new) else lines.addAll(new)
        }
        insertAfterLast("data=", data)
        insertAfterLast("fallback-archive=", archives)
        insertAfterLast("content=", content)
        return lines
    }

    /**
     * The data folders in an unpacked archive: the folder itself when it is one, otherwise the shallowest ones below
     * it (an archive's "Data Files" folder, or a FOMOD's numbered options, in name order).
     */
    fun dataRoots(root: File): List<File> {
        if (!root.isDirectory) return emptyList()
        var level = listOf(root)
        repeat(4) {
            val found = level.filter(LoadOrder::isDataFolder)
            if (found.isNotEmpty()) return found
            level = level.flatMap { dir ->
                dir.listFiles().orEmpty().filter { it.isDirectory && !it.name.equals("fomod", ignoreCase = true) }
                    .sortedBy { it.name.lowercase() }
            }
            if (level.isEmpty()) return emptyList()
        }
        return emptyList()
    }
}
