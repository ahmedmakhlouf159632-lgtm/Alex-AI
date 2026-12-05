package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GuidedSessionDoc
import com.example.i18n.AppStrings
import com.example.ui.GuidedSessionInteractionState
import com.example.ui.SolverStep
import com.example.ui.SolverStepPhase
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LtrMathBlock
import com.example.ui.components.ProblemSolvingNavigationRail

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GuidedSolverSessionScreen(
    strings: AppStrings,
    session: GuidedSessionDoc?,
    solverStep: SolverStep,
    interaction: GuidedSessionInteractionState,
    loadError: String? = null,
    onBack: () -> Unit,
    onSelectPhase: (GuidedSessionDoc?, SolverStepPhase) -> Unit,
    onPreviousStep: (GuidedSessionDoc?) -> Unit,
    onNextStep: (GuidedSessionDoc?) -> Unit,
    onStepInputChange: (String) -> Unit,
    onSubmitStep: (GuidedSessionDoc, String?) -> Unit,
    onReflectionChange: (String) -> Unit,
    onVerifyUnderstanding: (GuidedSessionDoc) -> Unit,
    onSaveToNotebook: (GuidedSessionDoc) -> Unit,
    onDismissError: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val activeStepIndex = solverStep.phase.index
    var showAllStepsOverview by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(strings.guidedSessionTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("guided_session_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backLabel)
                }
            },
            actions = {
                TextButton(
                    onClick = { showAllStepsOverview = !showAllStepsOverview },
                    modifier = Modifier.testTag("guided_toggle_overview_button"),
                ) {
                    Icon(
                        imageVector = if (showAllStepsOverview) Icons.Rounded.ViewCarousel else Icons.Rounded.ViewAgenda,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (showAllStepsOverview) strings.guidedFocusStepModeLabel else strings.guidedViewAllStepsLabel)
                }
            },
            windowInsets = WindowInsets(0),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (session == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (!loadError.isNullOrBlank()) {
                    Column(
                        modifier = Modifier.widthIn(max = 480.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ErrorBanner(
                            title = strings.genericErrorTitle,
                            message = loadError,
                        )
                        OutlinedButton(onClick = onBack) {
                            Text(strings.backLabel)
                        }
                    }
                } else {
                    CircularProgressIndicator()
                }
            }
            return@Column
        }

        val isCompleted = session.guidedStatus == "completed" && session.finalUnderstandingPassed
        val isUnderstandingDone = session.finalUnderstandingPassed || interaction.finalEvaluation?.understood == true
        val step4Unlocked = isUnderstandingDone || interaction.readyForFinalCheck || session.completedStepsLog.isNotEmpty()

        val completedPhases = buildSet {
            add(SolverStepPhase.UNDERSTAND)
            if (activeStepIndex >= 1 || session.completedStepsLog.isNotEmpty() || isCompleted) {
                add(SolverStepPhase.APPROACH)
            }
            if (session.completedStepsLog.isNotEmpty() || isCompleted) {
                add(SolverStepPhase.SOLVE)
            }
            if (isUnderstandingDone) {
                add(SolverStepPhase.VERIFY)
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val useVerticalRail = !showAllStepsOverview && maxWidth >= 600.dp

            val stageContent: @Composable (Modifier) -> Unit = { stageMod ->
                Box(
                    modifier = stageMod,
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                // Header Chips: Subject + Relevant Concept + Status
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = session.detectedSubject.ifBlank { session.subject },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                    if (session.relevantConcept.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Text(
                                text = session.relevantConcept,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                    val difficultyText = when (session.difficultyLevel) {
                        "foundational" -> strings.difficultyFoundational
                        "advanced" -> strings.difficultyAdvanced
                        else -> strings.difficultyIntermediate
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    ) {
                        Text(
                            text = "${strings.difficultyLabel}: $difficultyText",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isCompleted) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ) {
                        Text(
                            text = if (isCompleted) strings.guidedStatusCompleted else strings.guidedStatusActive,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                if (session.needsClarification && session.clarificationRequest.isNotBlank()) {
                    ErrorBanner(
                        title = strings.statusNeedsClarification,
                        message = session.clarificationRequest,
                    )
                }

                if (session.originalQuestion.isNotBlank()) {
                    LtrMathBlock(expression = session.originalQuestion)
                }

                // Live SolverStep Pause / Processing Banner
                if (solverStep.userActionRequired && solverStep.isAiPaused) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("solver_step_paused_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PauseCircle,
                                contentDescription = strings.guidedAiPausedBadge,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = strings.guidedAiPausedBadge,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                Text(
                                    text = strings.guidedAiPausedExplain,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                    }
                } else if (solverStep.isProcessing) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("solver_step_processing_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HourglassTop,
                                contentDescription = strings.guidedAiEvaluatingBadge,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = strings.guidedAiEvaluatingBadge,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                if (showAllStepsOverview) {
                    Step1UnderstandCard(strings = strings, session = session)
                    Step2ApproachCard(strings = strings, session = session)
                    Step3SolveCard(
                        strings = strings,
                        session = session,
                        solverStep = solverStep,
                        interaction = interaction,
                        isCompleted = isCompleted,
                        step4Unlocked = step4Unlocked,
                        onStepInputChange = onStepInputChange,
                        onSubmitStep = onSubmitStep,
                        onDismissError = onDismissError,
                        onAdvanceToVerify = {
                            showAllStepsOverview = false
                            onSelectPhase(session, SolverStepPhase.VERIFY)
                        },
                    )
                    Step4VerifyCard(
                        strings = strings,
                        session = session,
                        interaction = interaction,
                        isUnderstandingDone = isUnderstandingDone,
                        step4Unlocked = step4Unlocked,
                        onReflectionChange = onReflectionChange,
                        onVerifyUnderstanding = onVerifyUnderstanding,
                        onSaveToNotebook = onSaveToNotebook,
                    )
                } else {
                    AnimatedContent(
                        targetState = activeStepIndex,
                        transitionSpec = {
                            if (targetState > initialState) {
                                (slideInHorizontally { it / 4 } + fadeIn()) togetherWith
                                    (slideOutHorizontally { -it / 4 } + fadeOut())
                            } else {
                                (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith
                                    (slideOutHorizontally { it / 4 } + fadeOut())
                            }
                        },
                        label = "guided_step_stage",
                    ) { step ->
                        when (step) {
                            0 -> Step1UnderstandCard(strings = strings, session = session)
                            1 -> Step2ApproachCard(strings = strings, session = session)
                            2 -> Step3SolveCard(
                                strings = strings,
                                session = session,
                                solverStep = solverStep,
                                interaction = interaction,
                                isCompleted = isCompleted,
                                step4Unlocked = step4Unlocked,
                                onStepInputChange = onStepInputChange,
                                onSubmitStep = onSubmitStep,
                                onDismissError = onDismissError,
                                onAdvanceToVerify = { onSelectPhase(session, SolverStepPhase.VERIFY) },
                            )
                            else -> Step4VerifyCard(
                                strings = strings,
                                session = session,
                                interaction = interaction,
                                isUnderstandingDone = isUnderstandingDone,
                                step4Unlocked = step4Unlocked,
                                onReflectionChange = onReflectionChange,
                                onVerifyUnderstanding = onVerifyUnderstanding,
                                onSaveToNotebook = onSaveToNotebook,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }

            if (useVerticalRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    ProblemSolvingNavigationRail(
                        strings = strings,
                        activePhase = solverStep.phase,
                        completedPhases = completedPhases,
                        userActionRequired = solverStep.userActionRequired && solverStep.isAiPaused,
                        isVertical = true,
                        onSelectPhase = { phase -> onSelectPhase(session, phase) },
                    )
                    stageContent(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (!showAllStepsOverview) {
                        ProblemSolvingNavigationRail(
                            strings = strings,
                            activePhase = solverStep.phase,
                            completedPhases = completedPhases,
                            userActionRequired = solverStep.userActionRequired && solverStep.isAiPaused,
                            isVertical = false,
                            onSelectPhase = { phase -> onSelectPhase(session, phase) },
                        )
                    }
                    stageContent(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                }
            }
        }

        // Bottom Interactive Step Navigation Bar (Previous / Step X of 4 / Next)
        if (!showAllStepsOverview) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { onPreviousStep(session) },
                        enabled = activeStepIndex > 0,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("guided_nav_prev_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.guidedPrevStepButton, maxLines = 1)
                    }

                    Text(
                        text = "${activeStepIndex + 1} / 4",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Button(
                        onClick = { onNextStep(session) },
                        enabled = activeStepIndex < 3,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("guided_nav_next_button"),
                    ) {
                        Text(strings.guidedNextStepButton, maxLines = 1)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        // Bottom Interactive Step Navigation Bar closed above
    }
}

@Composable
private fun Step1UnderstandCard(
    strings: AppStrings,
    session: GuidedSessionDoc,
) {
    GuidedPhaseCard(
        title = strings.guidedStep1Title,
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        accentColor = MaterialTheme.colorScheme.primary,
    ) {
        if (session.understandExplanation.isNotBlank()) {
            Text(
                text = session.understandExplanation,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (session.givenInfo.isNotBlank()) {
            LabelValueBlock(
                label = strings.guidedGivenLabel,
                value = session.givenInfo,
            )
        }
        if (session.whatIsAsked.isNotBlank()) {
            LabelValueBlock(
                label = strings.guidedRequiredLabel,
                value = session.whatIsAsked,
            )
        }
        if (session.relevantConcept.isNotBlank()) {
            LabelValueBlock(
                label = strings.guidedConceptLabel,
                value = session.relevantConcept,
            )
        }
    }
}

@Composable
private fun Step2ApproachCard(
    strings: AppStrings,
    session: GuidedSessionDoc,
) {
    GuidedPhaseCard(
        title = strings.guidedStep2Title,
        containerColor = MaterialTheme.colorScheme.surface,
        accentColor = MaterialTheme.colorScheme.secondary,
    ) {
        if (session.approachName.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    text = session.approachName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        if (session.approachWhy.isNotBlank()) {
            LabelValueBlock(
                label = strings.guidedWhyApproachLabel,
                value = session.approachWhy,
            )
        }
        if (session.foundationalPrerequisites.isNotBlank()) {
            Text(
                text = "${strings.prerequisitesLabel}: ${session.foundationalPrerequisites}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Step3SolveCard(
    strings: AppStrings,
    session: GuidedSessionDoc,
    solverStep: SolverStep,
    interaction: GuidedSessionInteractionState,
    isCompleted: Boolean,
    step4Unlocked: Boolean,
    onStepInputChange: (String) -> Unit,
    onSubmitStep: (GuidedSessionDoc, String?) -> Unit,
    onDismissError: () -> Unit,
    onAdvanceToVerify: () -> Unit,
) {
    GuidedPhaseCard(
        title = strings.guidedStep3Title,
        containerColor = MaterialTheme.colorScheme.surface,
        accentColor = MaterialTheme.colorScheme.primary,
    ) {
        if (session.firstStepPrompt.isNotBlank()) {
            Text(
                text = strings.guidedFirstStepLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            LtrMathBlock(expression = session.firstStepPrompt)
        }
        if (session.firstStepReason.isNotBlank()) {
            Text(
                text = session.firstStepReason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (session.completedStepsLog.isNotEmpty()) {
            Text(
                text = strings.guidedCompletedStepsTitle,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                session.completedStepsLog.forEachIndexed { idx, entry ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${idx + 1}. $entry",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        val latestFeedbackText = interaction.latestStepFeedback?.feedbackMessage
            ?: session.latestCoachingFeedback
        if (latestFeedbackText.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (interaction.latestStepFeedback?.stepAccepted == false) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = latestFeedbackText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        if (!interaction.error.isNullOrBlank()) {
            ErrorBanner(
                title = strings.genericErrorTitle,
                message = interaction.error,
                onDismiss = onDismissError,
            )
        }

        if (!isCompleted) {
            val activePrompt = solverStep.promptForStudent.ifBlank {
                session.nextStudentPrompt.ifBlank { strings.guidedNextStepPromptLabel }
            }
            Text(
                text = activePrompt,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )

            val choicesToShow = solverStep.suggestedChoices.ifEmpty { session.suggestedChoices }
            if (choicesToShow.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    choicesToShow.forEachIndexed { idx, choice ->
                        SuggestionChip(
                            onClick = { onSubmitStep(session, choice) },
                            enabled = !solverStep.isProcessing && !interaction.submittingStep && !interaction.verifyingUnderstanding,
                            label = { Text(choice) },
                            modifier = Modifier.testTag("guided_choice_$idx"),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = interaction.stepInput,
                onValueChange = onStepInputChange,
                placeholder = { Text(strings.guidedYourStepPlaceholder) },
                minLines = 2,
                maxLines = 4,
                enabled = !interaction.submittingStep && !interaction.verifyingUnderstanding,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guided_step_input"),
            )

            Button(
                onClick = { onSubmitStep(session, null) },
                enabled = !interaction.submittingStep && interaction.stepInput.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("guided_submit_step_button"),
            ) {
                if (interaction.submittingStep) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.guidedEvaluatingStep, maxLines = 2)
                } else {
                    Text(strings.guidedSubmitStepButton, maxLines = 2)
                }
            }

            if (step4Unlocked) {
                FilledTonalButton(
                    onClick = onAdvanceToVerify,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("guided_proceed_to_verify_button"),
                ) {
                    Text(strings.guidedStepLabelShort4, maxLines = 2)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun Step4VerifyCard(
    strings: AppStrings,
    session: GuidedSessionDoc,
    interaction: GuidedSessionInteractionState,
    isUnderstandingDone: Boolean,
    step4Unlocked: Boolean,
    onReflectionChange: (String) -> Unit,
    onVerifyUnderstanding: (GuidedSessionDoc) -> Unit,
    onSaveToNotebook: (GuidedSessionDoc) -> Unit,
) {
    GuidedPhaseCard(
        title = strings.guidedStep4Title,
        containerColor = if (step4Unlocked) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        accentColor = MaterialTheme.colorScheme.secondary,
    ) {
        if (session.understandingEvaluationPrompt.isNotBlank()) {
            Text(
                text = session.understandingEvaluationPrompt,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (!isUnderstandingDone) {
            if (!step4Unlocked) {
                Text(
                    text = if (strings.language.code == "ar") {
                        "جرّب التحقق من خطوة واحدة على الأقل في الخطوة ٣ لفتح التقييم النهائي للفهم."
                    } else {
                        "Check at least one solving step in Step 3 to complete your final understanding check."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedTextField(
                value = interaction.reflectionInput,
                onValueChange = onReflectionChange,
                placeholder = { Text(strings.guidedReflectionPlaceholder) },
                minLines = 2,
                maxLines = 4,
                enabled = step4Unlocked && !interaction.verifyingUnderstanding,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guided_reflection_input"),
            )

            interaction.finalEvaluation?.takeIf { !it.understood }?.let { eval ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Text(
                        text = eval.feedbackMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Button(
                onClick = { onVerifyUnderstanding(session) },
                enabled = step4Unlocked && !interaction.verifyingUnderstanding && interaction.reflectionInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("guided_verify_understanding_button"),
            ) {
                if (interaction.verifyingUnderstanding) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onSecondary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.guidedVerifyUnderstandingButton, maxLines = 2)
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = strings.guidedMasteryDoneBanner,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        val summary = interaction.finalEvaluation?.masterySummary
                            ?.ifBlank { session.latestCoachingFeedback }
                            ?: session.latestCoachingFeedback
                        if (summary.isNotBlank()) {
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { onSaveToNotebook(session) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("guided_save_note_button"),
            ) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.saveToNotebookLabel, maxLines = 2)
            }

            AnimatedVisibility(visible = interaction.noteSavedBanner) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = strings.savedToNotebookToast,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GuidedPhaseCard(
    title: String,
    containerColor: Color,
    accentColor: Color,
    content: @Composable () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = accentColor,
            )
            content()
        }
    }
}

@Composable
private fun LabelValueBlock(
    label: String,
    value: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
