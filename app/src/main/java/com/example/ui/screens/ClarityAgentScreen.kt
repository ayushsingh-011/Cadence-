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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ClarityRoadmap
import com.example.ui.components.CadenceAccentButton
import com.example.ui.components.CadenceEmptyState
import com.example.ui.components.CadenceGhostButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPill
import com.example.ui.components.HairlineCheckCircle
import com.example.ui.components.SectionHeading
import com.example.ui.components.SpecularDivider
import com.example.ui.theme.CadenceThemeTokens

@Composable
fun ClarityAgentScreen(
    roadmaps: List<ClarityRoadmap>,
    isGenerating: Boolean,
    aiError: String?,
    onDismissError: () -> Unit,
    onGenerateRoadmap: (vagueGoal: String, currentLevel: String, dailyHours: Double, endObjective: String) -> Unit,
    onToggleMilestone: (ClarityRoadmap, Int) -> Unit,
    onInjectDailyTasks: (ClarityRoadmap) -> Unit
) {
    val palette = CadenceThemeTokens.palette
    var vagueGoal by remember { mutableStateOf("") }
    var currentLevel by remember { mutableStateOf("Beginner") }
    var dailyHours by remember { mutableDoubleStateOf(1.5) }
    var endObjective by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.glassBorderAccent,
        unfocusedBorderColor = palette.glassBorderStrong,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        focusedContainerColor = palette.background.copy(alpha = 0.5f),
        unfocusedContainerColor = palette.background.copy(alpha = 0.35f),
        cursorColor = palette.accent
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "WHERE TO START & END",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textTertiary
                )
                Text(
                    text = "Clarity Agent",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary
                )
            }
        }

        // Interview Card
        item {
            GlassCard(
                highlighted = true,
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Text(
                    text = "Define the ambiguity",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = "Brief 3-point intake turns vague ambitions into a single decisive Start → Finish blueprint.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Spacer(Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = vagueGoal,
                        onValueChange = { if (it.length <= 200) vagueGoal = it },
                        label = { Text("Unclear goal") },
                        placeholder = { Text("e.g. I want to learn AI / get fit / launch a SaaS") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clarity_goal_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = currentLevel,
                            onValueChange = { if (it.length <= 60) currentLevel = it },
                            label = { Text("Level") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "DAILY HOURS",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textTertiary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0.5, 1.5, 3.0).forEach { hrs ->
                                    val active = dailyHours == hrs
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (active) palette.accent.copy(alpha = 0.16f) else palette.glassFill)
                                            .border(
                                                1.dp,
                                                if (active) palette.accent else palette.glassBorder,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable { dailyHours = hrs }
                                            .padding(vertical = 11.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${hrs}h",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (active) palette.accent else palette.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = endObjective,
                        onValueChange = { if (it.length <= 300) endObjective = it },
                        label = { Text("Finish line objective") },
                        placeholder = { Text("e.g. Deploy a production project in 30 days") },
                        maxLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clarity_objective_input")
                    )

                    if (aiError != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.danger.copy(alpha = 0.12f))
                                .border(1.dp, palette.danger.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = aiError,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.danger,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissError) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss error", tint = palette.danger)
                            }
                        }
                    }

                    CadenceAccentButton(
                        text = if (isGenerating) "Architecting Blueprint..." else "Generate Blueprint",
                        loading = isGenerating,
                        testTag = "clarity_generate_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onGenerateRoadmap(vagueGoal, currentLevel, dailyHours, endObjective)
                        }
                    )
                }
            }
        }

        item {
            SectionHeading(
                title = "Execution Blueprints",
                subtitle = "${roadmaps.size} saved path${if (roadmaps.size == 1) "" else "s"}"
            )
        }

        if (roadmaps.isEmpty()) {
            item {
                CadenceEmptyState(
                    icon = Icons.Rounded.Explore,
                    title = "No blueprints yet",
                    message = "Enter any broad ambition above to get one decisive sub-domain, clear finish line, curated resources, and daily micro-tasks."
                )
            }
        } else {
            items(roadmaps, key = { it.id }) { roadmap ->
                RoadmapCard(
                    roadmap = roadmap,
                    onToggleMilestone = { idx -> onToggleMilestone(roadmap, idx) },
                    onInjectDaily = { onInjectDailyTasks(roadmap) }
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun RoadmapCard(
    roadmap: ClarityRoadmap,
    onToggleMilestone: (Int) -> Unit,
    onInjectDaily: () -> Unit
) {
    val palette = CadenceThemeTokens.palette
    val progress = (roadmap.progressPercent / 100f).coerceIn(0f, 1f)

    GlassCard(cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassPill(text = roadmap.subDomain.uppercase(), accent = true)
            Text(
                text = "${roadmap.progressPercent}%",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = roadmap.title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.textPrimary
        )
        Spacer(Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Flag,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = roadmap.finishLineSummary,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(100.dp)),
            color = palette.accent,
            trackColor = palette.glassFillStrong
        )
        Spacer(Modifier.height(14.dp))

        Column {
            roadmap.milestones.forEachIndexed { index, milestone ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Connected node column
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        HairlineCheckCircle(
                            checked = milestone.completed,
                            onToggle = { onToggleMilestone(index) },
                            contentDescription = "Toggle milestone ${milestone.title}"
                        )
                        if (index < roadmap.milestones.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .size(width = 2.dp, height = 52.dp)
                                    .background(
                                        if (milestone.completed) palette.accent
                                        else palette.glassBorderStrong
                                    )
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = if (index < roadmap.milestones.lastIndex) 14.dp else 0.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val nodeLabel = when (index) {
                            0 -> "START LINE"
                            roadmap.milestones.lastIndex -> "FINISH LINE"
                            else -> "PHASE ${index + 1}"
                        }
                        Text(
                            text = "$nodeLabel  •  ${milestone.durationDays}D",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (milestone.completed || index == 0) palette.accent else palette.textTertiary
                        )
                        Text(
                            text = milestone.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (milestone.completed) palette.textTertiary else palette.textPrimary,
                            textDecoration = if (milestone.completed) TextDecoration.LineThrough else TextDecoration.None
                        )
                        Text(
                            text = "Exit: ${milestone.finishLine}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        if (milestone.resources.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = palette.textTertiary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = milestone.resources.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textTertiary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        CadenceGhostButton(
            text = if (roadmap.injectedToDaily) "Inject Next Micro-Tasks" else "Inject Starter Tasks to Today",
            icon = Icons.Rounded.AddTask,
            modifier = Modifier.fillMaxWidth(),
            onClick = onInjectDaily
        )
    }
}
