package org.alpha3.launcher.mods.downloader

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.White
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.serialization.json.decodeFromJsonElement
import org.alpha3.launcher.LauncherState.gold
import org.alpha3.launcher.io.File
import org.alpha3.launcher.paths.OpenMWPaths
import org.alpha3.launcher.paths.Profiles
import org.alpha3.launcher.tools.ModAction
import org.alpha3.launcher.tools.PRUNE_MANIFEST
import org.alpha3.launcher.tools.modActionMasterDirs
import org.alpha3.launcher.tools.openmw.PrunedFiles
import org.alpha3.launcher.tools.runModActions
import org.alpha3.launcher.utils.Log
import org.alpha3.launcher.utils.Platform
import org.alpha3.moddownloader.CustomLists
import org.alpha3.moddownloader.DownloadInfo
import org.alpha3.moddownloader.ModDesc
import org.alpha3.moddownloader.ModDownloaderPlugin
import org.alpha3.moddownloader.ModListManager
import org.alpha3.moddownloader.RunResult

/**
 * Installing a mod list for OpenMW: what the list says to do with its files (UMO's actions), an openmw.cfg and a profile
 * of its own once it is downloaded, and the load order organizer.
 */
object OpenMWListsPlugin : ModDownloaderPlugin() {
    override fun newListOrder() = OpenMWLists.vanillaCfg()
    override val newListHint = "It starts with the game's own files; arrange the load order in My lists."
    override fun addedModHint(list: String) = if (CustomLists.isCreated(list)) null else "It is added to the list's openmw.cfg too."

    /** The mod list's own fix-ups (remove, rename, copy, tes3cmd clean); the generated openmw.cfg refers to their results. */
    override fun afterUnpack(list: String, mod: ModDesc, info: DownloadInfo, log: (String) -> Unit, status: (String) -> Unit) {
        val actions = info.actionsFor(list).map { ModListManager.json.decodeFromJsonElement<ModAction>(it) }
        if (actions.isEmpty()) return
        status("Running ${actions.size} actions for ${mod.name}")
        log("Running ${actions.size} actions for ${mod.name} (${info.fileName})")
        val fs = Platform.features.toolFs ?: throw IllegalStateException("This platform has no tool storage")
        val platform = Platform.features.toolPlatform ?: throw IllegalStateException("This platform has no tool storage")
        runModActions(
            fs,
            "$modStorage/Mods/${mod.category}/",
            actions,
            modActionMasterDirs(fs, platform, OpenMWPaths.USER_OPENMW_CFG),
        ) { log("  $it") }
    }

    /** The files that Prune overridden files (Mod tools) deleted. */
    override fun deletedOnPurpose(): (String) -> Boolean {
        val fs = Platform.features.toolFs ?: return { false }
        val pruned = PrunedFiles.load(fs, PRUNE_MANIFEST)
        return { it in pruned }
    }

    override suspend fun finishRun(list: String): RunResult {
        val site = ModdingOpenMWPlugin.configOf(list)
        val cfg = try {
            OpenMWLists.finishConfig(list, site, OpenMWLists.gameDataFiles())
        } catch (e: Exception) {
            Log.e("ProcessModList", "Could not finish the config of $list", e)
            site
        }
        return InstalledProfile(installModListProfile(list, cfg))
    }

    @Composable
    override fun RowScope.ListButtons(list: String) {
        var organizing by remember { mutableStateOf(false) }
        TextButton(onClick = { organizing = true }) { Text("Load order", color = gold) }
        if (organizing) LoadOrderDialog(list) { organizing = false }
    }

    @Composable
    override fun ColumnScope.MyListsEnd() {
        var organizing by remember { mutableStateOf<String?>(null) }
        val profiles = remember(CustomLists.revision) {
            (listOf(Profiles.DEFAULT) + Profiles.list()).distinct()
                .filter { File(Profiles.folderOf(it), "openmw.cfg").isFile }
                .filter { it == Profiles.DEFAULT || it !in CustomLists.created.map(Profiles::sanitize) }
        }
        Text("Installed lists", color = gold, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
        Text("Arrange the openmw.cfg that a list installed to its profile.", color = White.copy(alpha = 0.6f), fontSize = 12.sp)
        for (profile in profiles) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (profile == Profiles.DEFAULT) "Default profile" else profile, color = White, modifier = Modifier.weight(1f))
                TextButton(onClick = { organizing = "profile:$profile" }) { Text("Load order", color = gold) }
            }
        }
        organizing?.let { target -> LoadOrderDialog(target) { organizing = null } }
    }
}

/** What the "mod list installed" popup says about the profile, and its button to switch to it. */
private class InstalledProfile(private val result: ProfileInstall) : RunResult() {
    private val active get() = Profiles.active == result.profile

    override val actionLabel: String? get() = if (active) null else "Switch to ${result.profile}"
    override fun onAction() { Profiles.switchTo(result.profile) }
    override val closeLabel: String get() = if (active) "Close" else "Stay on current"

    @Composable
    override fun ColumnScope.Details() {
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = White.copy(alpha = 0.3f))
        Spacer(modifier = Modifier.height(12.dp))
        Text("Profile: ${result.profile}", color = gold, fontWeight = FontWeight.Bold)
        Text(result.folder, color = White.copy(alpha = 0.7f), fontSize = 10.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            if (result.settingsCopied) "settings.cfg: copied from your default profile."
            else "settings.cfg: the profile already had its own, so it was kept.",
            color = White, fontSize = 12.sp
        )
        if (result.cfgInstalled) {
            Text(
                "openmw.cfg: replaced with ${result.modList}.cfg. It already lists Morrowind, the expansions and every mod, so nothing is added to it.",
                color = White, fontSize = 12.sp
            )
        }
        if (result.disabledEntries > 0) {
            Text(
                "${result.disabledEntries} openmw.cfg entries point at files that were not found and were switched off. See the log.",
                color = Color.Yellow, fontSize = 12.sp
            )
        }
        if (result.problem != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(result.problem, color = Color.Red, fontSize = 12.sp)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text("Saves, screenshots and the navmesh of this list are kept in the profile folder.", color = White.copy(alpha = 0.8f), fontSize = 11.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            if (active) "This profile is active."
            else "Active profile: ${if (Profiles.isDefault) "Default" else Profiles.active}. Switch now to play this list.",
            color = White
        )
    }
}
