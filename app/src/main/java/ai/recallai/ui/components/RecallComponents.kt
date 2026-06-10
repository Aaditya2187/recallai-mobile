package ai.recallai.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ai.recallai.ui.theme.RecallColors

@Composable
fun RecallScreenBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                colors = listOf(
                    RecallColors.Background,
                    RecallColors.BackgroundMid,
                    RecallColors.Background,
                ),
            ),
        ),
    ) {
        content()
    }
}

@Composable
fun AppHeader(
    status: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "RecallAI",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "On-device memory",
                    style = MaterialTheme.typography.bodySmall,
                    color = RecallColors.TextDim,
                )
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = RecallColors.SurfaceHighlight.copy(alpha = 0.6f),
                border = androidx.compose.foundation.BorderStroke(1.dp, RecallColors.BorderSubtle),
            ) {
                Text(
                    text = "Offline ready",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = RecallColors.Success,
                )
            }
        }
        if (status.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            StatusBanner(status)
        }
    }
}

@Composable
fun StatusBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = RecallColors.SurfaceElevated.copy(alpha = 0.85f),
        border = androidx.compose.foundation.BorderStroke(1.dp, RecallColors.BorderSubtle),
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodySmall,
            color = RecallColors.TextMuted,
        )
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val containerColor = if (highlight) {
        RecallColors.SurfaceHighlight.copy(alpha = 0.55f)
    } else {
        RecallColors.SurfaceElevated.copy(alpha = 0.72f)
    }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        RecallColors.Border.copy(alpha = 0.5f),
                        RecallColors.BorderSubtle.copy(alpha = 0.2f),
                    ),
                ),
                shape = MaterialTheme.shapes.large,
            ),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        content = { Column(Modifier.padding(16.dp), content = content) },
    )
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    action: @Composable (RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall)
            }
        }
        action?.invoke(this)
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = RecallColors.Accent,
            disabledContainerColor = RecallColors.SurfaceHighlight,
            contentColor = Color.White,
            disabledContentColor = RecallColors.TextDim,
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 2.dp,
            pressedElevation = 6.dp,
        ),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.size(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = MaterialTheme.shapes.medium,
        border = androidx.compose.foundation.BorderStroke(1.dp, RecallColors.Border),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = RecallColors.TextSecondary,
            disabledContentColor = RecallColors.TextDim,
        ),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun TextActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(onClick = onClick, modifier = modifier) {
        Text(text, color = RecallColors.AccentBright, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun RecallTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder, color = RecallColors.TextDim) },
        modifier = modifier.fillMaxWidth(),
        minLines = minLines,
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = RecallColors.Accent,
            unfocusedBorderColor = RecallColors.BorderSubtle,
            focusedLabelColor = RecallColors.AccentBright,
            unfocusedLabelColor = RecallColors.TextMuted,
            cursorColor = RecallColors.Accent,
            focusedTextColor = RecallColors.TextPrimary,
            unfocusedTextColor = RecallColors.TextPrimary,
            focusedContainerColor = RecallColors.Surface.copy(alpha = 0.5f),
            unfocusedContainerColor = RecallColors.Surface.copy(alpha = 0.35f),
        ),
    )
}

@Composable
fun RecallCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(RecallColors.Surface.copy(alpha = 0.4f))
            .padding(end = 8.dp),
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = RecallColors.Accent,
                uncheckedColor = RecallColors.Border,
            ),
        )
        Text(label, style = MaterialTheme.typography.bodyMedium, color = RecallColors.TextSecondary)
    }
}

@Composable
fun RecallFilterChip(
    label: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = false,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        shape = MaterialTheme.shapes.small,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = RecallColors.SurfaceHighlight.copy(alpha = 0.5f),
            labelColor = RecallColors.TextSecondary,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = false,
            borderColor = RecallColors.BorderSubtle,
        ),
    )
}

@Composable
fun TagChip(text: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = RecallColors.AccentGlow.copy(alpha = 0.45f),
        border = androidx.compose.foundation.BorderStroke(1.dp, RecallColors.Accent.copy(alpha = 0.35f)),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = RecallColors.AccentBright,
        )
    }
}

@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier = modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun MetricRow(label: String, detail: String, timestamp: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = RecallColors.TextPrimary)
            Text(detail, style = MaterialTheme.typography.bodySmall)
        }
        if (!timestamp.isNullOrBlank()) {
            Text(timestamp, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun RecallProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    LinearProgressIndicator(
        progress = { progress },
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp)),
        color = RecallColors.Accent,
        trackColor = RecallColors.SurfaceHighlight,
    )
}

@Composable
fun IndeterminateProgressBar(modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp)),
        color = RecallColors.Accent,
        trackColor = RecallColors.SurfaceHighlight,
    )
}

@Composable
fun RecordOrb(
    recording: Boolean,
    ingesting: Boolean,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "recordPulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val coreColor by animateColorAsState(
        targetValue = when {
            ingesting -> RecallColors.Accent
            recording -> RecallColors.RecordActive
            else -> RecallColors.RecordIdle
        },
        label = "orbColor",
    )
    val scale = if (recording) pulse else 1f

    Box(
        modifier = modifier.size(120.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (recording) {
            Box(
                Modifier
                    .size((120 * scale).dp)
                    .clip(CircleShape)
                    .background(RecallColors.RecordActive.copy(alpha = 0.15f)),
            )
        }
        Box(
            Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            coreColor.copy(alpha = 0.9f),
                            coreColor.copy(alpha = 0.55f),
                        ),
                    ),
                )
                .border(2.dp, Color.White.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = when {
                    ingesting -> "…"
                    recording -> "REC"
                    else -> "MIC"
                },
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun ReadyBadge(ready: Boolean, readyText: String, pendingText: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (ready) RecallColors.Success.copy(alpha = 0.12f) else RecallColors.Warning.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (ready) RecallColors.Success.copy(alpha = 0.35f) else RecallColors.Warning.copy(alpha = 0.35f),
        ),
    ) {
        Text(
            text = if (ready) readyText else pendingText,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (ready) RecallColors.Success else RecallColors.Warning,
        )
    }
}
