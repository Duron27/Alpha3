package org.alpha3.launcher.mods.downloader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.White
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.alpha3.launcher.io.File
import org.alpha3.launcher.paths.Profiles
import org.alpha3.launcher.LauncherState.customColor
import org.alpha3.launcher.LauncherState.gold
import org.alpha3.moddownloader.CustomLists
import org.alpha3.moddownloader.DownloaderButton
import org.alpha3.moddownloader.DownloaderDialog
import org.alpha3.moddownloader.DownloaderHeader

private val dim = White.copy(alpha = 0.6f)

/**
 * Arranges a load order: [target] is a list made in the app (its own order, put into its profile as well when it
 * was installed) or "profile:<name>" (that profile's openmw.cfg).
 */
@Composable
internal fun LoadOrderDialog(target: String, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val profile = target.removePrefix("profile:").takeIf { target.startsWith("profile:") }
    val title = when {
        profile == null -> target
        profile == Profiles.DEFAULT -> "Default profile"
        else -> profile
    }
    var game by remember { mutableStateOf<String?>(null) }
    var source by remember { mutableStateOf<LoadOrder?>(null) }
    val order = remember { mutableStateMapOf<LoadOrder.Kind, List<LoadOrder.Entry>>() }
    var kind by remember { mutableStateOf(LoadOrder.Kind.CONTENT) }
    var dirty by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    // The plugin order before the last sort, until something else changes it
    var beforeSort by remember { mutableStateOf<List<LoadOrder.Entry>?>(null) }
    var hasBackup by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }
    var reloads by remember { mutableStateOf(0) }
    var sorting by remember { mutableStateOf(false) }
    // What LOOT said about each plugin at the last sort, by lower-case name
    var notes by remember { mutableStateOf<Map<String, List<LootSort.Message>>>(emptyMap()) }

    LaunchedEffect(target, reloads) {
        game = OpenMWLists.gameDataFiles()
        val lines = withContext(Dispatchers.IO) {
            hasBackup = LoadOrderBackup.exists(target)
            if (profile != null) File(Profiles.folderOf(profile), "openmw.cfg").takeIf { it.isFile }?.readLines().orEmpty()
            else CustomLists.load(target)?.cfg.orEmpty()
        }
        val parsed = LoadOrder(lines)
        source = parsed
        order.clear()
        order.putAll(parsed.entries)
        dirty = false
        beforeSort = null
        notes = emptyMap()
    }

    fun move(from: Int, to: Int) {
        val items = order[kind].orEmpty().toMutableList()
        if (to !in items.indices) return
        items.add(to, items.removeAt(from))
        order[kind] = items
        dirty = true
        beforeSort = null
    }

    fun save() {
        val parsed = source ?: return
        val lines = parsed.write(order)
        scope.launch {
            message = try {
                withContext(Dispatchers.IO) {
                    // What was saved before is kept, so Restore previous can bring it back
                    LoadOrderBackup.keep(target, LoadOrderBackup.current(target))
                    hasBackup = true
                    if (profile != null) {
                        File(Profiles.folderOf(profile), "openmw.cfg").writeText(lines.joinToString("\n", postfix = "\n"))
                        "Saved to the profile's openmw.cfg"
                    } else {
                        CustomLists.saveCfg(target, lines)
                        if (OpenMWLists.applyToProfile(target, game) != null) "Saved, and put into the $target profile"
                        else "Saved. It is used when the list is installed."
                    }
                }
            } catch (e: Exception) {
                "Could not save: ${e.message}"
            }
            dirty = false
            beforeSort = null
            source = LoadOrder(lines)
        }
    }

    // A plugin's file, looked for in the switched-on data folders, last folder first (as OpenMW does)
    fun find(name: String): File? = order[LoadOrder.Kind.DATA].orEmpty().filter { it.enabled }.asReversed().firstNotNullOfOrNull { d ->
        File(OpenMWLists.expand(d.value, game).removeSurrounding("\""), name).takeIf { it.isFile }
    }

    DownloaderDialog(onDismiss) {
        Column(Modifier.fillMaxSize()) {
            DownloaderHeader("Load order: $title", onDismiss)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                for (k in LoadOrder.Kind.entries) {
                    val count = order[k]?.size ?: 0
                    if (count == 0 && k == LoadOrder.Kind.GROUNDCOVER) continue
                    val on = k == kind
                    val changed = movedCount(source?.entries?.get(k).orEmpty(), order[k].orEmpty())
                    Text(
                        "${k.title} ($count" + (if (changed > 0) " · $changed moved" else "") + ")",
                        color = if (on) Color.Black else gold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(end = 6.dp)
                            .background(if (on) gold else customColor, RoundedCornerShape(14.dp))
                            .border(1.dp, gold, RoundedCornerShape(14.dp))
                            .clickable { kind = k }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            Text(
                when (kind) {
                    LoadOrder.Kind.DATA -> "Later folders win: a file in a lower folder replaces the same file above it."
                    LoadOrder.Kind.CONTENT -> "Plugins load top to bottom; each must come after its masters."
                    else -> "Loaded top to bottom."
                },
                color = dim, fontSize = 12.sp,
            )
            val items = order[kind].orEmpty()
            val savedIndex = remember(source, kind) {
                source?.entries?.get(kind).orEmpty().withIndex().associate { (i, e) -> e.value.lowercase() to i }
            }
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                itemsIndexed(items, key = { i, e -> "$i:${e.value}" }) { index, entry ->
                    val was = savedIndex[entry.value.lowercase()]
                    val moved = was != null && was != index
                    Column(
                        Modifier.fillMaxWidth()
                            .background(if (moved) gold.copy(alpha = 0.12f) else Color.Transparent, RoundedCornerShape(6.dp))
                    ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1}", color = dim, fontSize = 11.sp, modifier = Modifier.width(28.dp))
                        Checkbox(
                            checked = entry.enabled,
                            onCheckedChange = { on ->
                                order[kind] = items.toMutableList().also { it[index] = entry.copy(enabled = on) }
                                dirty = true
                                beforeSort = null
                            },
                            colors = CheckboxDefaults.colors(checkedColor = gold, uncheckedColor = dim),
                        )
                        Text(
                            entry.label,
                            color = if (entry.enabled) White else dim,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { move(index, index - 1) }, enabled = index > 0, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.ArrowUpward, "Up", tint = if (index > 0) gold else dim)
                        }
                        if (moved) {
                            Text(
                                (if (was!! > index) "↑" else "↓") + " was ${was + 1}",
                                color = gold, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                        IconButton(onClick = { move(index, index + 1) }, enabled = index < items.lastIndex, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.ArrowDownward, "Down", tint = if (index < items.lastIndex) gold else dim)
                        }
                    }
                    if (kind == LoadOrder.Kind.CONTENT) {
                        for (note in notes[entry.value.lowercase()].orEmpty()) {
                            Text(
                                (when (note.level) { "error" -> "✖ "; "warning" -> "⚠ "; else -> "ℹ " }) + note.text,
                                color = when (note.level) { "error" -> Color(0xFFE57373); "warning" -> Color(0xFFFFB74D); else -> dim },
                                fontSize = 11.sp,
                                modifier = Modifier.padding(start = 76.dp, end = 8.dp, bottom = 4.dp),
                            )
                        }
                    }
                    }
                }
            }
            message?.let { Text(it, color = dim, fontSize = 13.sp) }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Sorting only ever happens here, when asked, and can be undone before or after saving
                val undo = beforeSort
                if (kind == LoadOrder.Kind.CONTENT && undo == null && LootSort.available) {
                    OutlinedButton(enabled = !sorting, onClick = {
                        sorting = true
                        message = "LOOT is sorting…"
                        scope.launch {
                            try {
                                val folders = order[LoadOrder.Kind.DATA].orEmpty().filter { it.enabled }
                                    .map { OpenMWLists.expand(it.value, game).removeSurrounding("\"") }
                                val result = LootSort.sort(items, folders, ::find)
                                notes = result.messages.groupBy { it.plugin.lowercase() }
                                val skipped = if (result.skipped.isEmpty()) "" else
                                    " ${result.skipped.size} switched off or not installed stayed where they were."
                                val said = if (result.messages.isEmpty()) "" else " LOOT has ${result.messages.size} notes, shown under the plugins."
                                if (result.order == items) {
                                    message = "LOOT keeps this order.$said$skipped"
                                } else {
                                    beforeSort = items
                                    order[LoadOrder.Kind.CONTENT] = result.order
                                    dirty = true
                                    message = "Sorted by LOOT. Moved plugins are marked; check them, then save or undo.$said$skipped"
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                message = "LOOT could not sort: ${e.message}"
                            } finally {
                                sorting = false
                            }
                        }
                    }, border = BorderStroke(1.dp, gold)) {
                        if (sorting) CircularProgressIndicator(color = gold, modifier = Modifier.size(16.dp))
                        else Text("Sort with LOOT", color = gold)
                    }
                }
                if (kind == LoadOrder.Kind.CONTENT && undo == null && !LootSort.available) {
                    OutlinedButton(onClick = {
                        val sorted = LoadOrder.sortPlugins(items, ::find)
                        if (sorted == items) {
                            message = "Already in an order that loads every plugin after its masters."
                        } else {
                            beforeSort = items
                            order[LoadOrder.Kind.CONTENT] = sorted
                            dirty = true
                            message = "Sorted by the masters each plugin needs. Check it, then save, or undo."
                        }
                    }, border = BorderStroke(1.dp, gold)) { Text("Sort by masters", color = gold) }
                }
                if (undo != null) {
                    OutlinedButton(onClick = {
                        order[LoadOrder.Kind.CONTENT] = undo
                        beforeSort = null
                        notes = emptyMap()
                        message = "Sort undone"
                    }, border = BorderStroke(1.dp, gold)) { Text("Undo sort", color = gold) }
                }
                if (dirty) {
                    OutlinedButton(onClick = { reloads++; message = "Back to the saved order" }, border = BorderStroke(1.dp, gold)) {
                        Text("Revert", color = gold)
                    }
                }
                if (hasBackup && !dirty) {
                    OutlinedButton(onClick = { confirmRestore = true }, border = BorderStroke(1.dp, gold)) {
                        Text("Restore previous", color = gold)
                    }
                }
                DownloaderButton("Save", enabled = dirty && source != null) { save() }
            }
        }
    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text("Restore the previous order?") },
            text = { Text("The load order goes back to what it was before the last save. The order now becomes the one Restore previous brings back.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = false
                    scope.launch {
                        message = try {
                            withContext(Dispatchers.IO) { LoadOrderBackup.swap(target, game) }
                            "Restored the previous order"
                        } catch (e: Exception) {
                            "Could not restore it: ${e.message}"
                        }
                        reloads++
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text("Cancel") } },
        )
    }
}

