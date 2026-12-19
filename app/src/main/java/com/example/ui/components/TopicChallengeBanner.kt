package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.CircuitPreset
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SafeGreen
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceElevated

@Composable
fun TopicChallengeBanner(
    preset: CircuitPreset,
    isCompleted: Boolean,
    onRevealSolution: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember(preset.id) { mutableStateOf(true) }

    val borderColor = if (isCompleted) SafeGreen.copy(alpha = 0.75f) else ElectricCyan.copy(alpha = 0.65f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .testTag("topic_challenge_banner"),
        shape = RoundedCornerShape(16.dp),
        color = SurfaceElevated.copy(alpha = 0.94f),
        shadowElevation = 6.dp
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isCompleted) Icons.Filled.CheckCircle else Icons.Filled.School,
                    contentDescription = null,
                    tint = if (isCompleted) SafeGreen else ElectricCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isCompleted) "Completed: ${preset.title}" else "Lab: ${preset.title}",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isCompleted) SafeGreen else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${preset.topic.shortTitle} · ${preset.formula}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CopperAmber
                    )
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse guide" else "Expand guide"
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("dismiss_challenge_button")) {
                    Icon(Icons.Filled.Close, contentDescription = "Close guide")
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(end = 8.dp, bottom = 4.dp)) {
                    Text(
                        text = preset.designGoal,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    preset.wiringSteps.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 1.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isCompleted) "Circuit energized & working!" else "Switch to Wire mode to connect terminals",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCompleted) SafeGreen else ElectricCyan,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background((if (isCompleted) SafeGreen else SurfaceBorder).copy(alpha = 0.25f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        if (!isCompleted) {
                            TextButton(
                                onClick = onRevealSolution,
                                modifier = Modifier.testTag("reveal_solution_button")
                            ) {
                                Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = CopperAmber, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Show Solution", color = CopperAmber)
                            }
                        }
                    }
                }
            }
        }
    }
}
