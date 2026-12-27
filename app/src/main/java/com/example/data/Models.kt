package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeMode(val wireName: String, val label: String) {
    OBSIDIAN("OBSIDIAN", "Obsidian"),
    OLED("OLED", "OLED Black");

    companion object {
        fun fromWire(raw: String?): ThemeMode =
            entries.firstOrNull { it.wireName == raw } ?: OBSIDIAN
    }
}

enum class CadenceRole(val label: String, val subtitle: String) {
    STUDENT("Student", "Exams, research & mastery"),
    DEVELOPER("Developer", "Deep coding & shipping"),
    FOUNDER("Founder", "Strategy, product & growth"),
    CREATOR("Creator", "Writing, video & publishing"),
    SELF_LEARNER("Self-Learner", "Curated skill sprints"),
    OPERATOR("Operator", "Systems & high-throughput execution");

    companion object {
        val allowedNames: List<String> = entries.map { it.label }
        fun normalize(raw: String?): String =
            allowedNames.firstOrNull { it.equals(raw, ignoreCase = true) } ?: DEVELOPER.label
    }
}

enum class BlockType(val wireName: String, val label: String) {
    DEEP_WORK("DEEP_WORK", "Deep Work"),
    ADMIN("ADMIN", "Admin"),
    RECOVERY("RECOVERY", "Recovery"),
    HABIT("HABIT", "Habit"),
    MICRO_TASK("MICRO_TASK", "Micro-Task");

    companion object {
        fun fromWire(raw: String?): BlockType =
            entries.firstOrNull { it.wireName == raw } ?: DEEP_WORK
    }
}

enum class EnergyLevel(val wireName: String, val label: String) {
    HIGH("HIGH", "Peak"),
    MEDIUM("MEDIUM", "Steady"),
    LOW("LOW", "Light");

    companion object {
        fun fromWire(raw: String?): EnergyLevel =
            entries.firstOrNull { it.wireName == raw } ?: MEDIUM
    }
}

enum class BurnoutRisk(val wireName: String, val label: String) {
    LOW("LOW", "Balanced"),
    MODERATE("MODERATE", "Watch Load"),
    ELEVATED("ELEVATED", "High Strain");

    companion object {
        fun fromWire(raw: String?): BurnoutRisk =
            entries.firstOrNull { it.wireName == raw } ?: LOW
    }
}

val DefaultFocusTracks = listOf(
    "Deep Work",
    "Skill Learning",
    "Projects",
    "Health/Habits",
    "Personal"
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val role: String = CadenceRole.DEVELOPER.label,
    val primaryGoal: String = "",
    val themePref: String = ThemeMode.OBSIDIAN.wireName,
    val onboarded: Boolean = false,
    val dailyXp: Long = 0L,
    val dailyXpDate: String = "",
    val totalMonthlyXp: Long = 0L,
    val monthlyXpMonth: String = "",
    val currentStreak: Long = 0L,
    val lastActiveDate: String = "",
    val customTracks: List<String> = DefaultFocusTracks,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val track: String = "Deep Work",
    val blockType: String = BlockType.DEEP_WORK.wireName,
    val energyLevel: String = EnergyLevel.HIGH.wireName,
    val scheduledDate: String = "",
    val startTime: String = "",
    val durationMinutes: Long = 45L,
    val priority: Long = 2L,
    val completed: Boolean = false,
    val xpAwarded: Long = 0L,
    val roadmapId: String = "",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val blockTypeEnum: BlockType get() = BlockType.fromWire(blockType)
    val energyEnum: EnergyLevel get() = EnergyLevel.fromWire(energyLevel)
    val durationInt: Int get() = durationMinutes.toInt().coerceIn(5, 360)
}

@Keep
@IgnoreExtraProperties
data class DailyRoutine(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val rawBrainDump: String = "",
    val agentStrategy: String = "",
    val nextActionTitle: String = "",
    val nextActionReason: String = "",
    val burnoutRisk: String = BurnoutRisk.LOW.wireName,
    val totalPlannedMinutes: Long = 0L,
    val recoveryMinutes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val riskEnum: BurnoutRisk get() = BurnoutRisk.fromWire(burnoutRisk)
}

@Keep
@IgnoreExtraProperties
data class MilestoneData(
    val title: String = "",
    val finishLine: String = "",
    val durationDays: Long = 7L,
    val resources: List<String> = emptyList(),
    val microTasks: List<String> = emptyList(),
    val completed: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class ClarityRoadmap(
    @DocumentId val id: String = "",
    val vagueGoal: String = "",
    val title: String = "",
    val subDomain: String = "",
    val currentLevel: String = "",
    val dailyHours: Double = 1.0,
    val endObjective: String = "",
    val finishLineSummary: String = "",
    val milestones: List<MilestoneData> = emptyList(),
    val injectedToDaily: Boolean = false,
    val progressPercent: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WeeklyReport(
    @DocumentId val id: String = "",
    val weekKey: String = "",
    val completionRate: Long = 0L,
    val deepWorkHours: Double = 0.0,
    val momentumScore: Long = 0L,
    val burnoutScore: Long = 0L,
    val completedCount: Long = 0L,
    val totalCount: Long = 0L,
    val executiveSummary: String = "",
    val nextWeekRecommendations: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val completedTasks: Long = 0L,
    val deepWorkMinutes: Long = 0L,
    val recoveryMinutes: Long = 0L,
    val xpEarned: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthKey: String = "",
    val displayName: String = "",
    val role: String = CadenceRole.DEVELOPER.label,
    val xp: Long = 0L,
    val streak: Long = 0L,
    val completedTasks: Long = 0L,
    val listed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// AI Structured Output Draft DTOs
data class RoutineBlockDraft(
    val title: String,
    val description: String,
    val track: String,
    val blockType: BlockType,
    val energyLevel: EnergyLevel,
    val startTime: String,
    val durationMinutes: Int,
    val priority: Int
)

data class RoutineBlueprintDraft(
    val agentStrategy: String,
    val nextActionTitle: String,
    val nextActionReason: String,
    val burnoutRisk: BurnoutRisk,
    val blocks: List<RoutineBlockDraft>
)

data class ClarityRoadmapDraft(
    val title: String,
    val subDomain: String,
    val finishLineSummary: String,
    val milestones: List<MilestoneData>
)

data class WeeklyReportDraft(
    val executiveSummary: String,
    val momentumScore: Int,
    val burnoutScore: Int,
    val recommendations: List<String>
)
