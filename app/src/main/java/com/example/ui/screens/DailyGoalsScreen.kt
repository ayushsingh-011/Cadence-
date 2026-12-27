package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CalendarSyncHelper
import com.example.core.DateKeys
import com.example.core.ReportShareCardHelper
import com.example.data.BlockType
import com.example.data.BurnoutRisk
import com.example.data.DailyRoutine
import com.example.data.EnergyLevel
import com.example.data.TaskItem
import com.example.data.ThemeMode
import com.example.data.UserProfile
import com.example.ui.components.CadenceAccentButton
import com.example.ui.components.CadenceEmptyState
import com.example.ui.components.CadenceGhostButton
import com.example.ui.components.CadencePrimaryButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPill
import com.example.ui.components.HairlineCheckCircle
import com.example.ui.components.SectionHeading
import com.example.ui.components.SpecularDivider
import com.example.ui.theme.CadenceThemeTokens
import com.example.ui.theme.TabularMetricStyle

@Composable
fun DailyGoalsScreen(
    profile: UserProfile?,
    selectedDateKey: String,
    energyMode: String,
    tasksForDate: List<TaskItem>,
    routine: DailyRoutine?,
    isArchitecting: Boolean,
    isRebalancing: Boolean,
    aiError: String?,
    themeMode: ThemeMode,
    onSelectDate: (String) -> Unit,
    onSelectEnergyMode: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onOpenCommandPalette: () -> Unit,
    onSignOut: () -> Unit,
    onArchitectRoutine: (String) -> Unit,
    onRebalanceDay: () -> Unit,
    onDismissAiError: () -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onDeleteTask: (String) -> Unit,
    onStartFocus: (TaskItem) -> Unit,
    onAddManualTask: (
        title: String,
        description: String,
        track: String,
        blockType: BlockType,
        energyLevel: EnergyLevel,
        startTime: String,
        durationMinutes: Int
    ) -> Unit,
    onMessage: (String) -> Unit
) {
    val palette = CadenceThemeTokens.palette
    val context = LocalContext.current
    val todayKey = remember { DateKeys.todayKey() }
    val tomorrowKey = remember { DateKeys.tomorrowKey() }

    var brainDump by remember(selectedDateKey) { mutableStateOf(routine?.rawBrainDump.orEmpty()) }
    var showComposer by remember { mutableStateOf(true) }
    var showAddDialog by remember { mutableStateOf(false) }

    val nextTask = remember(tasksForDate) {
        tasksForDate.firstOrNull { !it.completed && it.blockTypeEnum != BlockType.RECOVERY }
            ?: tasksForDate.firstOrNull { !it.completed }
    }

    val completedCount = tasksForDate.count { it.completed }
    val deepWorkMins = tasksForDate.filter { it.blockTypeEnum == BlockType.DEEP_WORK }.sumOf { it.durationInt }
    val recoveryMins = tasksForDate.filter { it.blockTypeEnum == BlockType.RECOVERY }.sumOf { it.durationInt }
    val dailyXp = if (profile?.dailyXpDate == todayKey) profile.dailyXp else 0L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = DateKeys.displayDate(selectedDateKey).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textTertiary
                    )
                    Text(
                        text = "Daily Goals",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenCommandPalette,
                        modifier = Modifier.testTag("command_palette_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Quick command",
                            tint = palette.textSecondary
                        )
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Contrast,
                            contentDescription = if (themeMode == ThemeMode.OLED) "Switch to Obsidian Dark" else "Switch to Pure OLED Black",
                            tint = palette.textSecondary
                        )
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Logout,
                            contentDescription = "Sign out",
                            tint = palette.textSecondary
                        )
                    }
                }
            }
        }

        // Date switcher + daily XP cap pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.glassFill)
                        .border(1.dp, palette.glassBorder, RoundedCornerShape(12.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    DateSegmentChip(
                        label = "Today",
                        active = selectedDateKey == todayKey,
                        onClick = { onSelectDate(todayKey) }
                    )
                    DateSegmentChip(
                        label = "Tomorrow",
                        active = selectedDateKey == tomorrowKey,
                        onClick = { onSelectDate(tomorrowKey) }
                    )
                }

                GlassPill(
                    text = "$dailyXp / 300 XP",
                    accent = dailyXp > 0L
                )
            }
        }

        // Prominent "Do This Next" active agent card
        item {
            GlassCard(
                highlighted = true,
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassPill(text = "DO THIS NEXT", accent = true)
                    if (routine != null) {
                        val riskTint = when (routine.riskEnum) {
                            BurnoutRisk.LOW -> palette.accent
                            BurnoutRisk.MODERATE -> palette.caution
                            BurnoutRisk.ELEVATED -> palette.danger
                        }
                        GlassPill(text = routine.riskEnum.label.uppercase(), tint = riskTint)
                    }
                }
                Spacer(Modifier.height(12.dp))
                val headline = nextTask?.title
                    ?: routine?.nextActionTitle?.takeIf { it.isNotBlank() }
                    ?: "Dump tomorrow's tasks below to generate your single next action."
                val reason = nextTask?.description?.takeIf { it.isNotBlank() }
                    ?: routine?.nextActionReason?.takeIf { it.isNotBlank() }
                    ?: "Eliminates decision fatigue by isolating one high-momentum block at a time."

                Text(
                    text = headline,
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                if (nextTask != null) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CadenceAccentButton(
                            text = "Focus ${nextTask.durationInt}m",
                            icon = Icons.Rounded.PlayArrow,
                            testTag = "do_next_focus_button",
                            modifier = Modifier.weight(1f),
                            onClick = { onStartFocus(nextTask) }
                        )
                        CadenceGhostButton(
                            text = "Done",
                            icon = Icons.Rounded.Check,
                            testTag = "do_next_done_button",
                            onClick = { onToggleTask(nextTask) }
                        )
                    }
                }
            }
        }

        // Compact pacing telemetry bar
        item {
            GlassCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "$completedCount/${tasksForDate.size}",
                            style = TabularMetricStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text("DONE", style = MaterialTheme.typography.labelSmall, color = palette.textTertiary)
                    }
                    Column {
                        Text(
                            text = DateKeys.formatDuration(deepWorkMins),
                            style = TabularMetricStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text("DEEP WORK", style = MaterialTheme.typography.labelSmall, color = palette.textTertiary)
                    }
                    Column {
                        Text(
                            text = DateKeys.formatDuration(recoveryMins),
                            style = TabularMetricStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                            color = palette.accent
                        )
                        Text("RECOVERY", style = MaterialTheme.typography.labelSmall, color = palette.textTertiary)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${profile?.currentStreak ?: 0L}d",
                            style = TabularMetricStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text("STREAK", style = MaterialTheme.typography.labelSmall, color = palette.textTertiary)
                    }
                }
            }
        }

        // Brain-Dump -> Anti-Burnout Routine Architect
        item {
            GlassCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showComposer = !showComposer },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Brain-Dump Architect",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Convert raw text into energy-matched sprints & recovery",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Toggle brain dump input",
                        tint = palette.textSecondary
                    )
                }

                AnimatedVisibility(visible = showComposer) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Energy Mode selector (Sharp / Balanced / Low Battery)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Sharp", "Balanced", "Low Battery").forEach { mode ->
                                val active = mode == energyMode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(if (active) palette.accent.copy(alpha = 0.16f) else palette.glassFill)
                                        .border(
                                            1.dp,
                                            if (active) palette.accent else palette.glassBorder,
                                            RoundedCornerShape(100.dp)
                                        )
                                        .clickable { onSelectEnergyMode(mode) }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) palette.accent else palette.textSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = brainDump,
                            onValueChange = { if (it.length <= 4000) brainDump = it },
                            placeholder = {
                                Text(
                                    "Finish quarterly spec, debug auth race, reply to 4 emails, 45m strength session, review reading notes...",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.glassBorderAccent,
                                unfocusedBorderColor = palette.glassBorderStrong,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary,
                                focusedContainerColor = palette.background.copy(alpha = 0.55f),
                                unfocusedContainerColor = palette.background.copy(alpha = 0.4f),
                                cursorColor = palette.accent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("brain_dump_input")
                        )

                        if (aiError != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.danger.copy(alpha = 0.12f))
                                    .border(1.dp, palette.danger.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = aiError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.danger,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onDismissAiError) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss error", tint = palette.danger)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CadencePrimaryButton(
                                text = if (isArchitecting) "Structuring..." else "Architect Routine",
                                loading = isArchitecting,
                                testTag = "architect_routine_button",
                                modifier = Modifier.weight(1f),
                                onClick = { onArchitectRoutine(brainDump) }
                            )
                            CadenceGhostButton(
                                text = "Add Block",
                                icon = Icons.Rounded.Add,
                                testTag = "add_manual_task_button",
                                onClick = { showAddDialog = true }
                            )
                        }
                    }
                }
            }
        }

        // Strategy note if AI created one
        if (routine != null && routine.agentStrategy.isNotBlank()) {
            item {
                Text(
                    text = routine.agentStrategy,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        // Timeline header with Rebalance My Day + .ics export
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading(
                    title = "Energy Timeline",
                    subtitle = if (tasksForDate.isEmpty()) "No blocks scheduled" else "${tasksForDate.size} ordered blocks"
                )
                if (tasksForDate.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (tasksForDate.any { !it.completed }) {
                            CadenceGhostButton(
                                text = if (isRebalancing) "Rebalancing..." else "Rebalance Day",
                                icon = Icons.Rounded.AutoFixHigh,
                                enabled = !isRebalancing,
                                testTag = "rebalance_day_button",
                                modifier = Modifier.weight(1f),
                                onClick = onRebalanceDay
                            )
                        }
                        CadenceGhostButton(
                            text = "Export .ics",
                            icon = Icons.Rounded.FileDownload,
                            testTag = "export_ics_button",
                            onClick = {
                                val ok = ReportShareCardHelper.exportScheduleAsIcs(context, selectedDateKey, tasksForDate)
                                if (!ok) onMessage("Unable to export calendar file.")
                            }
                        )
                    }
                }
            }
        }

        if (tasksForDate.isEmpty()) {
            item {
                CadenceEmptyState(
                    icon = Icons.Rounded.Schedule,
                    title = "Clean slate",
                    message = "Paste your unstructured thoughts above and Cadence will sequence deep work sprints with mandatory recovery breaks.",
                    actionLabel = "Add first block",
                    onAction = { showAddDialog = true }
                )
            }
        } else {
            items(tasksForDate, key = { it.id }) { task ->
                TimelineBlockCard(
                    task = task,
                    onToggle = { onToggleTask(task) },
                    onFocus = { onStartFocus(task) },
                    onCalendar = {
                        val ok = CalendarSyncHelper.launchCalendarEvent(context, task)
                        if (!ok) onMessage("No calendar app found.")
                    },
                    onDelete = { onDeleteTask(task.id) }
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showAddDialog) {
        AddTaskDialog(
            availableTracks = profile?.customTracks ?: listOf("Deep Work", "Skill Learning", "Projects", "Health/Habits", "Personal"),
            onDismiss = { showAddDialog = false },
            onConfirm = { title, desc, track, blockType, energy, startTime, duration ->
                onAddManualTask(title, desc, track, blockType, energy, startTime, duration)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun DateSegmentChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val palette = CadenceThemeTokens.palette
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) palette.glassFillStrong else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) palette.textPrimary else palette.textTertiary
        )
    }
}

