package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DiagnosticSessionDoc
import com.example.data.GuidedSessionDoc
import com.example.data.UserProfileDoc
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import java.util.Calendar

private fun dayKeyForMillis(millis: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
}

private fun previousDayMillis(dayStartMillis: Long, daysBack: Int): Long {
    return Calendar.getInstance().apply {
        timeInMillis = dayStartMillis
        add(Calendar.DAY_OF_YEAR, -daysBack)
    }.timeInMillis
}

internal fun computeActivityStreakDays(
    diagnosticSessions: List<DiagnosticSessionDoc>,
    guidedSessions: List<GuidedSessionDoc>,
    profileStreakDays: Long,
    nowMillis: Long = System.currentTimeMillis(),
): Long {
    val activeDayKeys = buildSet {
        diagnosticSessions.forEach { session ->
            session.createdAt?.toDate()?.time?.let { add(dayKeyForMillis(it)) }
        }
        guidedSessions.forEach { session ->
            session.createdAt?.toDate()?.time?.let { add(dayKeyForMillis(it)) }
        }
    }
    if (activeDayKeys.isEmpty()) {
        return profileStreakDays.coerceAtLeast(0L)
    }

    val todayStart = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val todayKey = dayKeyForMillis(todayStart)
    val startOffset = if (todayKey in activeDayKeys) 0 else 1
    var streak = 0L
    var offset = startOffset
    while (offset < 365) {
        val key = dayKeyForMillis(previousDayMillis(todayStart, offset))
        if (key in activeDayKeys) {
            streak++
            offset++
        } else {
            break
        }
    }
    return maxOf(streak, profileStreakDays.coerceAtLeast(0L))
}

@Composable
fun DailyStreakWidget(
    profile: UserProfileDoc?,
    diagnosticSessions: List<DiagnosticSessionDoc>,
    guidedSessions: List<GuidedSessionDoc>,
    strings: AppStrings,
    onStartActivity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nowMillis = System.currentTimeMillis()
    val todayMillis = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val diagnosticTodayCount = diagnosticSessions.count {
        it.createdAt?.toDate()?.time?.let { t -> t >= todayMillis } == true
    }
    val guidedTodayCount = guidedSessions.count {
        it.createdAt?.toDate()?.time?.let { t -> t >= todayMillis } == true
    }

    val totalActivitiesToday = diagnosticTodayCount + guidedTodayCount
    val dailyGoalMinutes = (profile?.dailyGoalMinutes ?: 10L).coerceAtLeast(5L)
    val estimatedMinutesToday = totalActivitiesToday * 5L
    val goalReached = estimatedMinutesToday >= dailyGoalMinutes

    val streakCount = computeActivityStreakDays(
        diagnosticSessions = diagnosticSessions,
        guidedSessions = guidedSessions,
        profileStreakDays = profile?.streakDays ?: 0L,
        nowMillis = nowMillis,
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_streak_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f),
                            MaterialTheme.colorScheme.surface,
                        )
                    )
                )
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (strings.language == AppLanguage.ARABIC) "سلسلة النشاط اليومي" else "Daily Activity Streak",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (strings.language == AppLanguage.ARABIC)
                                    "$streakCount أيام متتالية من التعلم"
                                else
                                    "$streakCount day learning streak",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (goalReached) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = if (goalReached)
                                (if (strings.language == AppLanguage.ARABIC) "تم إنجاز الهدف ✅" else "Goal Met 🎉")
                            else
                                (if (strings.language == AppLanguage.ARABIC) "مطلوب نشاط 🎯" else "Goal Pending"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (goalReached) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }

                // Progress towards daily goal
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val unit = if (strings.language == AppLanguage.ARABIC) "دقيقة" else "mins"
                        Text(
                            text = if (strings.language == AppLanguage.ARABIC)
                                "الهدف اليومي: $dailyGoalMinutes $unit"
                            else
                                "Daily Goal: $dailyGoalMinutes $unit",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${estimatedMinutesToday.coerceAtMost(dailyGoalMinutes)} / $dailyGoalMinutes $unit",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    val progress = (estimatedMinutesToday.toFloat() / dailyGoalMinutes.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }

                // Prompt banner if goal not reached
                AnimatedVisibility(visible = !goalReached) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = if (strings.language == AppLanguage.ARABIC)
                                        "أكمل جلسة اليوم للحفاظ على اشتعال السلسلة!"
                                    else
                                        "Complete today's session to keep your streak burning!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = onStartActivity,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = MaterialTheme.shapes.small,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("daily_streak_cta_button"),
                            ) {
                                Text(
                                    text = if (strings.language == AppLanguage.ARABIC) "ابدأ الآن" else "Start",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
