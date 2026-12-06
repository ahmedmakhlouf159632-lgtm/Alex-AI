package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.domain.KnowledgeTaxonomy
import com.example.i18n.AppStrings
import com.example.ui.GuidedDraftState
import com.example.ui.SolverStepPhase
import com.example.util.ImageProcessor
import com.example.util.ProcessedSolutionImage

enum class GuidedSolverInputTab(val index: Int) {
    TEXT(0),
    CAMERA(1);

    companion object {
        fun fromIndex(index: Int): GuidedSolverInputTab =
            entries.firstOrNull { it.index == index } ?: TEXT
    }
}

private val QUICK_SOLVER_SYMBOLS = listOf(
    "x²", "√", "π", "÷", "×", "±", "≤", "≥", "∫", "→", "∀", "∃", "∧", "∨", "=",
)

/**
 * Adaptive GuidedProblemSolver component combining:
 * 1) A dynamic step-by-step navigation rail highlighting the active problem-solving phase
 *    (vertical side rail on medium/expanded screens, compact top phase rail on small screens).
 * 2) A tabbed input interface switching smoothly between Text/Math entry and Camera/Scan capture.
 * 3) Either an active phase content slot or a live phase spotlight preview card.
 */
@Composable
fun GuidedProblemSolver(
    strings: AppStrings,
    draft: GuidedDraftState,
    selectedTab: GuidedSolverInputTab,
    onSelectTab: (GuidedSolverInputTab) -> Unit,
    activePhase: SolverStepPhase,
    onSelectPhase: (SolverStepPhase) -> Unit,
    completedPhases: Set<SolverStepPhase> = emptySet(),
    userActionRequired: Boolean = false,
    isProcessing: Boolean = false,
    showSubjectSelector: Boolean = true,
    onSelectSubject: (String) -> Unit = {},
    onQuestionChange: (String) -> Unit = {},
    onInsertMathSymbol: (String) -> Unit = {},
    onVoiceExplainClick: () -> Unit = {},
    onCameraCaptureClick: () -> Unit = {},
    onPickPhotosClick: () -> Unit = {},
    onPickPdfClick: () -> Unit = {},
    onRotateAttachment: (Int, ProcessedSolutionImage) -> Unit = { _, _ -> },
    onRemoveAttachment: (Int) -> Unit = {},
    primaryActionLabel: String = strings.modeAButton,
    onPrimaryActionClick: (() -> Unit)? = null,
    headerBannerContent: (@Composable () -> Unit)? = null,
    phaseStageContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("guided_problem_solver"),
    ) {
        val useVerticalRail = maxWidth >= 600.dp

        if (useVerticalRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                ProblemSolvingNavigationRail(
                    strings = strings,
                    activePhase = activePhase,
                    completedPhases = completedPhases,
                    userActionRequired = userActionRequired,
                    isVertical = true,
                    onSelectPhase = onSelectPhase,
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    GuidedSolverMainColumn(
                        strings = strings,
                        draft = draft,
                        selectedTab = selectedTab,
                        onSelectTab = onSelectTab,
                        activePhase = activePhase,
                        userActionRequired = userActionRequired,
                        isProcessing = isProcessing,
                        showSubjectSelector = showSubjectSelector,
                        onSelectSubject = onSelectSubject,
                        onQuestionChange = onQuestionChange,
                        onInsertMathSymbol = onInsertMathSymbol,
                        onVoiceExplainClick = onVoiceExplainClick,
                        onCameraCaptureClick = onCameraCaptureClick,
                        onPickPhotosClick = onPickPhotosClick,
                        onPickPdfClick = onPickPdfClick,
                        onRotateAttachment = onRotateAttachment,
                        onRemoveAttachment = onRemoveAttachment,
                        primaryActionLabel = primaryActionLabel,
                        onPrimaryActionClick = onPrimaryActionClick,
                        headerBannerContent = headerBannerContent,
                        phaseStageContent = phaseStageContent,
                    )
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                ProblemSolvingNavigationRail(
                    strings = strings,
                    activePhase = activePhase,
                    completedPhases = completedPhases,
                    userActionRequired = userActionRequired,
                    isVertical = false,
                    onSelectPhase = onSelectPhase,
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    GuidedSolverMainColumn(
                        strings = strings,
                        draft = draft,
                        selectedTab = selectedTab,
                        onSelectTab = onSelectTab,
                        activePhase = activePhase,
                        userActionRequired = userActionRequired,
                        isProcessing = isProcessing,
                        showSubjectSelector = showSubjectSelector,
                        onSelectSubject = onSelectSubject,
                        onQuestionChange = onQuestionChange,
                        onInsertMathSymbol = onInsertMathSymbol,
                        onVoiceExplainClick = onVoiceExplainClick,
                        onCameraCaptureClick = onCameraCaptureClick,
                        onPickPhotosClick = onPickPhotosClick,
                        onPickPdfClick = onPickPdfClick,
                        onRotateAttachment = onRotateAttachment,
                        onRemoveAttachment = onRemoveAttachment,
                        primaryActionLabel = primaryActionLabel,
                        onPrimaryActionClick = onPrimaryActionClick,
                        headerBannerContent = headerBannerContent,
                        phaseStageContent = phaseStageContent,
                    )
                }
            }
        }
    }
}

