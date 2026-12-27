package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CadenceRole
import com.example.data.ThemeMode
import com.example.ui.components.CadenceAccentButton
import com.example.ui.components.GlassCard
import com.example.ui.theme.CadenceThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialName: String,
    initialTheme: ThemeMode,
    onComplete: (displayName: String, role: String, primaryGoal: String, themeMode: ThemeMode) -> Unit
) {
    val palette = CadenceThemeTokens.palette
    var displayName by remember { mutableStateOf(initialName.ifBlank { "" }) }
    var selectedRole by remember { mutableStateOf(CadenceRole.DEVELOPER) }
    var primaryGoal by remember { mutableStateOf("") }
    var themeMode by remember { mutableStateOf(initialTheme) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.glassBorderAccent,
        unfocusedBorderColor = palette.glassBorderStrong,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        focusedContainerColor = palette.glassFill,
        unfocusedContainerColor = palette.glassFill,
        cursorColor = palette.accent,
        focusedLabelColor = palette.accent,
        unfocusedLabelColor = palette.textSecondary
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "CALIBRATE",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent
                )
                Text(
                    text = "Configure your track.",
                    style = MaterialTheme.typography.displaySmall,
                    color = palette.textPrimary
                )
                Text(
                    text = "Cadence tailors energy pacing, clarity paths, and arena context around your primary role.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }

            GlassCard(contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 60) displayName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_name_input")
                    )
                    OutlinedTextField(
                        value = primaryGoal,
                        onValueChange = { if (it.length <= 200) primaryGoal = it },
                        label = { Text("Primary 90-day focus goal") },
                        placeholder = { Text("e.g. Ship v1 product & train 4x/week") },
                        colors = fieldColors,
                        shape = RoundedCornerShape(14.dp),
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_goal_input")
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ROLE / TRACK",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textTertiary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CadenceRole.entries.forEach { role ->
                        val active = role == selectedRole
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) palette.accent.copy(alpha = 0.14f) else palette.glassFill)
                                .border(
                                    width = 1.dp,
                                    color = if (active) palette.accent else palette.glassBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedRole = role }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = role.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (active) palette.accent else palette.textPrimary
                            )
                            Text(
                                text = role.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "DISPLAY SURFACE",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textTertiary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val active = mode == themeMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) palette.glassFillStrong else palette.glassFill)
                                .border(
                                    width = 1.dp,
                                    color = if (active) palette.glassBorderAccent else palette.glassBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { themeMode = mode }
                                .padding(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (active) palette.accent else palette.textPrimary
                                )
                                Text(
                                    text = if (mode == ThemeMode.OLED) "#000000 pure" else "#0A0A0F depth",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            CadenceAccentButton(
                text = "Enter Daily Goals",
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                testTag = "onboarding_submit_button",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onComplete(
                        displayName.ifBlank { initialName.ifBlank { "Cadence User" } },
                        selectedRole.label,
                        primaryGoal,
                        themeMode
                    )
                }
            )
        }
    }
}
