package org.alpha3.launcher.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** "Alpha3 3.2 is available", under the launcher's screens, while there is a newer release. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdateBanner(modifier: Modifier = Modifier) {
    LaunchedEffect(Unit) { AppUpdates.checkOnStart() }
    val release = AppUpdates.available ?: return
    val progress = AppUpdates.progress
    var showNotes by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.padding(12.dp).widthIn(max = 460.dp).fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)) {
            Text("Alpha3 ${release.tag} is available", fontWeight = FontWeight.SemiBold)
            AppUpdates.message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            if (progress != null) {
                Text("Downloading: ${(progress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)
            ) {
                if (progress != null) {
                    TextButton(onClick = { AppUpdates.cancel() }) { Text("Cancel") }
                } else {
                    if (release.notes.isNotEmpty()) TextButton(onClick = { showNotes = true }) { Text("What's new") }
                    TextButton(onClick = { AppUpdates.later() }) { Text("Later") }
                    Button(onClick = { AppUpdates.update() }) { Text("Update") }
                }
            }
        }
    }

    if (showNotes) AlertDialog(
        onDismissRequest = { showNotes = false },
        title = { Text("What's new in ${release.tag}") },
        text = { Text(release.notes, Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = { showNotes = false }) { Text("Close") } }
    )
}