@Composable
private fun GuidedSolverMainColumn(
    strings: AppStrings,
    draft: GuidedDraftState,
    selectedTab: GuidedSolverInputTab,
    onSelectTab: (GuidedSolverInputTab) -> Unit,
    activePhase: SolverStepPhase,
    userActionRequired: Boolean,
    isProcessing: Boolean,
    showSubjectSelector: Boolean,
    onSelectSubject: (String) -> Unit,
    onQuestionChange: (String) -> Unit,
    onInsertMathSymbol: (String) -> Unit,
    onVoiceExplainClick: () -> Unit,
    onCameraCaptureClick: () -> Unit,
    onPickPhotosClick: () -> Unit,
    onPickPdfClick: () -> Unit,
    onRotateAttachment: (Int, ProcessedSolutionImage) -> Unit,
    onRemoveAttachment: (Int) -> Unit,
    primaryActionLabel: String,
    onPrimaryActionClick: (() -> Unit)?,
    headerBannerContent: (@Composable () -> Unit)?,
    phaseStageContent: (@Composable () -> Unit)?,
) {
    Column(
        modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        headerBannerContent?.invoke()

        if (showSubjectSelector) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.subjectLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KnowledgeTaxonomy.subjects.forEach { subj ->
                        FilterChip(
                            selected = draft.selectedSubject == subj.id,
                            onClick = { onSelectSubject(subj.id) },
                            label = { Text(subj.label(strings.language)) },
                            enabled = !isProcessing,
                            modifier = Modifier.testTag("guided_subject_chip_${subj.id}"),
                        )
                    }
                }
            }
        }

        GuidedInputTabPanel(
            strings = strings,
            draft = draft,
            selectedTab = selectedTab,
            onSelectTab = onSelectTab,
            isProcessing = isProcessing,
            onQuestionChange = onQuestionChange,
            onInsertMathSymbol = onInsertMathSymbol,
            onVoiceExplainClick = onVoiceExplainClick,
            onCameraCaptureClick = onCameraCaptureClick,
            onPickPhotosClick = onPickPhotosClick,
            onPickPdfClick = onPickPdfClick,
            onRotateAttachment = onRotateAttachment,
            onRemoveAttachment = onRemoveAttachment,
        )

        if (phaseStageContent != null) {
            phaseStageContent()
        } else {
            SolverPhaseSpotlightCard(
                strings = strings,
                activePhase = activePhase,
                userActionRequired = userActionRequired,
                onSelectPhase = onSelectPhaseStub@{ },
            )
        }

        if (onPrimaryActionClick != null) {
            Button(
                onClick = onPrimaryActionClick,
                enabled = !isProcessing && !draft.attachmentsProcessing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("guided_submit_button"),
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = primaryActionLabel,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
    }
}

/**
 * Dynamic step-by-step navigation rail highlighting the current problem-solving phase.
 * Renders as a vertical rail with track connectors on wide screens, and a compact
 * scrollable rail with progress meter on phone screens.
 */
