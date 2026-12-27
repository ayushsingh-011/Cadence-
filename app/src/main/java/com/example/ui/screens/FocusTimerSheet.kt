package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.AmbientSound
import com.example.core.DateKeys
import com.example.ui.components.CadenceAccentButton
import com.example.ui.components.CadenceGhostButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPill
import com.example.ui.theme.CadenceThemeTokens
import com.example.ui.theme.TabularMetricStyle
import com.example.ui.viewmodel.FocusSessionState

@Composable
fun ZenFocusLockOverlay(
    session: FocusSessionState,
    onMinimize: () -> Unit,
    onEndSession: () -> Unit,
    onToggleRunning: () -> Unit,
    onReset: () -> Unit,
    onSelectSound: (AmbientSound) -> Unit,
    onImStuck: () -> Unit,
    onComplete: () -> Unit
) {
    val palette = CadenceThemeTokens.palette
    val progress = 1f - (session.remainingSeconds.toFloat() / session.totalSeconds.toFloat()).coerceIn(0f, 1f)

    Dialog(
        onDismissRequest = onMinimize,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF050608),
                            palette.background,
                            Color(0xFF020304)
                        )
                    )
                )
                .safeDrawingPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top bar: minimize to Dynamic Island + end session
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onMinimize,
                        modifier = Modifier.testTag("focus_minimize_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Minimize to Dynamic Island",
                            tint = palette.textSecondary
                        )
                    }
                    GlassPill(
                        text = "FOCUS LOCK  •  ${session.task.blockTypeEnum.label.uppercase()}",
                        accent = true
                    )
                    IconButton(onClick = onEndSession) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "End focus session",
                            tint = palette.textTertiary
                        )
                    }
                }

                // Center timer + task title
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Text(
                        text = session.task.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )

                    Box(
                        modifier = Modifier.size(240.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(240.dp)) {
                            val strokeWidth = 10.dp.toPx()
                            drawArc(
                                color = palette.glassBorderStrong,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = palette.accent,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = DateKeys.formatCountdown(session.remainingSeconds),
                                style = TabularMetricStyle.copy(fontSize = 52.sp, fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (session.running) "LOCKED IN" else "PAUSED",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (session.running) palette.accent else palette.textTertiary
                            )
                        }
                    }

                    // Ambient Audio Synthesizer controls (zero external files)
                    GlassCard(
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Ambient sound",
                                tint = palette.textSecondary,
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(18.dp)
                            )
                            AmbientSound.entries.forEach { sound ->
                                val active = sound == session.ambientSound
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(if (active) palette.accent.copy(alpha = 0.18f) else Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (active) palette.accent else palette.glassBorder,
                                            RoundedCornerShape(100.dp)
                                        )
                                        .clickable { onSelectSound(sound) }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = when (sound) {
                                            AmbientSound.SILENCE -> "Quiet"
                                            AmbientSound.BROWN_NOISE -> "Brown"
                                            AmbientSound.SOFT_RAIN -> "Rain"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) palette.accent else palette.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    // "I'm Stuck" Panic Button -> 2-minute micro-step
                    AnimatedVisibility(visible = session.twoMinuteStep != null) {
                        GlassCard(
                            highlighted = true,
                            cornerRadius = 20.dp,
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Text(
                                text = "YOUR 2-MINUTE FIRST STEP",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = session.twoMinuteStep.orEmpty(),
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            if (!session.frictionNote.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = session.frictionNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }

                // Bottom action cluster
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(palette.glassFillStrong)
                                .border(1.dp, palette.glassBorder, CircleShape)
                                .clickable(onClick = onReset),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Reset sprint timer",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        CadenceGhostButton(
                            text = if (session.running) "Pause" else "Resume",
                            icon = if (session.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            modifier = Modifier.weight(1f),
                            onClick = onToggleRunning
                        )
                        CadenceAccentButton(
                            text = "Complete",
                            icon = Icons.Rounded.Check,
                            testTag = "timer_complete_button",
                            modifier = Modifier.weight(1f),
                            onClick = onComplete
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(100.dp))
                            .background(palette.glassFill)
                            .border(1.dp, palette.glassBorder, RoundedCornerShape(100.dp))
                            .clickable(enabled = !session.loadingUnblock, onClick = onImStuck)
                            .testTag("im_stuck_button")
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (session.loadingUnblock) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = palette.accent
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Psychology,
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = "I'm Stuck — Give Me a 2-Min Step",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
