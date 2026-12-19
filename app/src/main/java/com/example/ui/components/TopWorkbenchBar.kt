package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schema
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ElectronicsFormat
import com.example.model.FlowMode
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SafeGreen
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated

@Composable
fun TopWorkbenchBar(
    circuitName: String,
    isRunning: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    hasShort: Boolean,
    activeCurrentA: Double,
    totalPowerW: Double,
    schematicMode: Boolean,
    flowMode: FlowMode,
    snapToGrid: Boolean,
    onToggleRun: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenLibrary: () -> Unit,
    onSaveClick: () -> Unit,
    onFitView: () -> Unit,
    onToggleSchematic: () -> Unit,
    onCycleFlowMode: () -> Unit,
    onToggleSnap: () -> Unit,
    onClearBench: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = SurfaceDark.copy(alpha = 0.94f),
        tonalElevation = 4.dp
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Brand emblem + Circuit title
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CopperAmber.copy(alpha = 0.16f))
                            .border(1.dp, CopperAmber.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = "VoltLab",
                            tint = CopperAmber,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "VoltLab",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            // Live telemetry indicator dot + short status
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            hasShort -> DangerRed
                                            isRunning -> SafeGreen
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (activeCurrentA > 0.001) {
                                    "${ElectronicsFormat.formatCurrentShort(activeCurrentA)} · ${ElectronicsFormat.formatPower(totalPowerW)}"
                                } else {
                                    if (isRunning) "LIVE" else "PAUSED"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasShort) DangerRed else ElectricCyan,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = circuitName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Primary quick actions (>= 48.dp touch targets naturally!)
                IconButton(
                    onClick = onToggleRun,
                    modifier = Modifier.testTag("toggle_run_button")
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(if (isRunning) R.string.action_pause else R.string.action_play),
                        tint = if (isRunning) SafeGreen else CopperAmber
                    )
                }

                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.testTag("undo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = stringResource(R.string.action_undo),
                        tint = if (canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
                    )
                }

                IconButton(
                    onClick = onOpenLibrary,
                    modifier = Modifier.testTag("library_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = stringResource(R.string.action_library),
                        tint = CopperAmber
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("more_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.action_more),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = SurfaceElevated
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_save)) },
                            leadingIcon = { Icon(Icons.Filled.Save, contentDescription = null, tint = CopperAmber) },
                            onClick = {
                                menuExpanded = false
                                onSaveClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_redo)) },
                            enabled = canRedo,
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onRedo()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_fit)) },
                            leadingIcon = { Icon(Icons.Filled.CenterFocusStrong, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onFitView()
                            }
                        )
                        HorizontalDivider(color = SurfaceBorder)
                        DropdownMenuItem(
                            text = { Text(if (schematicMode) "Switch to Practical View" else "Switch to Schematic View") },
                            leadingIcon = { Icon(Icons.Filled.Schema, contentDescription = null, tint = ElectricCyan) },
                            onClick = {
                                menuExpanded = false
                                onToggleSchematic()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Flow: ${flowMode.label}") },
                            leadingIcon = { Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = CopperAmber) },
                            onClick = {
                                menuExpanded = false
                                onCycleFlowMode()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Snap to grid: ${if (snapToGrid) "On" else "Off"}") },
                            leadingIcon = { Icon(Icons.Filled.GridOn, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onToggleSnap()
                            }
                        )
                        HorizontalDivider(color = SurfaceBorder)
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_clear), color = DangerRed) },
                            leadingIcon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = DangerRed) },
                            onClick = {
                                menuExpanded = false
                                onClearBench()
                            }
                        )
                    }
                }
            }
            HorizontalDivider(color = SurfaceBorder.copy(alpha = 0.7f), thickness = 1.dp)
        }
    }
}
