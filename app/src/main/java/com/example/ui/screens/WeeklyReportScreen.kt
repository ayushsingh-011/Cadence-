package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.core.CalendarSyncHelper
import com.example.core.DateKeys
import com.example.core.ReportShareCardHelper
import com.example.data.ActivityLog
import com.example.data.TaskItem
import com.example.data.WeeklyReport
import com.example.ui.components.CadenceAccentButton
import com.example.ui.components.CadenceGhostButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPill
import com.example.ui.components.MetricCell
import com.example.ui.components.SectionHeading
import com.example.ui.components.SpecularDivider
import com.example.ui.theme.CadenceThemeTokens

@Composable
fun WeeklyReportScreen(
    allTasks: List<TaskItem>,
    activityLogs: List<ActivityLog>,
    weeklyReport: WeeklyReport?,
    streakDays: Int,
    isGenerating: Boolean,
    aiError: String?,
    onGenerateReport: () -> Unit,
    onMessage: (String) -> Unit
) {
    val palette = CadenceThemeTokens.palette
    val context = LocalContext.current

    val last7Keys = remember { DateKeys.lastNDaysKeys(7) }
    val last84Keys = remember { DateKeys.lastNDaysKeys(84) }
    val logsByDate = remember(activityLogs) { activityLogs.associateBy { it.dateKey } }

    val weekTasks = remember(allTasks, last7Keys) { allTasks.filter { it.scheduledDate in last7Keys.toSet() } }
    val completedCount = weekTasks.count { it.completed }
    val completionRate = if (weekTasks.isEmpty()) 0 else (completedCount * 100) / weekTasks.size
    val deepWorkMinutes = last7Keys.sumOf { logsByDate[it]?.deepWorkMinutes?.toInt() ?: 0 }
    val deepWorkHours = Math.round((deepWorkMinutes / 60.0) * 10.0) / 10.0
    val momentumScore = weeklyReport?.momentumScore?.toInt() ?: completionRate
    val burnoutScore = weeklyReport?.burnoutScore?.toInt() ?: 18

    val shareBody = remember(weeklyReport, completionRate, deepWorkHours, momentumScore, burnoutScore) {
        buildString {
            appendLine("CADENCE — Weekly Execution Brief (${DateKeys.currentWeekKey()})")
            appendLine("Completion: $completionRate% ($completedCount/${weekTasks.size})")
            appendLine("Deep Work: ${deepWorkHours}h")
            appendLine("Momentum: $momentumScore / 100  |  Burnout Strain: $burnoutScore / 100")
            if (weeklyReport != null && weeklyReport.executiveSummary.isNotBlank()) {
                appendLine()
                appendLine(weeklyReport.executiveSummary)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeading(
                title = "Weekly Report",
                subtitle = DateKeys.currentWeekKey(),
                trailing = {
                    CadenceGhostButton(
                        text = "PNG Card",
                        icon = Icons.Rounded.Share,
                        testTag = "share_report_button",
                        onClick = {
                            val ok = ReportShareCardHelper.shareWeeklyCardPng(
                                context = context,
                                weekKey = DateKeys.currentWeekKey(),
                                completionRate = completionRate,
                                deepWorkHours = deepWorkHours,
                                momentumScore = momentumScore,
                                burnoutScore = burnoutScore,
                                streakDays = streakDays,
                                activityLogs = activityLogs,
                                weeklyReport = weeklyReport
                            )
                            if (!ok) {
                                CalendarSyncHelper.launchShareText(context, "Cadence Weekly Brief", shareBody)
                            }
                        }
                    )
                }
            )
        }

        // Core KPI strip
        item {
            GlassCard(cornerRadius = 20.dp, contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricCell(label = "Completion", value = "$completionRate%", accentValue = completionRate >= 70)
                    MetricCell(label = "Deep Work", value = "${deepWorkHours}h")
                    MetricCell(label = "Momentum", value = "$momentumScore")
                    MetricCell(label = "Strain", value = "$burnoutScore")
                }
            }
        }

        // GitHub-style 12-week Consistency Heatmap
        item {
            GlassCard(cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Consistency Grid",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    GlassPill(text = "12 WEEKS")
                }
                Spacer(Modifier.height(14.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                ) {
                    val cols = 12
                    val rows = 7
                    val gap = 5.dp.toPx()
                    val cellW = (size.width - gap * (cols - 1)) / cols
                    val cellH = (size.height - gap * (rows - 1)) / rows
                    val cellSize = minOf(cellW, cellH)
                    val totalW = cellSize * cols + gap * (cols - 1)
                    val startX = (size.width - totalW) / 2f

                    for (col in 0 until cols) {
                        for (row in 0 until rows) {
                            val idx = col * rows + row
                            val key = last84Keys.getOrNull(idx)
                            val xp = logsByDate[key]?.xpEarned?.toInt() ?: 0
                            val color = when {
                                xp <= 0 -> palette.glassFillStrong
                                xp < 40 -> palette.accent.copy(alpha = 0.28f)
                                xp < 100 -> palette.accent.copy(alpha = 0.52f)
                                xp < 180 -> palette.accent.copy(alpha = 0.78f)
                                else -> palette.accent
                            }
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(startX + col * (cellSize + gap), row * (cellSize + gap)),
                                size = Size(cellSize, cellSize),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )
                        }
                    }
                }
            }
        }

        // 7-day completion velocity bar chart
        item {
            GlassCard(cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "7-Day Velocity",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(14.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                ) {
                    val values = last7Keys.map { logsByDate[it]?.xpEarned?.toFloat() ?: 0f }
                    val maxVal = (values.maxOrNull() ?: 100f).coerceAtLeast(100f)
                    val count = values.size
                    val gap = 10.dp.toPx()
                    val barW = (size.width - gap * (count - 1)) / count
                    values.forEachIndexed { idx, v ->
                        val ratio = (v / maxVal).coerceIn(0.06f, 1f)
                        val barH = size.height * ratio
                        drawRoundRect(
                            color = if (v > 0f) palette.accent else palette.glassFillStrong,
                            topLeft = Offset(idx * (barW + gap), size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    last7Keys.forEach { dateKey ->
                        Text(
                            text = dateKey.takeLast(2),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textTertiary
                        )
                    }
                }
            }
        }

        // Burnout vs Momentum Balance
        item {
            GlassCard(cornerRadius = 20.dp, contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "Momentum vs Burnout",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Momentum  $momentumScore / 100",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent
                )
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (momentumScore / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(100.dp)),
                    color = palette.accent,
                    trackColor = palette.glassFillStrong
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Burnout Strain  $burnoutScore / 100",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (burnoutScore > 65) palette.danger else palette.textSecondary
                )
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (burnoutScore / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(100.dp)),
                    color = if (burnoutScore > 65) palette.danger else palette.caution,
                    trackColor = palette.glassFillStrong
                )
            }
        }

        // Executive AI Summary
        item {
            GlassCard(
                highlighted = weeklyReport != null,
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Executive Brief",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    GlassPill(text = "GEMINI AGENT", accent = weeklyReport != null)
                }
                Spacer(Modifier.height(10.dp))

                if (weeklyReport != null) {
                    Text(
                        text = weeklyReport.executiveSummary,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary
                    )
                    if (weeklyReport.nextWeekRecommendations.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        SpecularDivider()
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "NEXT WEEK ADJUSTMENTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textTertiary
                        )
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            weeklyReport.nextWeekRecommendations.forEachIndexed { idx, rec ->
                                Text(
                                    text = "${idx + 1}.  $rec",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Generate your 7-day executive summary with momentum score, burnout diagnosis, and concrete adjustments for next week.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }

                if (aiError != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(text = aiError, style = MaterialTheme.typography.bodySmall, color = palette.danger)
                }

                Spacer(Modifier.height(14.dp))
                CadenceAccentButton(
                    text = if (isGenerating) "Analyzing Week..." else "Generate Executive Brief",
                    loading = isGenerating,
                    icon = Icons.Rounded.AutoGraph,
                    testTag = "generate_weekly_report_button",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onGenerateReport
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