/**
 * The order before the last save of the organizer, one per list or profile, in OpenMW/loadorder-backups. Restoring
 * swaps it with the current one, so a restore can be undone the same way.
 */
private object LoadOrderBackup {
    private fun file(target: String) =
        File("$modStorage/loadorder-backups", "${target.replace(Regex("[/\\\\:*?\"<>|]"), "_").ifBlank { "default" }}.cfg")

    fun exists(target: String) = file(target).isFile

    /** The saved lines of [target] now: a profile's openmw.cfg, or a list made in the app's load order. */
    fun current(target: String): List<String> {
        val profile = target.removePrefix("profile:").takeIf { target.startsWith("profile:") }
        return if (profile != null) File(Profiles.folderOf(profile), "openmw.cfg").takeIf { it.isFile }?.readLines().orEmpty()
        else CustomLists.load(target)?.cfg.orEmpty()
    }

    fun keep(target: String, lines: List<String>) {
        if (lines.isEmpty()) return
        File("$modStorage/loadorder-backups").mkdirs()
        file(target).writeText(lines.joinToString("\n", postfix = "\n"))
    }

    fun swap(target: String, game: String?) {
        val backup = file(target).takeIf { it.isFile }?.readLines()?.dropLastWhile { it.isBlank() } ?: return
        keep(target, current(target))
        val profile = target.removePrefix("profile:").takeIf { target.startsWith("profile:") }
        if (profile != null) {
            File(Profiles.folderOf(profile), "openmw.cfg").writeText(backup.joinToString("\n", postfix = "\n"))
        } else {
            CustomLists.saveCfg(target, backup)
            OpenMWLists.applyToProfile(target, game)
        }
    }
}

/** How many entries of [now] are at another place than in [saved]. */
private fun movedCount(saved: List<LoadOrder.Entry>, now: List<LoadOrder.Entry>): Int {
    val at = saved.withIndex().associate { (i, e) -> e.value.lowercase() to i }
    return now.withIndex().count { (i, e) -> at[e.value.lowercase()]?.let { it != i } == true }
}