@Composable
private fun TimelineBlockCard(
    task: TaskItem,
    onToggle: () -> Unit,
    onFocus: () -> Unit,
    onCalendar: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = CadenceThemeTokens.palette
    val blockTint = when (task.blockTypeEnum) {
        BlockType.DEEP_WORK -> palette.accent
        BlockType.RECOVERY -> palette.textPrimary
        BlockType.ADMIN -> palette.textSecondary
        BlockType.HABIT -> palette.accent
        BlockType.MICRO_TASK -> palette.caution
    }

    GlassCard(
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp),
        onClick = onFocus
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HairlineCheckCircle(
                checked = task.completed,
                onToggle = onToggle,
                contentDescription = if (task.completed) "Mark incomplete" else "Mark complete"
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (task.startTime.isNotBlank()) {
                        Text(
                            text = task.startTime,
                            style = TabularMetricStyle.copy(fontSize = 11.sp),
                            color = palette.textTertiary
                        )
                    }
                    GlassPill(
                        text = task.blockTypeEnum.label.uppercase(),
                        tint = if (task.blockTypeEnum == BlockType.DEEP_WORK) blockTint else null
                    )
                    Text(
                        text = DateKeys.formatDuration(task.durationInt),
                        style = TabularMetricStyle.copy(fontSize = 11.sp),
                        color = palette.textTertiary
                    )
                }

                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (task.completed) palette.textTertiary else palette.textPrimary,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                )

                if (task.description.isNotBlank()) {
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                SpecularDivider(modifier = Modifier.padding(top = 4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${task.track}  •  ${task.energyEnum.label} energy",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row {
                        IconButton(onClick = onCalendar) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Add block to Google Calendar",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete block",
                                tint = palette.textTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddTaskDialog(
    availableTracks: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        description: String,
        track: String,
        blockType: BlockType,
        energyLevel: EnergyLevel,
        startTime: String,
        durationMinutes: Int
    ) -> Unit
) {
    val palette = CadenceThemeTokens.palette
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var startTime by remember { mutableStateOf("09:00") }
    var duration by remember { mutableIntStateOf(45) }
    var selectedTrack by remember { mutableStateOf(availableTracks.firstOrNull() ?: "Deep Work") }
    var selectedType by remember { mutableStateOf(BlockType.DEEP_WORK) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text("New Execution Block") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 300) description = it },
                    label = { Text("Outcome / note (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { if (it.length <= 5) startTime = it },
                        label = { Text("Start") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = duration.toString(),
                        onValueChange = { v -> duration = v.toIntOrNull()?.coerceIn(5, 360) ?: 45 },
                        label = { Text("Minutes") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Type", style = MaterialTheme.typography.labelSmall, color = palette.textTertiary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(BlockType.DEEP_WORK, BlockType.ADMIN, BlockType.RECOVERY).forEach { bt ->
                        val active = bt == selectedType
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) palette.accent.copy(alpha = 0.16f) else palette.glassFill)
                                .border(1.dp, if (active) palette.accent else palette.glassBorder, RoundedCornerShape(8.dp))
                                .clickable { selectedType = bt }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(bt.label, style = MaterialTheme.typography.labelSmall, color = if (active) palette.accent else palette.textSecondary)
                        }
                    }
                }
                Text("Track: $selectedTrack", style = MaterialTheme.typography.labelSmall, color = palette.textTertiary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    availableTracks.take(3).forEach { t ->
                        val active = t == selectedTrack
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) palette.glassFillStrong else palette.glassFill)
                                .border(1.dp, if (active) palette.glassBorderStrong else palette.glassBorder, RoundedCornerShape(8.dp))
                                .clickable { selectedTrack = t }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(t, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary, maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onConfirm(
                            title,
                            description,
                            selectedTrack,
                            selectedType,
                            if (selectedType == BlockType.DEEP_WORK) EnergyLevel.HIGH else EnergyLevel.LOW,
                            startTime,
                            duration
                        )
                    }
                }
            ) {
                Text("Add Block", color = palette.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}
