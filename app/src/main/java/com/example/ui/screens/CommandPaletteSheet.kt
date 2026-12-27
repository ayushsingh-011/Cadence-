package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode
import com.example.ui.components.SpecularDivider
import com.example.ui.theme.CadenceThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommandPaletteSheet(
    themeMode: ThemeMode,
    hasPendingTasks: Boolean,
    onDismiss: () -> Unit,
    onNavigate: (CadenceTab) -> Unit,
    onRebalance: () -> Unit,
    onToggleTheme: () -> Unit,
    onStartNextFocus: () -> Unit
) {
    val palette = CadenceThemeTokens.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceElevated,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "QUICK COMMAND",
                style = MaterialTheme.typography.labelMedium,
                color = palette.accent,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            if (hasPendingTasks) {
                CommandRow(
                    icon = Icons.Rounded.PlayArrow,
                    title = "Start Focus Lock on Next Move",
                    subtitle = "Enter distraction-free sprint timer",
                    onClick = { onDismiss(); onStartNextFocus() }
                )
                CommandRow(
                    icon = Icons.Rounded.AutoFixHigh,
                    title = "Rebalance My Day",
                    subtitle = "Salvage remaining hours without guilt",
                    onClick = { onDismiss(); onRebalance() }
                )
            }

            CommandRow(
                icon = Icons.Rounded.Contrast,
                title = "Switch to ${if (themeMode == ThemeMode.OLED) "Obsidian Dark" else "Pure OLED Black"}",
                subtitle = "Toggle canvas depth",
                onClick = { onDismiss(); onToggleTheme() }
            )

            SpecularDivider(modifier = Modifier.padding(vertical = 6.dp))

            Text(
                text = "JUMP TO WORKSPACE",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textTertiary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            CadenceTab.entries.forEach { tab ->
                CommandRow(
                    icon = tab.selectedIcon,
                    title = tab.label,
                    subtitle = "Open ${tab.label} workspace",
                    onClick = { onDismiss(); onNavigate(tab) }
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CommandRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = CadenceThemeTokens.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.glassFill)
            .border(1.dp, palette.glassBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
    }
}
