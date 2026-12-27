package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.DateKeys
import com.example.core.signOutUser
import com.example.data.BlockType
import com.example.data.DefaultFocusTracks
import com.example.data.EnergyLevel
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.ui.components.LiquidGlassAmbientBackdrop
import com.example.ui.theme.CadenceThemeTokens
import com.example.ui.theme.TabularMetricStyle
import com.example.ui.viewmodel.CadenceViewModel
import com.example.ui.viewmodel.FocusSessionState
import kotlinx.coroutines.launch

enum class CadenceTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DAILY("Daily", Icons.Rounded.Today, Icons.Outlined.Today, "nav_daily"),
    CLARITY("Clarity", Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_clarity"),
    TRACKS("Tracks", Icons.Rounded.Layers, Icons.Outlined.Layers, "nav_tracks"),
    REPORT("Report", Icons.Rounded.Assessment, Icons.Outlined.Assessment, "nav_report"),
    ARENA("Arena", Icons.Rounded.Leaderboard, Icons.Outlined.Leaderboard, "nav_arena")
}

@Composable
fun CadenceAppShell(
    viewModel: CadenceViewModel,
    initialDisplayName: String,
    themeMode: ThemeMode,
    onSignOutComplete: () -> Unit
) {
    val palette = CadenceThemeTokens.palette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(CadenceTab.DAILY) }
    var showCommandPalette by remember { mutableStateOf(false) }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val allTasksState by viewModel.allTasksState.collectAsStateWithLifecycle()
    val routineState by viewModel.selectedRoutineState.collectAsStateWithLifecycle()
    val roadmapsState by viewModel.roadmapsState.collectAsStateWithLifecycle()
    val activityLogsState by viewModel.activityLogsState.collectAsStateWithLifecycle()
    val weeklyReportState by viewModel.weeklyReportState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()

    val selectedDateKey by viewModel.selectedDateKey.collectAsStateWithLifecycle()
    val selectedEnergyMode by viewModel.selectedEnergyMode.collectAsStateWithLifecycle()
    val selectedArenaMonth by viewModel.selectedArenaMonth.collectAsStateWithLifecycle()
    val isArchitecting by viewModel.isArchitecting.collectAsStateWithLifecycle()
    val isRebalancing by viewModel.isRebalancing.collectAsStateWithLifecycle()
    val isGeneratingRoadmap by viewModel.isGeneratingRoadmap.collectAsStateWithLifecycle()
    val isGeneratingWeekly by viewModel.isGeneratingWeekly.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val focusSession by viewModel.focusSession.collectAsStateWithLifecycle()
    val showFocusLockOverlay by viewModel.showFocusLockOverlay.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back handler returns secondary tabs to Daily Goals
    BackHandler(enabled = currentTab != CadenceTab.DAILY) {
        currentTab = CadenceTab.DAILY
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = palette.accent,
                    strokeWidth = 2.dp
                )
            }
            return
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = pState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.danger
                )
            }
            return
        }
        is UiState.Success -> {
            val profile = pState.data
            if (profile == null || !profile.onboarded) {
                OnboardingScreen(
                    initialName = profile?.displayName?.ifBlank { initialDisplayName } ?: initialDisplayName,
                    initialTheme = ThemeMode.fromWire(profile?.themePref),
                    onComplete = { name, role, goal, theme ->
                        viewModel.completeOnboarding(name, role, goal, theme)
                    }
                )
                return
            }

            val allTasks = (allTasksState as? UiState.Success)?.data.orEmpty()
            val tasksForDate = remember(allTasks, selectedDateKey) {
                allTasks.filter { it.scheduledDate == selectedDateKey }
            }
            val nextPendingTask = remember(tasksForDate) {
                tasksForDate.firstOrNull { !it.completed }
            }
            val routine = (routineState as? UiState.Success)?.data
            val roadmaps = (roadmapsState as? UiState.Success)?.data.orEmpty()
            val activityLogs = (activityLogsState as? UiState.Success)?.data.orEmpty()
            val weeklyReport = (weeklyReportState as? UiState.Success)?.data
            val leaderboard = (leaderboardState as? UiState.Success)?.data.orEmpty()

            val showToast: (String) -> Unit = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                LiquidGlassAmbientBackdrop(modifier = Modifier.fillMaxSize())
                val useRail = maxWidth >= 600.dp

                val mainContent: @Composable (Modifier) -> Unit = { mod ->
                    Box(
                        modifier = mod.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 720.dp)
                        ) {
                            Crossfade(
                                targetState = currentTab,
                                label = "cadence_tab_crossfade"
                            ) { tab ->
                                when (tab) {
                                    CadenceTab.DAILY -> DailyGoalsScreen(
                                        profile = profile,
                                        selectedDateKey = selectedDateKey,
                                        energyMode = selectedEnergyMode,
                                        tasksForDate = tasksForDate,
                                        routine = routine,
                                        isArchitecting = isArchitecting,
                                        isRebalancing = isRebalancing,
                                        aiError = aiError,
                                        themeMode = themeMode,
                                        onSelectDate = viewModel::selectDate,
                                        onSelectEnergyMode = viewModel::selectEnergyMode,
                                        onToggleTheme = { viewModel.toggleTheme(themeMode) },
                                        onOpenCommandPalette = { showCommandPalette = true },
                                        onSignOut = {
                                            signOutUser(credentialManager, scope, onSignOutComplete)
                                        },
                                        onArchitectRoutine = viewModel::architectRoutineFromBrainDump,
                                        onRebalanceDay = viewModel::rebalanceMyDay,
                                        onDismissAiError = viewModel::dismissAiError,
                                        onToggleTask = viewModel::toggleTaskComplete,
                                        onDeleteTask = viewModel::deleteTask,
                                        onStartFocus = viewModel::openFocusTimer,
                                        onAddManualTask = { title, desc, track, blockType, energy, start, duration ->
                                            viewModel.addManualTask(
                                                title = title,
                                                description = desc,
                                                track = track,
                                                blockType = blockType,
                                                energyLevel = energy,
                                                scheduledDate = selectedDateKey,
                                                startTime = start,
                                                durationMinutes = duration
                                            )
                                        },
                                        onMessage = showToast
                                    )

                                    CadenceTab.CLARITY -> ClarityAgentScreen(
                                        roadmaps = roadmaps,
                                        isGenerating = isGeneratingRoadmap,
                                        aiError = aiError,
                                        onDismissError = viewModel::dismissAiError,
                                        onGenerateRoadmap = viewModel::generateClarityRoadmap,
                                        onToggleMilestone = viewModel::toggleRoadmapMilestone,
                                        onInjectDailyTasks = viewModel::injectRoadmapTasks
                                    )

                                    CadenceTab.TRACKS -> FocusTracksScreen(
                                        tracks = profile.customTracks.ifEmpty { DefaultFocusTracks },
                                        allTasks = allTasks,
                                        onToggleTask = viewModel::toggleTaskComplete,
                                        onAddTaskToTrack = { track, title, duration ->
                                            viewModel.addManualTask(
                                                title = title,
                                                description = "",
                                                track = track,
                                                blockType = BlockType.DEEP_WORK,
                                                energyLevel = EnergyLevel.HIGH,
                                                scheduledDate = selectedDateKey,
                                                startTime = "",
                                                durationMinutes = duration
                                            )
                                        },
                                        onAddTrack = viewModel::addCustomTrack,
                                        onRenameTrack = viewModel::renameTrack
                                    )

                                    CadenceTab.REPORT -> WeeklyReportScreen(
                                        allTasks = allTasks,
                                        activityLogs = activityLogs,
                                        weeklyReport = weeklyReport,
                                        streakDays = profile.currentStreak.toInt(),
                                        isGenerating = isGeneratingWeekly,
                                        aiError = aiError,
                                        onGenerateReport = viewModel::generateWeeklyInsights,
                                        onMessage = showToast
                                    )

                                    CadenceTab.ARENA -> MonthlyArenaScreen(
                                        currentUserId = viewModel.currentUserId,
                                        profile = profile,
                                        selectedMonth = selectedArenaMonth,
                                        entries = leaderboard,
                                        onSelectMonth = viewModel::selectArenaMonth
                                    )
                                }
                            }
                        }
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = {
                        SnackbarHost(snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = palette.surfaceElevated,
                                contentColor = palette.textPrimary
                            )
                        }
                    },
                    bottomBar = {
                        if (!useRail) {
                            FloatingLiquidGlassDock(
                                currentTab = currentTab,
                                onSelectTab = { currentTab = it }
                            )
                        }
                    }
                ) { innerPadding ->
                    if (useRail) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            NavigationRail(
                                containerColor = palette.surface.copy(alpha = 0.9f),
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .border(width = 1.dp, color = palette.glassBorder)
                            ) {
                                Spacer(Modifier.height(12.dp))
                                CadenceTab.entries.forEach { tab ->
                                    val selected = tab == currentTab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        modifier = Modifier.testTag(tab.testTag),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = palette.accent,
                                            selectedTextColor = palette.textPrimary,
                                            indicatorColor = palette.accent.copy(alpha = 0.14f),
                                            unselectedIconColor = palette.textTertiary,
                                            unselectedTextColor = palette.textTertiary
                                        )
                                    )
                                }
                            }
                            mainContent(Modifier.weight(1f))
                        }
                    } else {
                        mainContent(Modifier.padding(innerPadding))
                    }
                }

                // Dynamic Island Live Pill for minimized Focus Lock sessions
                val activeSession = focusSession
                AnimatedVisibility(
                    visible = activeSession != null && !showFocusLockOverlay,
                    enter = fadeIn(tween(200)) + slideInVertically { -it },
                    exit = fadeOut(tween(180)) + slideOutVertically { -it },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 6.dp)
                ) {
                    if (activeSession != null) {
                        DynamicIslandFocusPill(
                            session = activeSession,
                            onClick = viewModel::reopenFocusLock
                        )
                    }
                }
            }

            // Full-Screen Zen Focus Lock Overlay
            val session = focusSession
            if (session != null && showFocusLockOverlay) {
                ZenFocusLockOverlay(
                    session = session,
                    onMinimize = viewModel::minimizeFocusLock,
                    onEndSession = viewModel::endFocusSession,
                    onToggleRunning = viewModel::toggleFocusRunning,
                    onReset = viewModel::resetFocusTimer,
                    onSelectSound = viewModel::selectAmbientSound,
                    onImStuck = viewModel::requestTwoMinuteStarter,
                    onComplete = viewModel::completeActiveFocusTask
                )
            }

            // Quick Command Palette Sheet
            if (showCommandPalette) {
                CommandPaletteSheet(
                    themeMode = themeMode,
                    hasPendingTasks = nextPendingTask != null,
                    onDismiss = { showCommandPalette = false },
                    onNavigate = { tab -> currentTab = tab },
                    onRebalance = viewModel::rebalanceMyDay,
                    onToggleTheme = { viewModel.toggleTheme(themeMode) },
                    onStartNextFocus = {
                        nextPendingTask?.let { viewModel.openFocusTimer(it) }
                    }
                )
            }
        }
    }
}

