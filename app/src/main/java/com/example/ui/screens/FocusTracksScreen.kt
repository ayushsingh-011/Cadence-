package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.core.DateKeys
import com.example.data.BlockType
import com.example.data.DefaultFocusTracks
import com.example.data.EnergyLevel
import com.example.data.TaskItem
import com.example.ui.components.CadenceEmptyState
import com.example.ui.components.CadenceGhostButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPill
import com.example.ui.components.HairlineCheckCircle
import com.example.ui.components.SectionHeading
import com.example.ui.theme.CadenceThemeTokens

@Composable
fun FocusTracksScreen(
    tracks: List<String>,
    allTasks: List<TaskItem>,
    onToggleTask: (TaskItem) -> Unit,
    onAddTaskToTrack: (track: String, title: String, durationMinutes: Int) -> Unit,
    onAddTrack: (String) -> Unit,
    onRenameTrack: (oldName: String, newName: String) -> Unit
) {
    val palette = CadenceThemeTokens.palette
    val safeTracks = tracks.ifEmpty { DefaultFocusTracks }
    var selectedTrack by remember(safeTracks) { mutableStateOf(safeTracks.first()) }
    var showNewTrackDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var quickTaskTitle by remember { mutableStateOf("") }

    val trackTasks = remember(allTasks, selectedTrack) {
        allTasks.filter { it.track.equals(selectedTrack, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeading(
                title = "Focus Tracks",
                subtitle = "Independent workspaces & execution progress",
                trailing = if (safeTracks.size < 6) {
                    {
                        CadenceGhostButton(
                            text = "Track",
                            icon = Icons.Rounded.Add,
                            testTag = "add_track_button",
                            onClick = { showNewTrackDialog = true }
                        )
                    }
                } else null
            )
        }

        // Overview cards carousel
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(safeTracks) { track ->
                    val itemsForTrack = allTasks.filter { it.track.equals(track, ignoreCase = true) }
                    val done = itemsForTrack.count { it.completed }
                    val total = itemsForTrack.size
                    val pct = if (total == 0) 0f else done.toFloat() / total.toFloat()
                    val active = track == selectedTrack

                    GlassCard(
                        highlighted = active,
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(14.dp),
                        onClick = { selectedTrack = track },
                        modifier = Modifier.fillParentMaxWidth(0.56f)
                    ) {
                        Text(
                            text = track,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (active) palette.accent else palette.textPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "$done / $total completed",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textTertiary
                        )
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { pct },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(100.dp)),
                            color = palette.accent,
                            trackColor = palette.glassFillStrong
                        )
                    }
                }
            }
        }

        // Quick-add input inside selected workspace
        item {
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = quickTaskTitle,
                        onValueChange = { if (it.length <= 120) quickTaskTitle = it },
                        placeholder = { Text("Add task to $selectedTrack...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("track_quick_add_input")
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accent)
                            .clickable {
                                if (quickTaskTitle.isNotBlank()) {
                                    onAddTaskToTrack(selectedTrack, quickTaskTitle, 45)
                                    quickTaskTitle = ""
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.background
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = selectedTrack,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                    IconButton(onClick = { showRenameDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Rename track",
                            tint = palette.textTertiary
                        )
                    }
                }
                GlassPill(text = "${trackTasks.count { !it.completed }} OPEN")
            }
        }

        if (trackTasks.isEmpty()) {
            item {
                CadenceEmptyState(
                    icon = Icons.Rounded.Layers,
                    title = "Workspace empty",
                    message = "Add tasks directly into $selectedTrack or let the Daily Brain-Dump Architect route blocks here automatically."
                )
            }
        } else {
            items(trackTasks, key = { it.id }) { task ->
                GlassCard(cornerRadius = 14.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HairlineCheckCircle(
                            checked = task.completed,
                            onToggle = { onToggleTask(task) },
                            contentDescription = "Toggle task ${task.title}"
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (task.completed) palette.textTertiary else palette.textPrimary,
                                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                            )
                            Text(
                                text = "${DateKeys.displayDate(task.scheduledDate)}  •  ${DateKeys.formatDuration(task.durationInt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textTertiary
                            )
                        }
                        GlassPill(text = task.blockTypeEnum.label.uppercase())
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showNewTrackDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewTrackDialog = false },
            containerColor = palette.surfaceElevated,
            title = { Text("New Focus Track", color = palette.textPrimary) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { if (it.length <= 40) newName = it },
                    label = { Text("Track name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onAddTrack(newName.trim())
                            showNewTrackDialog = false
                        }
                    }
                ) {
                    Text("Create", color = palette.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewTrackDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }

    if (showRenameDialog) {
        var renamed by remember(selectedTrack) { mutableStateOf(selectedTrack) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = palette.surfaceElevated,
            title = { Text("Rename Track", color = palette.textPrimary) },
            text = {
                OutlinedTextField(
                    value = renamed,
                    onValueChange = { if (it.length <= 40) renamed = it },
                    label = { Text("Track name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renamed.isNotBlank()) {
                            onRenameTrack(selectedTrack, renamed.trim())
                            selectedTrack = renamed.trim()
                            showRenameDialog = false
                        }
                    }
                ) {
                    Text("Save", color = palette.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}
