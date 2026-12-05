package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.i18n.AppStrings
import com.example.ui.theme.MonoMathFontFamily

/**
 * Ensures mathematical expressions, equations, and numbers always render Left-to-Right
 * even when embedded inside Arabic RTL layouts.
 */
@Composable
fun LtrMathBlock(
    expression: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = expression,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = MonoMathFontFamily,
                    fontWeight = FontWeight.Medium,
                    color = contentColor,
                ),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
fun ReverseTraceTimeline(
    strings: AppStrings,
    lastStep: String,
    divergenceStep: String,
    foundationalRule: String,
    practicePassed: Boolean,
    retryCompleted: Boolean,
    modifier: Modifier = Modifier,
) {
    val steps = listOf(
        TimelineStepData(
            icon = Icons.Rounded.History,
            label = if (strings.language.code == "ar") "نقطة البداية (آخر خطوة)" else "Final Written Step",
            detail = lastStep.lineSequence().lastOrNull { it.isNotBlank() }?.take(90) ?: "...",
            tint = MaterialTheme.colorScheme.primary,
            isActive = true,
        ),
        TimelineStepData(
            icon = Icons.Rounded.FindInPage,
            label = if (strings.language.code == "ar") "نقطة الانحراف الأولى" else "Earliest Divergence",
            detail = divergenceStep.ifBlank { foundationalRule }.take(110),
            tint = MaterialTheme.colorScheme.tertiary,
            isActive = true,
        ),
        TimelineStepData(
            icon = Icons.Rounded.Psychology,
            label = strings.foundationalRuleChip,
            detail = foundationalRule,
            tint = MaterialTheme.colorScheme.tertiary,
            isActive = true,
        ),
        TimelineStepData(
            icon = Icons.Rounded.AutoFixHigh,
            label = strings.microPracticeTitle,
            detail = if (practicePassed) strings.foundationStrongerBanner else strings.checkUnderstandingButton,
            tint = if (practicePassed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
            isActive = practicePassed,
        ),
        TimelineStepData(
            icon = Icons.Rounded.CheckCircle,
            label = strings.originalRetryTitle,
            detail = if (retryCompleted) strings.statusRepaired else strings.originalRetryPrompt.take(90),
            tint = if (retryCompleted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
            isActive = retryCompleted,
        ),
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = if (strings.language.code == "ar") "الخط الزمني للتشخيص العكسي" else "Reverse-Trace Diagnostic Timeline",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            steps.forEachIndexed { idx, step ->
                val dotColor by animateColorAsState(
                    targetValue = if (step.isActive) step.tint else MaterialTheme.colorScheme.outline,
                    label = "timeline_dot",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(dotColor.copy(alpha = 0.14f))
                                .border(1.5.dp, dotColor, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = step.icon,
                                contentDescription = step.label,
                                tint = dotColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (idx < steps.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(28.dp)
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.padding(bottom = if (idx < steps.lastIndex) 10.dp else 0.dp)) {
                        Text(
                            text = step.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (step.isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = step.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private data class TimelineStepData(
    val icon: ImageVector,
    val label: String,
    val detail: String,
    val tint: Color,
    val isActive: Boolean,
)

@Composable
fun ErrorBanner(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.error,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            if (onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