@Composable
private fun FloatingLiquidGlassDock(
    currentTab: CadenceTab,
    onSelectTab: (CadenceTab) -> Unit
) {
    val palette = CadenceThemeTokens.palette
    val dockShape = RoundedCornerShape(32.dp)
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0x3DFFFFFF),
            palette.glassBorder,
            Color(0x12FFFFFF)
        )
    )
    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            palette.surfaceElevated.copy(alpha = 0.88f),
            palette.surface.copy(alpha = 0.94f)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = dockShape,
                    ambientColor = Color.Black.copy(alpha = 0.65f),
                    spotColor = Color.Black.copy(alpha = 0.65f)
                )
                .clip(dockShape)
                .background(brush = fillBrush, shape = dockShape)
                .border(width = 1.dp, brush = borderBrush, shape = dockShape)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CadenceTab.entries.forEach { tab ->
                val isSelected = tab == currentTab
                val pillFill by animateColorAsState(
                    targetValue = if (isSelected) palette.accent.copy(alpha = 0.16f) else Color.Transparent,
                    animationSpec = spring(),
                    label = "dock_pill_fill"
                )
                val pillBorder by animateColorAsState(
                    targetValue = if (isSelected) palette.accent.copy(alpha = 0.36f) else Color.Transparent,
                    animationSpec = spring(),
                    label = "dock_pill_border"
                )
                val contentTint by animateColorAsState(
                    targetValue = if (isSelected) palette.accent else palette.textTertiary,
                    animationSpec = spring(),
                    label = "dock_content_tint"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(pillFill)
                        .border(1.dp, pillBorder, RoundedCornerShape(26.dp))
                        .clickable(role = Role.Tab) { onSelectTab(tab) }
                        .semantics {
                            selected = isSelected
                            contentDescription = tab.label
                        }
                        .testTag(tab.testTag)
                        .padding(vertical = 6.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = null,
                        tint = contentTint,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) palette.textPrimary else palette.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DynamicIslandFocusPill(
    session: FocusSessionState,
    onClick: () -> Unit
) {
    val palette = CadenceThemeTokens.palette
    val pillShape = RoundedCornerShape(100.dp)
    val pulseTransition = rememberInfiniteTransition(label = "island_pulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = if (session.running) 0.45f else 0.7f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "island_dot_alpha"
    )

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(pillShape)
            .clickable(onClick = onClick)
            .testTag("dynamic_island_focus_pill")
            .semantics {
                contentDescription = "Active focus session ${session.task.title}, ${DateKeys.formatCountdown(session.remainingSeconds)} remaining. Tap to expand."
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = pillShape,
                    ambientColor = Color.Black,
                    spotColor = Color.Black
                )
                .background(Color(0xFF050608).copy(alpha = 0.96f), pillShape)
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            palette.accent.copy(alpha = 0.45f),
                            palette.glassBorderStrong,
                            palette.accent.copy(alpha = 0.25f)
                        )
                    ),
                    shape = pillShape
                )
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(if (session.running) dotAlpha else 0.4f)
                    .clip(CircleShape)
                    .background(if (session.running) palette.accent else palette.textTertiary)
            )
            Text(
                text = session.task.title,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(
                text = DateKeys.formatCountdown(session.remainingSeconds),
                style = TabularMetricStyle.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (session.running) palette.accent else palette.textSecondary
            )
        }
    }
}
