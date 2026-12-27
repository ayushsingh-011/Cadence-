package com.example.data

import android.content.Context
import com.example.R
import com.example.core.DateKeys
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val DAILY_XP_CAP = 300L
private const val MONTHLY_XP_CAP = 100_000L

class CadenceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUid(expectedUserId: String): String {
        val current = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google.")
        check(current == expectedUserId) { "Signed-in user changed; refusing cross-user operation." }
        return current
    }

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, uid: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- PROFILE ---
    fun observeProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logFirestoreErrors(OperationType.GET, "users/$userId", userId)

    suspend fun ensureProfileInitialized(
        userId: String,
        fallbackDisplayName: String
    ): Result<UserProfile> {
        val path = "users/$userId"
        return try {
            val uid = requireUid(userId)
            val ref = db.collection("users").document(uid)
            val existing = ref.get().await()
            if (existing.exists()) {
                val parsed = existing.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return Result.failure(IllegalStateException("Could not parse profile."))
                return Result.success(parsed)
            }
            val safeName = fallbackDisplayName.trim().ifBlank { "Cadence User" }.take(60)
            val today = DateKeys.todayKey()
            val month = DateKeys.currentMonthKey()
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "role" to CadenceRole.DEVELOPER.label,
                "primaryGoal" to "",
                "themePref" to ThemeMode.OBSIDIAN.wireName,
                "onboarded" to false,
                "dailyXp" to 0L,
                "dailyXpDate" to today,
                "totalMonthlyXp" to 0L,
                "monthlyXpMonth" to month,
                "currentStreak" to 0L,
                "lastActiveDate" to "",
                "customTracks" to DefaultFocusTracks,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            val fresh = ref.get().await().toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: UserProfile(userId = uid, displayName = safeName)
            Result.success(fresh)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun completeOnboarding(
        userId: String,
        displayName: String,
        role: String,
        primaryGoal: String,
        themeMode: ThemeMode
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUid(userId)
            val safeName = displayName.trim().ifBlank { "Cadence User" }.take(60)
            val safeRole = CadenceRole.normalize(role)
            val safeGoal = primaryGoal.trim().take(200)
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "role" to safeRole,
                    "primaryGoal" to safeGoal,
                    "themePref" to themeMode.wireName,
                    "onboarded" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncLeaderboardEntry(uid, safeName, safeRole, 0L, 0L, 0L)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTheme(userId: String, themeMode: ThemeMode): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUid(userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "themePref" to themeMode.wireName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCustomTracks(userId: String, tracks: List<String>): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUid(userId)
            val clean = tracks.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(6)
            require(clean.isNotEmpty()) { "At least one focus track is required." }
            db.collection("users").document(uid).update(
                mapOf(
                    "customTracks" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun replaceIncompleteTasksForDate(
        userId: String,
        dateKey: String,
        incompleteTasks: List<TaskItem>,
        draft: RoutineBlueprintDraft
    ): Result<Unit> {
        val path = "users/$userId/daily_routines/$dateKey"
        return try {
            val uid = requireUid(userId)
            // Remove old incomplete blocks for the salvaged day
            incompleteTasks.forEach { t ->
                db.collection("users").document(uid).collection("tasks").document(t.id).delete().await()
            }
            saveRoutineAndBlocks(uid, dateKey, "Rebalanced day", draft)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- TASKS ---
    fun observeAllTasks(userId: String): Flow<List<TaskItem>> =
        db.collection("users").document(userId).collection("tasks")
            .snapshots()
            .map { snap ->
                snap.toObjects(TaskItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<TaskItem> { it.scheduledDate }.thenBy { it.sortOrder }.thenBy { it.priority })
            }
            .logFirestoreErrors(OperationType.LIST, "users/$userId/tasks", userId)

    suspend fun addTask(
        userId: String,
        title: String,
        description: String = "",
        track: String = "Deep Work",
        blockType: BlockType = BlockType.DEEP_WORK,
        energyLevel: EnergyLevel = EnergyLevel.HIGH,
        scheduledDate: String = DateKeys.todayKey(),
        startTime: String = "",
        durationMinutes: Int = 45,
        priority: Int = 2,
        sortOrder: Int = 0,
        roadmapId: String = ""
    ): Result<Unit> {
        val path = "users/$userId/tasks"
        return try {
            val uid = requireUid(userId)
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Task title is required." }
            val ref = db.collection("users").document(uid).collection("tasks").document()
            val payload = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "track" to track.trim().ifBlank { "Deep Work" }.take(40),
                "blockType" to blockType.wireName,
                "energyLevel" to energyLevel.wireName,
                "scheduledDate" to scheduledDate,
                "durationMinutes" to durationMinutes.coerceIn(5, 360).toLong(),
                "priority" to priority.coerceIn(1, 5).toLong(),
                "completed" to false,
                "xpAwarded" to 0L,
                "sortOrder" to sortOrder.coerceIn(0, 1000).toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (description.isNotBlank()) payload["description"] = description.trim().take(500)
            if (startTime.matches(Regex("^\\d{2}:\\d{2}$"))) payload["startTime"] = startTime
            if (roadmapId.isNotBlank()) payload["roadmapId"] = roadmapId.take(128)
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUid(userId)
            db.collection("users").document(uid).collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskComplete(
        userId: String,
        task: TaskItem,
        profile: UserProfile
    ): Result<Int> {
        val path = "users/$userId/tasks/${task.id}"
        return try {
            val uid = requireUid(userId)
            val newCompleted = !task.completed
            val baseXp = when (task.blockTypeEnum) {
                BlockType.DEEP_WORK -> 35L
                BlockType.MICRO_TASK -> 20L
                BlockType.HABIT -> 15L
                BlockType.ADMIN -> 15L
                BlockType.RECOVERY -> 10L
            }
            val today = DateKeys.todayKey()
            val month = DateKeys.currentMonthKey()
            val yesterday = DateKeys.yesterdayKey()

            val currentDailyXp = if (profile.dailyXpDate == today) profile.dailyXp else 0L
            val currentMonthlyXp = if (profile.monthlyXpMonth == month) profile.totalMonthlyXp else 0L

            val xpDelta: Long = if (newCompleted && task.xpAwarded == 0L) {
                baseXp.coerceAtMost((DAILY_XP_CAP - currentDailyXp).coerceAtLeast(0L))
            } else {
                0L
            }
            val storedTaskXp = if (newCompleted) {
                if (task.xpAwarded > 0L) task.xpAwarded else xpDelta
            } else {
                task.xpAwarded
            }

            db.collection("users").document(uid).collection("tasks").document(task.id).update(
                mapOf(
                    "completed" to newCompleted,
                    "xpAwarded" to storedTaskXp.coerceIn(0L, 50L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (newCompleted) {
                val newDailyXp = (currentDailyXp + xpDelta).coerceIn(0L, DAILY_XP_CAP)
                val newMonthlyXp = (currentMonthlyXp + xpDelta).coerceIn(0L, MONTHLY_XP_CAP)
                val newStreak = when (profile.lastActiveDate) {
                    today -> profile.currentStreak.coerceAtLeast(1L)
                    yesterday -> (profile.currentStreak + 1L).coerceAtMost(3650L)
                    else -> 1L
                }

                db.collection("users").document(uid).update(
                    mapOf(
                        "dailyXp" to newDailyXp,
                        "dailyXpDate" to today,
                        "totalMonthlyXp" to newMonthlyXp,
                        "monthlyXpMonth" to month,
                        "currentStreak" to newStreak,
                        "lastActiveDate" to today,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                incrementActivityLog(
                    uid = uid,
                    dateKey = today,
                    deepWorkDelta = if (task.blockTypeEnum == BlockType.DEEP_WORK) task.durationMinutes else 0L,
                    recoveryDelta = if (task.blockTypeEnum == BlockType.RECOVERY) task.durationMinutes else 0L,
                    xpDelta = xpDelta
                )

                syncLeaderboardEntry(
                    uid = uid,
                    displayName = profile.displayName.ifBlank { "Cadence User" },
                    role = CadenceRole.normalize(profile.role),
                    monthlyXp = newMonthlyXp,
                    streak = newStreak,
                    completedDelta = 1L
                )
            }
            Result.success(xpDelta.toInt())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun incrementActivityLog(
        uid: String,
        dateKey: String,
        deepWorkDelta: Long,
        recoveryDelta: Long,
        xpDelta: Long
    ) {
        val ref = db.collection("users").document(uid).collection("activity_logs").document(dateKey)
        val snap = ref.get().await()
        if (!snap.exists()) {
            ref.set(
                mapOf(
                    "dateKey" to dateKey,
                    "completedTasks" to 1L,
                    "deepWorkMinutes" to deepWorkDelta.coerceIn(0L, 1440L),
                    "recoveryMinutes" to recoveryDelta.coerceIn(0L, 720L),
                    "xpEarned" to xpDelta.coerceIn(0L, DAILY_XP_CAP),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val existingTasks = (snap.getLong("completedTasks") ?: 0L)
            val existingDeep = (snap.getLong("deepWorkMinutes") ?: 0L)
            val existingRec = (snap.getLong("recoveryMinutes") ?: 0L)
            val existingXp = (snap.getLong("xpEarned") ?: 0L)
            ref.update(
                mapOf(
                    "completedTasks" to (existingTasks + 1L).coerceAtMost(200L),
                    "deepWorkMinutes" to (existingDeep + deepWorkDelta).coerceAtMost(1440L),
                    "recoveryMinutes" to (existingRec + recoveryDelta).coerceAtMost(720L),
                    "xpEarned" to (existingXp + xpDelta).coerceAtMost(DAILY_XP_CAP),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    private suspend fun syncLeaderboardEntry(
        uid: String,
        displayName: String,
        role: String,
        monthlyXp: Long,
        streak: Long,
        completedDelta: Long
    ) {
        val month = DateKeys.currentMonthKey()
        val ref = db.collection("leaderboards").document(month).collection("entries").document(uid)
        val snap = ref.get().await()
        if (!snap.exists()) {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "monthKey" to month,
                    "displayName" to displayName.take(60),
                    "role" to CadenceRole.normalize(role),
                    "xp" to monthlyXp.coerceIn(0L, 300L),
                    "streak" to streak.coerceIn(0L, 3650L),
                    "completedTasks" to completedDelta.coerceIn(0L, 10000L),
                    "listed" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val prevCompleted = snap.getLong("completedTasks") ?: 0L
            val prevXp = snap.getLong("xp") ?: 0L
            val boundedXp = monthlyXp.coerceAtMost(prevXp + DAILY_XP_CAP).coerceIn(0L, MONTHLY_XP_CAP)
            ref.update(
                mapOf(
                    "displayName" to displayName.take(60),
                    "role" to CadenceRole.normalize(role),
                    "xp" to boundedXp.coerceAtLeast(prevXp),
                    "streak" to streak.coerceIn(0L, 3650L),
                    "completedTasks" to (prevCompleted + completedDelta).coerceAtMost(10000L),
                    "listed" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    // --- DAILY ROUTINES ---
    fun observeRoutine(userId: String, dateKey: String): Flow<DailyRoutine?> =
        db.collection("users").document(userId).collection("daily_routines").document(dateKey)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(DailyRoutine::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logFirestoreErrors(OperationType.GET, "users/$userId/daily_routines/$dateKey", userId)

    suspend fun saveRoutineAndBlocks(
        userId: String,
        dateKey: String,
        rawBrainDump: String,
        draft: RoutineBlueprintDraft
    ): Result<Unit> {
        val path = "users/$userId/daily_routines/$dateKey"
        return try {
            val uid = requireUid(userId)
            val totalMinutes = draft.blocks.sumOf { it.durationMinutes }.coerceIn(0, 1440).toLong()
            val recoveryMinutes = draft.blocks
                .filter { it.blockType == BlockType.RECOVERY }
                .sumOf { it.durationMinutes }
                .coerceIn(0, 720)
                .toLong()

            val routineRef = db.collection("users").document(uid)
                .collection("daily_routines").document(dateKey)
            val existing = routineRef.get().await()
            if (!existing.exists()) {
                routineRef.set(
                    mapOf(
                        "dateKey" to dateKey,
                        "rawBrainDump" to rawBrainDump.trim().take(4000),
                        "agentStrategy" to draft.agentStrategy.trim().take(500),
                        "nextActionTitle" to draft.nextActionTitle.trim().take(140),
                        "nextActionReason" to draft.nextActionReason.trim().take(300),
                        "burnoutRisk" to draft.burnoutRisk.wireName,
                        "totalPlannedMinutes" to totalMinutes,
                        "recoveryMinutes" to recoveryMinutes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                routineRef.update(
                    mapOf(
                        "rawBrainDump" to rawBrainDump.trim().take(4000),
                        "agentStrategy" to draft.agentStrategy.trim().take(500),
                        "nextActionTitle" to draft.nextActionTitle.trim().take(140),
                        "nextActionReason" to draft.nextActionReason.trim().take(300),
                        "burnoutRisk" to draft.burnoutRisk.wireName,
                        "totalPlannedMinutes" to totalMinutes,
                        "recoveryMinutes" to recoveryMinutes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            draft.blocks.forEachIndexed { idx, block ->
                addTask(
                    userId = uid,
                    title = block.title,
                    description = block.description,
                    track = block.track,
                    blockType = block.blockType,
                    energyLevel = block.energyLevel,
                    scheduledDate = dateKey,
                    startTime = block.startTime,
                    durationMinutes = block.durationMinutes,
                    priority = block.priority,
                    sortOrder = idx
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- CLARITY ROADMAPS ---
    fun observeRoadmaps(userId: String): Flow<List<ClarityRoadmap>> =
        db.collection("users").document(userId).collection("roadmaps")
            .snapshots()
            .map { snap ->
                snap.toObjects(ClarityRoadmap::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logFirestoreErrors(OperationType.LIST, "users/$userId/roadmaps", userId)

    suspend fun saveRoadmap(
        userId: String,
        vagueGoal: String,
        currentLevel: String,
        dailyHours: Double,
        endObjective: String,
        draft: ClarityRoadmapDraft
    ): Result<String> {
        val path = "users/$userId/roadmaps"
        return try {
            val uid = requireUid(userId)
            val ref = db.collection("users").document(uid).collection("roadmaps").document()
            val milestoneMaps = draft.milestones.take(12).map { m ->
                mapOf(
                    "title" to m.title.take(120),
                    "finishLine" to m.finishLine.take(240),
                    "durationDays" to m.durationDays.coerceIn(1L, 120L),
                    "resources" to m.resources.take(5).map { it.take(120) },
                    "microTasks" to m.microTasks.take(5).map { it.take(120) },
                    "completed" to false
                )
            }
            ref.set(
                mapOf(
                    "vagueGoal" to vagueGoal.trim().take(200),
                    "title" to draft.title.trim().take(120),
                    "subDomain" to draft.subDomain.trim().take(120),
                    "currentLevel" to currentLevel.trim().ifBlank { "Beginner" }.take(60),
                    "dailyHours" to dailyHours.coerceIn(0.25, 12.0),
                    "endObjective" to endObjective.trim().take(300),
                    "finishLineSummary" to draft.finishLineSummary.trim().take(300),
                    "milestones" to milestoneMaps,
                    "injectedToDaily" to false,
                    "progressPercent" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMilestone(
        userId: String,
        roadmap: ClarityRoadmap,
        milestoneIndex: Int
    ): Result<Unit> {
        val path = "users/$userId/roadmaps/${roadmap.id}"
        return try {
            val uid = requireUid(userId)
            val updated = roadmap.milestones.mapIndexed { idx, m ->
                val done = if (idx == milestoneIndex) !m.completed else m.completed
                mapOf(
                    "title" to m.title,
                    "finishLine" to m.finishLine,
                    "durationDays" to m.durationDays,
                    "resources" to m.resources,
                    "microTasks" to m.microTasks,
                    "completed" to done
                )
            }
            val doneCount = updated.count { it["completed"] == true }
            val percent = if (updated.isEmpty()) 0L else ((doneCount * 100L) / updated.size).coerceIn(0L, 100L)
            db.collection("users").document(uid).collection("roadmaps").document(roadmap.id).update(
                mapOf(
                    "milestones" to updated,
                    "progressPercent" to percent,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun injectRoadmapMicroTasks(userId: String, roadmap: ClarityRoadmap): Result<Int> {
        val path = "users/$userId/roadmaps/${roadmap.id}"
        return try {
            val uid = requireUid(userId)
            val starter = roadmap.milestones.firstOrNull { !it.completed } ?: roadmap.milestones.firstOrNull()
                ?: return Result.success(0)
            val tasksToInject = starter.microTasks.take(3)
            val today = DateKeys.todayKey()
            tasksToInject.forEachIndexed { idx, micro ->
                addTask(
                    userId = uid,
                    title = micro,
                    description = "From roadmap: ${roadmap.title} — ${starter.title}",
                    track = "Skill Learning",
                    blockType = BlockType.MICRO_TASK,
                    energyLevel = EnergyLevel.MEDIUM,
                    scheduledDate = today,
                    durationMinutes = 30,
                    priority = 2,
                    sortOrder = 50 + idx,
                    roadmapId = roadmap.id
                )
            }
            db.collection("users").document(uid).collection("roadmaps").document(roadmap.id).update(
                mapOf(
                    "injectedToDaily" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(tasksToInject.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- WEEKLY REPORTS & ACTIVITY LOGS ---
    fun observeActivityLogs(userId: String): Flow<List<ActivityLog>> =
        db.collection("users").document(userId).collection("activity_logs")
            .snapshots()
            .map { snap ->
                snap.toObjects(ActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logFirestoreErrors(OperationType.LIST, "users/$userId/activity_logs", userId)

    fun observeLatestWeeklyReport(userId: String): Flow<WeeklyReport?> {
        val weekKey = DateKeys.currentWeekKey()
        return db.collection("users").document(userId).collection("weekly_reports").document(weekKey)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(WeeklyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logFirestoreErrors(OperationType.GET, "users/$userId/weekly_reports/$weekKey", userId)
    }

    suspend fun saveWeeklyReport(
        userId: String,
        completionRate: Int,
        deepWorkHours: Double,
        completedCount: Int,
        totalCount: Int,
        draft: WeeklyReportDraft
    ): Result<Unit> {
        val weekKey = DateKeys.currentWeekKey()
        val path = "users/$userId/weekly_reports/$weekKey"
        return try {
            val uid = requireUid(userId)
            val ref = db.collection("users").document(uid).collection("weekly_reports").document(weekKey)
            val existing = ref.get().await()
            val cleanRecs = draft.recommendations.take(6).map { it.take(240) }
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "weekKey" to weekKey,
                        "completionRate" to completionRate.coerceIn(0, 100).toLong(),
                        "deepWorkHours" to deepWorkHours.coerceIn(0.0, 120.0),
                        "momentumScore" to draft.momentumScore.coerceIn(0, 100).toLong(),
                        "burnoutScore" to draft.burnoutScore.coerceIn(0, 100).toLong(),
                        "completedCount" to completedCount.coerceIn(0, 1000).toLong(),
                        "totalCount" to totalCount.coerceIn(0, 1000).toLong(),
                        "executiveSummary" to draft.executiveSummary.trim().take(800),
                        "nextWeekRecommendations" to cleanRecs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "completionRate" to completionRate.coerceIn(0, 100).toLong(),
                        "deepWorkHours" to deepWorkHours.coerceIn(0.0, 120.0),
                        "momentumScore" to draft.momentumScore.coerceIn(0, 100).toLong(),
                        "burnoutScore" to draft.burnoutScore.coerceIn(0, 100).toLong(),
                        "completedCount" to completedCount.coerceIn(0, 1000).toLong(),
                        "totalCount" to totalCount.coerceIn(0, 1000).toLong(),
                        "executiveSummary" to draft.executiveSummary.trim().take(800),
                        "nextWeekRecommendations" to cleanRecs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- MONTHLY ARENA LEADERBOARD ---
    fun observeLeaderboard(userId: String, monthKey: String): Flow<List<LeaderboardEntry>> =
        db.collection("leaderboards").document(monthKey).collection("entries")
            .whereEqualTo("listed", true)
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<LeaderboardEntry> { it.xp }.thenByDescending { it.streak })
            }
            .logFirestoreErrors(OperationType.LIST, "leaderboards/$monthKey/entries", userId)
}
