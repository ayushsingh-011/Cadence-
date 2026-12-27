package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AmbientSound
import com.example.core.AmbientSoundEngine
import com.example.core.DateKeys
import com.example.data.ActivityLog
import com.example.data.BlockType
import com.example.data.CadenceAiService
import com.example.data.CadenceRepository
import com.example.data.ClarityRoadmap
import com.example.data.DailyRoutine
import com.example.data.EnergyLevel
import com.example.data.LeaderboardEntry
import com.example.data.TaskItem
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WeeklyReport
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "CadenceVM"
private const val STOP_TIMEOUT_MS = 5000L

data class FocusSessionState(
    val task: TaskItem,
    val totalSeconds: Int,
    val remainingSeconds: Int,
    val running: Boolean,
    val ambientSound: AmbientSound = AmbientSound.SILENCE,
    val twoMinuteStep: String? = null,
    val frictionNote: String? = null,
    val loadingUnblock: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class CadenceViewModel(
    private val repository: CadenceRepository,
    private val aiService: CadenceAiService,
    val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val soundEngine = AmbientSoundEngine()
    private var timerJob: Job? = null

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Stream error in $label", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _selectedDateKey = MutableStateFlow(DateKeys.todayKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _selectedEnergyMode = MutableStateFlow("Balanced")
    val selectedEnergyMode: StateFlow<String> = _selectedEnergyMode.asStateFlow()

    private val _selectedArenaMonth = MutableStateFlow(DateKeys.currentMonthKey())
    val selectedArenaMonth: StateFlow<String> = _selectedArenaMonth.asStateFlow()

    private val _isArchitecting = MutableStateFlow(false)
    val isArchitecting: StateFlow<Boolean> = _isArchitecting.asStateFlow()

    private val _isRebalancing = MutableStateFlow(false)
    val isRebalancing: StateFlow<Boolean> = _isRebalancing.asStateFlow()

    private val _isGeneratingRoadmap = MutableStateFlow(false)
    val isGeneratingRoadmap: StateFlow<Boolean> = _isGeneratingRoadmap.asStateFlow()

    private val _isGeneratingWeekly = MutableStateFlow(false)
    val isGeneratingWeekly: StateFlow<Boolean> = _isGeneratingWeekly.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    // Live persistent Focus Lock session (survives minimization for Dynamic Island pill!)
    private val _focusSession = MutableStateFlow<FocusSessionState?>(null)
    val focusSession: StateFlow<FocusSessionState?> = _focusSession.asStateFlow()

    private val _showFocusLockOverlay = MutableStateFlow(false)
    val showFocusLockOverlay: StateFlow<Boolean> = _showFocusLockOverlay.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId).toUiState("profile")

    val allTasksState: StateFlow<UiState<List<TaskItem>>> =
        repository.observeAllTasks(currentUserId).toUiState("tasks")

    val selectedRoutineState: StateFlow<UiState<DailyRoutine?>> =
        _selectedDateKey.flatMapLatest { date ->
            repository.observeRoutine(currentUserId, date)
        }.toUiState("routine")

    val roadmapsState: StateFlow<UiState<List<ClarityRoadmap>>> =
        repository.observeRoadmaps(currentUserId).toUiState("roadmaps")

    val activityLogsState: StateFlow<UiState<List<ActivityLog>>> =
        repository.observeActivityLogs(currentUserId).toUiState("activity logs")

    val weeklyReportState: StateFlow<UiState<WeeklyReport?>> =
        repository.observeLatestWeeklyReport(currentUserId).toUiState("weekly report")

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        _selectedArenaMonth.flatMapLatest { month ->
            repository.observeLeaderboard(currentUserId, month)
        }.toUiState("leaderboard")

    init {
        viewModelScope.launch {
            repository.ensureProfileInitialized(currentUserId, initialDisplayName)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to initialize profile") }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        soundEngine.stop()
    }

    fun selectDate(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun selectEnergyMode(mode: String) {
        _selectedEnergyMode.value = mode
    }

    fun selectArenaMonth(monthKey: String) {
        _selectedArenaMonth.value = monthKey
    }

    fun dismissAiError() {
        _aiError.value = null
    }

    // --- FOCUS LOCK & DYNAMIC ISLAND TIMER ---
    fun openFocusTimer(task: TaskItem) {
        val current = _focusSession.value
        if (current != null && current.task.id == task.id) {
            _showFocusLockOverlay.value = true
            return
        }
        timerJob?.cancel()
        val totalSecs = (task.durationInt * 60).coerceAtLeast(60)
        _focusSession.value = FocusSessionState(
            task = task,
            totalSeconds = totalSecs,
            remainingSeconds = totalSecs,
            running = true,
            ambientSound = current?.ambientSound ?: AmbientSound.SILENCE
        )
        _showFocusLockOverlay.value = true
        startTickLoop()
    }

    fun reopenFocusLock() {
        if (_focusSession.value != null) {
            _showFocusLockOverlay.value = true
        }
    }

    fun minimizeFocusLock() {
        _showFocusLockOverlay.value = false
    }

    fun endFocusSession() {
        timerJob?.cancel()
        soundEngine.stop()
        _focusSession.value = null
        _showFocusLockOverlay.value = false
    }

    fun toggleFocusRunning() {
        val current = _focusSession.value ?: return
        val nextRunning = !current.running
        _focusSession.value = current.copy(running = nextRunning)
        if (nextRunning) {
            startTickLoop()
        } else {
            timerJob?.cancel()
        }
    }

    fun resetFocusTimer() {
        val current = _focusSession.value ?: return
        timerJob?.cancel()
        _focusSession.value = current.copy(remainingSeconds = current.totalSeconds, running = false)
    }

    fun selectAmbientSound(sound: AmbientSound) {
        val current = _focusSession.value ?: return
        soundEngine.setSound(sound)
        _focusSession.value = current.copy(ambientSound = sound)
    }

    fun requestTwoMinuteStarter() {
        val current = _focusSession.value ?: return
        _focusSession.value = current.copy(loadingUnblock = true)
        viewModelScope.launch {
            val result = aiService.generateTwoMinuteStarter(current.task.title, current.task.description)
            val latest = _focusSession.value ?: return@launch
            result.onSuccess { (step, note) ->
                _focusSession.value = latest.copy(
                    twoMinuteStep = step,
                    frictionNote = note,
                    loadingUnblock = false
                )
            }.onFailure { err ->
                _focusSession.value = latest.copy(
                    twoMinuteStep = "Open the exact file or space for this task and do 90 seconds of the smallest piece.",
                    frictionNote = err.localizedMessage,
                    loadingUnblock = false
                )
            }
        }
    }

    private fun startTickLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val s = _focusSession.value ?: break
                if (!s.running) break
                if (s.remainingSeconds <= 1) {
                    _focusSession.value = s.copy(remainingSeconds = 0, running = false)
                    soundEngine.stop()
                    _events.tryEmit("Focus sprint finished.")
                    break
                } else {
                    _focusSession.value = s.copy(remainingSeconds = s.remainingSeconds - 1)
                }
            }
        }
    }

    fun completeActiveFocusTask() {
        val task = _focusSession.value?.task ?: return
        endFocusSession()
        if (!task.completed) {
            toggleTaskComplete(task)
        }
    }

    // --- PROFILE & TRACKS ---
    fun completeOnboarding(
        displayName: String,
        role: String,
        primaryGoal: String,
        themeMode: ThemeMode
    ) {
        viewModelScope.launch {
            repository.completeOnboarding(currentUserId, displayName, role, primaryGoal, themeMode)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not save onboarding.") }
        }
    }

    fun toggleTheme(current: ThemeMode) {
        val next = if (current == ThemeMode.OBSIDIAN) ThemeMode.OLED else ThemeMode.OBSIDIAN
        viewModelScope.launch {
            repository.updateTheme(currentUserId, next)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Theme update failed.") }
        }
    }

    fun addCustomTrack(trackName: String) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val updated = (profile.customTracks + trackName.trim()).distinct().take(6)
        viewModelScope.launch {
            repository.updateCustomTracks(currentUserId, updated)
                .onSuccess { _events.tryEmit("Track added.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not add track.") }
        }
    }

    fun renameTrack(oldName: String, newName: String) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val cleanNew = newName.trim().take(40)
        if (cleanNew.isEmpty()) return
        val updated = profile.customTracks.map { if (it == oldName) cleanNew else it }.distinct()
        viewModelScope.launch {
            repository.updateCustomTracks(currentUserId, updated)
                .onSuccess { _events.tryEmit("Track renamed.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not rename track.") }
        }
    }

    // --- TASKS & ROUTINE ARCHITECT ---
    fun addManualTask(
        title: String,
        description: String,
        track: String,
        blockType: BlockType,
        energyLevel: EnergyLevel,
        scheduledDate: String,
        startTime: String,
        durationMinutes: Int
    ) {
        viewModelScope.launch {
            val count = ((allTasksState.value as? UiState.Success)?.data?.size ?: 0)
            repository.addTask(
                userId = currentUserId,
                title = title,
                description = description,
                track = track,
                blockType = blockType,
                energyLevel = energyLevel,
                scheduledDate = scheduledDate,
                startTime = startTime,
                durationMinutes = durationMinutes,
                sortOrder = count
            ).onSuccess {
                _events.tryEmit("Block added.")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not add task.")
            }
        }
    }

    fun toggleTaskComplete(task: TaskItem) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.toggleTaskComplete(currentUserId, task, profile)
                .onSuccess { xp ->
                    if (xp > 0) _events.tryEmit("Completed  +$xp XP")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update task.") }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(currentUserId, taskId)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not delete task.") }
        }
    }

    fun architectRoutineFromBrainDump(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.length < 4) {
            _aiError.value = "Enter at least one task or thought to structure."
            return
        }
        val profile = (profileState.value as? UiState.Success)?.data
        val targetDate = _selectedDateKey.value
        _isArchitecting.value = true
        _aiError.value = null
        viewModelScope.launch {
            val result = aiService.architectDailyRoutine(
                brainDump = trimmed,
                dateKey = targetDate,
                role = profile?.role ?: "Developer",
                primaryGoal = profile?.primaryGoal.orEmpty(),
                availableTracks = profile?.customTracks ?: listOf("Deep Work", "Skill Learning", "Projects", "Health/Habits", "Personal"),
                energyMode = _selectedEnergyMode.value
            )
            result.onSuccess { draft ->
                repository.saveRoutineAndBlocks(currentUserId, targetDate, trimmed, draft)
                    .onSuccess { _events.tryEmit("Routine architected (${draft.blocks.size} blocks).") }
                    .onFailure { _aiError.value = it.localizedMessage ?: "Failed to save routine." }
            }.onFailure {
                _aiError.value = it.localizedMessage ?: "AI routine architect failed."
            }
            _isArchitecting.value = false
        }
    }

    fun rebalanceMyDay() {
        val targetDate = _selectedDateKey.value
        val tasks = (allTasksState.value as? UiState.Success)?.data.orEmpty()
        val remaining = tasks.filter { it.scheduledDate == targetDate && !it.completed }
        if (remaining.isEmpty()) {
            _events.tryEmit("Nothing left to rebalance.")
            return
        }
        val profile = (profileState.value as? UiState.Success)?.data
        val nowHhMm = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        _isRebalancing.value = true
        _aiError.value = null
        viewModelScope.launch {
            val result = aiService.rebalanceRemainingDay(
                remainingTasks = remaining,
                currentTimeHhMm = nowHhMm,
                energyMode = _selectedEnergyMode.value,
                role = profile?.role ?: "Developer"
            )
            result.onSuccess { draft ->
                repository.replaceIncompleteTasksForDate(currentUserId, targetDate, remaining, draft)
                    .onSuccess { _events.tryEmit("Day rebalanced from $nowHhMm.") }
                    .onFailure { _aiError.value = it.localizedMessage ?: "Failed to save rebalanced day." }
            }.onFailure {
                _aiError.value = it.localizedMessage ?: "Day rebalance failed."
            }
            _isRebalancing.value = false
        }
    }

    // --- CLARITY ROADMAPS ---
    fun generateClarityRoadmap(
        vagueGoal: String,
        currentLevel: String,
        dailyHours: Double,
        endObjective: String
    ) {
        if (vagueGoal.trim().length < 3) {
            _aiError.value = "Describe the goal you want to clarify."
            return
        }
        val profile = (profileState.value as? UiState.Success)?.data
        _isGeneratingRoadmap.value = true
        _aiError.value = null
        viewModelScope.launch {
            val result = aiService.generateClarityRoadmap(
                vagueGoal = vagueGoal.trim(),
                currentLevel = currentLevel.trim(),
                dailyHours = dailyHours,
                endObjective = endObjective.trim(),
                role = profile?.role ?: "Developer"
            )
            result.onSuccess { draft ->
                repository.saveRoadmap(
                    userId = currentUserId,
                    vagueGoal = vagueGoal,
                    currentLevel = currentLevel,
                    dailyHours = dailyHours,
                    endObjective = endObjective,
                    draft = draft
                ).onSuccess {
                    _events.tryEmit("Blueprint created.")
                }.onFailure {
                    _aiError.value = it.localizedMessage ?: "Failed to save roadmap."
                }
            }.onFailure {
                _aiError.value = it.localizedMessage ?: "Clarity Agent failed."
            }
            _isGeneratingRoadmap.value = false
        }
    }

    fun toggleRoadmapMilestone(roadmap: ClarityRoadmap, milestoneIndex: Int) {
        viewModelScope.launch {
            repository.toggleMilestone(currentUserId, roadmap, milestoneIndex)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update milestone.") }
        }
    }

    fun injectRoadmapTasks(roadmap: ClarityRoadmap) {
        viewModelScope.launch {
            repository.injectRoadmapMicroTasks(currentUserId, roadmap)
                .onSuccess { count -> _events.tryEmit("Injected $count micro-tasks into Today.") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to inject micro-tasks.") }
        }
    }

    // --- WEEKLY REPORT ---
    fun generateWeeklyInsights() {
        val tasks = (allTasksState.value as? UiState.Success)?.data.orEmpty()
        val logs = (activityLogsState.value as? UiState.Success)?.data.orEmpty()
        val profile = (profileState.value as? UiState.Success)?.data
        val last7 = DateKeys.lastNDaysKeys(7).toSet()

        val weekTasks = tasks.filter { it.scheduledDate in last7 }
        val completedWeek = weekTasks.count { it.completed }
        val totalWeek = weekTasks.size
        val rate = if (totalWeek == 0) 0 else ((completedWeek * 100) / totalWeek).coerceIn(0, 100)

        val deepMinutes = logs.filter { it.dateKey in last7 }.sumOf { it.deepWorkMinutes }.toInt()
        val recMinutes = logs.filter { it.dateKey in last7 }.sumOf { it.recoveryMinutes }.toInt()
        val deepHours = (deepMinutes / 60.0).let { Math.round(it * 10.0) / 10.0 }

        val breakdown = weekTasks.groupBy { it.track }
            .entries.joinToString("; ") { (k, v) -> "$k: ${v.count { it.completed }}/${v.size}" }
            .ifBlank { "No scheduled blocks yet" }

        _isGeneratingWeekly.value = true
        _aiError.value = null
        viewModelScope.launch {
            val result = aiService.generateWeeklyReportInsights(
                completionRate = rate,
                deepWorkHours = deepHours,
                recoveryMinutes = recMinutes,
                streakDays = profile?.currentStreak?.toInt() ?: 0,
                role = profile?.role ?: "Developer",
                trackBreakdown = breakdown
            )
            result.onSuccess { draft ->
                repository.saveWeeklyReport(
                    userId = currentUserId,
                    completionRate = rate,
                    deepWorkHours = deepHours,
                    completedCount = completedWeek,
                    totalCount = totalWeek,
                    draft = draft
                ).onSuccess {
                    _events.tryEmit("Weekly report updated.")
                }.onFailure {
                    _aiError.value = it.localizedMessage ?: "Failed to save weekly report."
                }
            }.onFailure {
                _aiError.value = it.localizedMessage ?: "Weekly report analysis failed."
            }
            _isGeneratingWeekly.value = false
        }
    }
}