@Composable
fun ProblemSolvingNavigationRail(
    strings: AppStrings,
    activePhase: SolverStepPhase,
    completedPhases: Set<SolverStepPhase> = emptySet(),
    userActionRequired: Boolean = false,
    isVertical: Boolean = false,
    onSelectPhase: (SolverStepPhase) -> Unit,
    modifier: Modifier = Modifier,
) {
    val phases = SolverStepPhase.entries
    val progress by animateFloatAsState(
        targetValue = (activePhase.index + 1) / phases.size.toFloat(),
        animationSpec = tween(durationMillis = 260),
        label = "solver_rail_progress",
    )

    if (isVertical) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = modifier
                .width(232.dp)
                .fillMaxHeight()
                .testTag("solver_navigation_rail"),
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (strings.language.code == "ar") "مراحل الحل" else "Solving Path",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "${activePhase.index + 1} / ${phases.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    phases.forEachIndexed { idx, phase ->
                        val isSelected = phase == activePhase
                        val isDone = phase in completedPhases && !isSelected
                        val showPausedCue = isSelected && userActionRequired

                        VerticalRailPhaseItem(
                            phase = phase,
                            label = phaseShortLabel(strings, phase),
                            subtitle = phaseSubtitle(strings, phase),
                            icon = phaseIcon(phase),
                            isSelected = isSelected,
                            isDone = isDone,
                            showPausedCue = showPausedCue,
                            hasConnectorBelow = idx < phases.lastIndex,
                            onClick = { onSelectPhase(phase) },
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }
    } else {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = modifier
                .fillMaxWidth()
                .testTag("solver_navigation_rail"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    phases.forEachIndexed { idx, phase ->
                        val isSelected = phase == activePhase
                        val isDone = phase in completedPhases && !isSelected
                        val showPausedCue = isSelected && userActionRequired

                        HorizontalRailPhasePill(
                            phase = phase,
                            label = phaseShortLabel(strings, phase),
                            icon = phaseIcon(phase),
                            isSelected = isSelected,
                            isDone = isDone,
                            showPausedCue = showPausedCue,
                            onClick = { onSelectPhase(phase) },
                        )

                        if (idx < phases.lastIndex) {
                            val connectorColor by animateColorAsState(
                                targetValue = if (idx < activePhase.index || phase in completedPhases) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                label = "rail_connector_$idx",
                            )
                            Box(
                                modifier = Modifier
                                    .width(14.dp)
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(connectorColor),
                            )
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun HorizontalRailPhasePill(
    phase: SolverStepPhase,
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    isDone: Boolean,
    showPausedCue: Boolean,
    onClick: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            isSelected && showPausedCue -> MaterialTheme.colorScheme.tertiaryContainer
            isSelected -> MaterialTheme.colorScheme.primary
            isDone -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        },
        animationSpec = tween(220),
        label = "rail_pill_bg_${phase.index}",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            isSelected && showPausedCue -> MaterialTheme.colorScheme.onTertiaryContainer
            isSelected -> MaterialTheme.colorScheme.onPrimary
            isDone -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(220),
        label = "rail_pill_fg_${phase.index}",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isSelected && showPausedCue -> MaterialTheme.colorScheme.tertiary
            isSelected -> MaterialTheme.colorScheme.primary
            isDone -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(220),
        label = "rail_pill_border_${phase.index}",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 1.5.dp else 1.dp,
        label = "rail_pill_width_${phase.index}",
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(borderWidth, borderColor),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .semantics { selected = isSelected }
            .testTag("solver_rail_phase_${phase.index}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when {
                showPausedCue -> Icon(
                    imageVector = Icons.Rounded.PauseCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(17.dp),
                )
                isDone -> Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(17.dp),
                )
                else -> Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(17.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VerticalRailPhaseItem(
    phase: SolverStepPhase,
    label: String,
    subtitle: String,
    icon: ImageVector,
    isSelected: Boolean,
    isDone: Boolean,
    showPausedCue: Boolean,
    hasConnectorBelow: Boolean,
    onClick: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            isSelected && showPausedCue -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
            isDone -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
            else -> MaterialTheme.colorScheme.surface
        },
        label = "v_rail_bg_${phase.index}",
    )
    val accentColor = when {
        isSelected && showPausedCue -> MaterialTheme.colorScheme.tertiary
        isSelected -> MaterialTheme.colorScheme.primary
        isDone -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.outline
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = bgColor,
            border = BorderStroke(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) accentColor else MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
                .semantics { selected = isSelected }
                .testTag("solver_rail_phase_${phase.index}"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) accentColor else accentColor.copy(alpha = 0.14f),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = when {
                            showPausedCue -> Icons.Rounded.PauseCircle
                            isDone -> Icons.Rounded.CheckCircle
                            else -> icon
                        },
                        contentDescription = null,
                        tint = if (isSelected) Color.White else accentColor,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (hasConnectorBelow) {
            Box(
                modifier = Modifier
                    .padding(start = 24.dp, top = 3.dp, bottom = 3.dp)
                    .width(2.dp)
                    .height(10.dp)
                    .background(accentColor.copy(alpha = 0.45f)),
            )
        }
    }
}

/**
 * Reusable Tabbed Interface for Text/Equation entry and Camera/Scan capture,
 * with persistent attachment previews visible across both tabs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuidedInputTabPanel(
    strings: AppStrings,
    draft: GuidedDraftState,
    selectedTab: GuidedSolverInputTab,
    onSelectTab: (GuidedSolverInputTab) -> Unit,
    isProcessing: Boolean = false,
    onQuestionChange: (String) -> Unit,
    onInsertMathSymbol: (String) -> Unit,
    onVoiceExplainClick: () -> Unit,
    onCameraCaptureClick: () -> Unit,
    onPickPhotosClick: () -> Unit,
    onPickPdfClick: () -> Unit,
    onRotateAttachment: (Int, ProcessedSolutionImage) -> Unit,
    onRemoveAttachment: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                PrimaryTabRow(
                    selectedTabIndex = selectedTab.index,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                ) {
                    Tab(
                        selected = selectedTab == GuidedSolverInputTab.TEXT,
                        onClick = { onSelectTab(GuidedSolverInputTab.TEXT) },
                        text = { Text(strings.guidedTabText, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        icon = {
                            Icon(
                                Icons.Rounded.EditNote,
                                contentDescription = strings.guidedTabText,
                            )
                        },
                        modifier = Modifier.testTag("guided_input_tab_text"),
                    )
                    Tab(
                        selected = selectedTab == GuidedSolverInputTab.CAMERA,
                        onClick = { onSelectTab(GuidedSolverInputTab.CAMERA) },
                        text = { Text(strings.guidedTabCamera, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (draft.attachments.isNotEmpty()) {
                                        Badge {
                                            Text("${draft.attachments.size}")
                                        }
                                    }
                                },
                            ) {
                                Icon(
                                    Icons.Rounded.CameraAlt,
                                    contentDescription = strings.guidedTabCamera,
                                )
                            }
                        },
                        modifier = Modifier.testTag("guided_input_tab_camera"),
                    )
                }

                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "guided_input_tab_content",
                ) { tab ->
                    when (tab) {
                        GuidedSolverInputTab.TEXT -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedTextField(
                                    value = draft.questionText,
                                    onValueChange = onQuestionChange,
                                    label = { Text(strings.guidedQuestionLabel) },
                                    placeholder = { Text(strings.guidedQuestionPlaceholder) },
                                    minLines = 5,
                                    maxLines = 9,
                                    enabled = !isProcessing,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("guided_question_input"),
                                )

                                Text(
                                    text = strings.mathSymbolsLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        QUICK_SOLVER_SYMBOLS.forEach { symbol ->
                                            AssistChip(
                                                onClick = { onInsertMathSymbol(symbol) },
                                                label = { Text(symbol) },
                                                enabled = !isProcessing,
                                            )
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = onVoiceExplainClick,
                                    enabled = !isProcessing,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("guided_voice_button"),
                                ) {
                                    Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.voiceExplainButton, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }

                        GuidedSolverInputTab.CAMERA -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CameraAlt,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp),
                                        )
                                        Text(
                                            text = strings.guidedCameraEmptyHint,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }

                                Button(
                                    onClick = onCameraCaptureClick,
                                    enabled = !isProcessing && !draft.attachmentsProcessing && draft.attachments.size < 5,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                        .testTag("guided_camera_button"),
                                ) {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(strings.takePhoto, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = onPickPhotosClick,
                                        enabled = !isProcessing && !draft.attachmentsProcessing && draft.attachments.size < 5,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("guided_pick_photos_button"),
                                    ) {
                                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.pickMultiplePhotos, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }

                                    OutlinedButton(
                                        onClick = onPickPdfClick,
                                        enabled = !isProcessing && !draft.attachmentsProcessing && draft.attachments.size < 5,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("guided_pick_pdf_button"),
                                    ) {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.pickPdfDocument, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (draft.attachmentsProcessing) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (draft.attachments.isNotEmpty()) {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "${draft.attachments.size} ${strings.attachmentsCountBadge} (max 5)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        draft.attachments.forEachIndexed { index, item ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.width(210.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "${item.sourceLabel} • ${item.compressedBytesCount / 1024} KB",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Image(
                                        bitmap = item.bitmap.asImageBitmap(),
                                        contentDescription = item.sourceLabel,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(132.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Fit,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        TextButton(
                                            onClick = {
                                                onRotateAttachment(index, ImageProcessor.rotateBitmap(item, 90))
                                            },
                                            enabled = !isProcessing,
                                            modifier = Modifier.testTag("guided_rotate_attachment_$index"),
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.RotateRight,
                                                contentDescription = strings.rotateImage,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.rotateImage)
                                        }
                                        TextButton(
                                            onClick = { onRemoveAttachment(index) },
                                            enabled = !isProcessing,
                                            modifier = Modifier.testTag("guided_remove_attachment_$index"),
                                        ) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = strings.removeImage,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.removeImage)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SolverPhaseSpotlightCard(
    strings: AppStrings,
    activePhase: SolverStepPhase,
    userActionRequired: Boolean,
    onSelectPhase: (SolverStepPhase) -> Unit,
) {
    val isArabic = strings.language.code == "ar"
    val (title, description) = when (activePhase) {
        SolverStepPhase.UNDERSTAND -> strings.guidedStep1Title to if (isArabic) {
            "نستخرج المعطيات والمطلوب ونشرح السؤال بلغة بسيطة قبل أي حسابات."
        } else {
            "Breaks down what is given, what is required, and which concepts connect before solving."
        }
        SolverStepPhase.APPROACH -> strings.guidedStep2Title to if (isArabic) {
            "نحدد القاعدة أو الإستراتيجية الأنسب ونوضح لماذا تنجح مع هذا النوع من المسائل."
        } else {
            "Selects the right formula, theorem, or logical strategy and explains why it fits."
        }
        SolverStepPhase.SOLVE -> strings.guidedStep3Title to if (isArabic) {
            "يتوقف المعلم عند كل خطوة أساسية لتختار أو تكتب العملية التالية وتبني الحل بنفسك."
        } else {
            "Pauses at key decision points so you enter or choose the next operation instead of reading a spoiler."
        }
        SolverStepPhase.VERIFY -> strings.guidedStep4Title to if (isArabic) {
            "تتحقق من فهمك بكلماتك وتثبت الفكرة في دفتر القوانين وخريطة المهارات."
        } else {
            "Confirms genuine understanding in your own words and saves the key rule to your Formula Notebook."
        }
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guided_phase_preview_card"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.36f),
                        ),
                    ),
                )
                .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                ) {
                    Icon(
                        imageVector = phaseIcon(activePhase),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (userActionRequired && activePhase == SolverStepPhase.SOLVE) {
                        Text(
                            text = strings.guidedAiPausedBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
        }
    }
}

private fun phaseIcon(phase: SolverStepPhase): ImageVector = when (phase) {
    SolverStepPhase.UNDERSTAND -> Icons.Rounded.Lightbulb
    SolverStepPhase.APPROACH -> Icons.Rounded.Explore
    SolverStepPhase.SOLVE -> Icons.Rounded.AutoAwesome
    SolverStepPhase.VERIFY -> Icons.Rounded.Verified
}

private fun phaseShortLabel(strings: AppStrings, phase: SolverStepPhase): String = when (phase) {
    SolverStepPhase.UNDERSTAND -> strings.guidedStepLabelShort1
    SolverStepPhase.APPROACH -> strings.guidedStepLabelShort2
    SolverStepPhase.SOLVE -> strings.guidedStepLabelShort3
    SolverStepPhase.VERIFY -> strings.guidedStepLabelShort4
}

private fun phaseSubtitle(strings: AppStrings, phase: SolverStepPhase): String {
    val isAr = strings.language.code == "ar"
    return when (phase) {
        SolverStepPhase.UNDERSTAND -> if (isAr) "المعطيات والمطلوب" else "Givens & goal"
        SolverStepPhase.APPROACH -> if (isAr) "القاعدة والإستراتيجية" else "Strategy & rule"
        SolverStepPhase.SOLVE -> if (isAr) "حل تفاعلي خطوة بخطوة" else "Co-solve steps"
        SolverStepPhase.VERIFY -> if (isAr) "التحقق من الفهم" else "Verify mastery"
    }
}
