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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.DateKeys
import com.example.data.LeaderboardEntry
import com.example.data.UserProfile
import com.example.ui.components.CadenceEmptyState
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPill
import com.example.ui.components.MetricCell
import com.example.ui.components.SectionHeading
import com.example.ui.theme.CadenceThemeTokens
import com.example.ui.theme.TabularMetricStyle

@Composable
fun MonthlyArenaScreen(
    currentUserId: String,
    profile: UserProfile?,
    selectedMonth: String,
    entries: List<LeaderboardEntry>,
    onSelectMonth: (String) -> Unit
) {
    val palette = CadenceThemeTokens.palette
    val currentMonth = remember { DateKeys.currentMonthKey() }
    val prevMonth = remember { DateKeys.previousMonthKey() }
    val (daysLeft, hoursLeft) = remember { DateKeys.daysAndHoursUntilMonthReset() }
    var selectedRoleFilter by remember { mutableStateOf("All") }
    val filteredEntries = remember(entries, selectedRoleFilter) {
        if (selectedRoleFilter == "All") entries
        else entries.filter { it.role.equals(selectedRoleFilter, ignoreCase = true) }
    }

    val myRankIndex = entries.indexOfFirst { it.userId == currentUserId }
    val myRankText = if (myRankIndex >= 0) "#${myRankIndex + 1}" else "—"
    val myMonthlyXp = if (profile?.monthlyXpMonth == currentMonth) profile.totalMonthlyXp else 0L
    val myDailyXp = if (profile?.dailyXpDate == DateKeys.todayKey()) profile.dailyXp else 0L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeading(
                title = "Monthly Arena",
                subtitle = DateKeys.monthDisplayName(selectedMonth),
                trailing = {
                    GlassPill(
                        text = if (selectedMonth == currentMonth) "${daysLeft}d ${hoursLeft}h LEFT" else "ARCHIVED",
                        accent = selectedMonth == currentMonth
                    )
                }
            )
        }

        // Month archive toggle
        item {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.glassFill)
                    .border(1.dp, palette.glassBorder, RoundedCornerShape(12.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ArenaTabChip(
                    label = "Current Month",
                    active = selectedMonth == currentMonth,
                    onClick = { onSelectMonth(currentMonth) }
                )
                ArenaTabChip(
                    label = "Archive",
                    active = selectedMonth == prevMonth,
                    onClick = { onSelectMonth(prevMonth) }
                )
            }
        }

        // Current user's standing card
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
                    Text(
                        text = "YOUR STANDING",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                    GlassPill(text = (profile?.role ?: "Developer").uppercase())
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricCell(label = "Rank", value = myRankText, accentValue = myRankIndex in 0..2)
                    MetricCell(label = "Monthly XP", value = "$myMonthlyXp")
                    MetricCell(label = "Today Cap", value = "$myDailyXp/300")
                    MetricCell(label = "Streak", value = "${profile?.currentStreak ?: 0L}d")
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Consistency XP is capped at 300/day to prevent gaming. Rankings reset automatically every calendar month.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textTertiary
                )
            }
        }

        // Filter by Role pills
        item {
            val roleOptions = remember { listOf("All") + com.example.data.CadenceRole.allowedNames }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(roleOptions) { role ->
                    val active = role == selectedRoleFilter
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (active) palette.accent.copy(alpha = 0.16f) else palette.glassFill)
                            .border(
                                1.dp,
                                if (active) palette.accent else palette.glassBorder,
                                RoundedCornerShape(100.dp)
                            )
                            .clickable { selectedRoleFilter = role }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = role,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) palette.accent else palette.textSecondary
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "STANDINGS  •  ${selectedRoleFilter.uppercase()}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textTertiary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        if (filteredEntries.isEmpty()) {
            item {
                CadenceEmptyState(
                    icon = Icons.Rounded.Leaderboard,
                    title = if (selectedMonth == currentMonth) "Arena awaits first score" else "No archived entries",
                    message = if (selectedRoleFilter == "All") {
                        "Complete any daily goal block to record verified XP on the live monthly leaderboard."
                    } else {
                        "No entries yet for $selectedRoleFilter."
                    }
                )
            }
        } else {
            itemsIndexed(filteredEntries, key = { _, e -> e.userId }) { index, entry ->
                val isSelf = entry.userId == currentUserId
                val rank = index + 1
                GlassCard(
                    highlighted = isSelf || rank == 1,
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (rank <= 3) palette.accent.copy(alpha = 0.16f)
                                    else palette.glassFillStrong
                                )
                                .border(
                                    1.dp,
                                    if (rank <= 3) palette.accent else palette.glassBorder,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$rank",
                                style = TabularMetricStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                color = if (rank <= 3) palette.accent else palette.textPrimary
                            )
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = entry.displayName.ifBlank { "Cadence User" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isSelf) {
                                    GlassPill(text = "YOU", accent = true)
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = entry.role,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textTertiary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = if (entry.streak > 0) palette.accent else palette.textTertiary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "${entry.streak}d",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${entry.xp}",
                                style = TabularMetricStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                                color = if (rank == 1) palette.accent else palette.textPrimary
                            )
                            Text(
                                text = "XP",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textTertiary
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ArenaTabChip(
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
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) palette.textPrimary else palette.textTertiary
        )
    }
}
