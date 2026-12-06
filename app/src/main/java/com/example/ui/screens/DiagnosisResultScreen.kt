package com.example.ui.screens

import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DiagnosticSessionDoc
import com.example.i18n.AppStrings
import com.example.ui.SessionInteractionState
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LtrMathBlock
import com.example.ui.components.ReverseTraceTimeline
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DiagnosisResultScreen(
    strings: AppStrings,
    session: DiagnosticSessionDoc?,
    interaction: SessionInteractionState,
    loadError: String? = null,
    onBack: () -> Unit,
    onPracticeAnswerChange: (String) -> Unit,
    onPracticeReasoningChange: (String) -> Unit,
    onRevealHint: () -> Unit,
    onSubmitMicroPractice: (DiagnosticSessionDoc) -> Unit,
    onRetryWorkChange: (String) -> Unit,
    onSubmitRetry: (DiagnosticSessionDoc) -> Unit,
    onSaveToNotebook: (DiagnosticSessionDoc) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var isSpeaking by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    var ttsUnavailableNotice by remember { mutableStateOf(false) }
    val tts = remember(context) {
        val appContext = context.applicationContext ?: context
        val holder = arrayOfNulls<TextToSpeech>(1)
        val created = runCatching {
            TextToSpeech(appContext) { status ->
                mainHandler.post {
                    val ready = (status == TextToSpeech.SUCCESS)
                    ttsReady = ready
                    if (ready) {
                        runCatching {
                            holder[0]?.setOnUtteranceProgressListener(
                                object : UtteranceProgressListener() {
                                    override fun onStart(utteranceId: String?) = Unit

                                    override fun onDone(utteranceId: String?) {
                                        mainHandler.post { isSpeaking = false }
                                    }

                                    @Deprecated("Deprecated in Java")
                                    override fun onError(utteranceId: String?) {
                                        mainHandler.post { isSpeaking = false }
                                    }

                                    override fun onError(utteranceId: String?, errorCode: Int) {
                                        mainHandler.post { isSpeaking = false }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }.getOrNull()
        holder[0] = created
        created
    }

    DisposableEffect(tts) {
        onDispose {
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(strings.resultScreenTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("result_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backLabel)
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

        val confidenceLabel = when (session.confidenceLevel) {
            "high" -> strings.confidenceHigh
            "insufficient_evidence" -> strings.confidenceInsufficient
            else -> strings.confidenceModerate
        }
        val confidenceColor = when (session.confidenceLevel) {
            "high" -> MaterialTheme.colorScheme.secondaryContainer
            "insufficient_evidence" -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.tertiaryContainer
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header Chips: Subject, Topic, Difficulty, Confidence
                val difficultyText = when (session.difficultyLevel) {
                    "foundational" -> strings.difficultyFoundational
                    "advanced" -> strings.difficultyAdvanced
                    else -> strings.difficultyIntermediate
                }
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
                            text = session.subject,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                    if (session.topic.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                        ) {
                            Text(
                                text = session.topic,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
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
                        color = confidenceColor,
                    ) {
                        Text(
                            text = confidenceLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                // Clarification Banner if evidence was insufficient
                if (session.diagnosticStatus == "needs_clarification" && session.clarificationRequest.isNotBlank()) {
                    ErrorBanner(
                        title = strings.statusNeedsClarification,
                        message = session.clarificationRequest,
                    )
                }

                // SECTION 1: What You Did Correctly
                SectionCard(
                    title = strings.section1Correct,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    accentColor = MaterialTheme.colorScheme.secondary,
                ) {
                    Text(
                        text = session.whatDidCorrectly.ifBlank { session.studentAttempt },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                // SECTION 2: Turning Point & Root Cause (Reverse Diagnosis)
                SectionCard(
                    title = strings.section2TurningPoint,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                    accentColor = MaterialTheme.colorScheme.tertiary,
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = strings.foundationalRuleChip,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                text = session.foundationalRule,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    if (session.exactStudentEvidence.isNotBlank()) {
                        Text(
                            text = strings.divergenceEvidenceLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        LtrMathBlock(expression = session.exactStudentEvidence)
                    }

                    Text(
                        text = session.reverseCauseExplanation,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    if (session.downstreamEffects.isNotBlank()) {
                        Text(
                            text = "${strings.downstreamEffectsLabel}: ${session.downstreamEffects}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Visual Reverse-Trace Timeline
                ReverseTraceTimeline(
                    strings = strings,
                    lastStep = session.studentAttempt,
                    divergenceStep = session.suspectedDivergenceStep,
                    foundationalRule = session.foundationalRule,
                    practicePassed = session.practicePassed || interaction.practiceEvaluation?.passed == true,
                    retryCompleted = session.retryCompleted || interaction.retryVerification?.verified == true,
                )

                // SECTION 3: Rescue Capsule (~3 Minutes)
                SectionCard(
                    title = strings.section3RescueCapsule,
                    containerColor = MaterialTheme.colorScheme.surface,
                    accentColor = MaterialTheme.colorScheme.primary,
                ) {
                    Text(
                        text = session.rescueCapsuleExplanation,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    if (session.workedMiniExample.isNotBlank()) {
                        Text(
                            text = strings.workedExampleLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        LtrMathBlock(expression = session.workedMiniExample)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                if (isSpeaking) {
                                    runCatching { tts?.stop() }
                                    isSpeaking = false
                                    ttsUnavailableNotice = false
                                } else if (ttsReady && tts != null) {
                                    ttsUnavailableNotice = false
                                    val spokenResult = runCatching {
                                        tts.language = if (strings.language.code == "ar") Locale.forLanguageTag("ar") else Locale.US
                                        val spoken = "${session.foundationalRule}. ${session.rescueCapsuleExplanation}"
                                        tts.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "rescue_capsule")
                                    }.getOrDefault(TextToSpeech.ERROR)
                                    isSpeaking = (spokenResult == TextToSpeech.SUCCESS)
                                    if (!isSpeaking) ttsUnavailableNotice = true
                                } else {
                                    ttsUnavailableNotice = true
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("read_capsule_aloud_button"),
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSpeaking) strings.stopReadingLabel else strings.readAloudLabel,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        OutlinedButton(
                            onClick = { onSaveToNotebook(session) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_to_notebook_button"),
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.saveToNotebookLabel,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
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

                    AnimatedVisibility(visible = ttsUnavailableNotice) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Text(
                                text = if (strings.language.code == "ar") {
                                    "محرك القراءة الصوتية غير متاح على هذا الجهاز حالياً."
                                } else {
                                    "Text-to-speech voice engine is unavailable on this device right now."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                // SECTION 4: Your Next Step Now + Interactive Micro-Practice & Original Problem Retry
                SectionCard(
                    title = strings.section4NextStep,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    accentColor = MaterialTheme.colorScheme.primary,
                ) {
                    Text(
                        text = session.nextStudentAction,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                // Interactive Micro-Practice Loop
                val isPracticeComplete = session.practicePassed || interaction.practiceEvaluation?.passed == true
                if (session.microPracticeQuestion.isNotBlank() && session.diagnosticStatus != "correct_work") {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Psychology,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = strings.microPracticeTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }

                            LtrMathBlock(expression = session.microPracticeQuestion)

                            // Graduated Hints
                            if (session.practiceHint.isNotBlank()) {
                                OutlinedButton(
                                    onClick = onRevealHint,
                                    enabled = interaction.revealedHintLevel < 3 && !isPracticeComplete,
                                    modifier = Modifier.testTag("show_hint_button"),
                                ) {
                                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("${strings.showHintButton} (${interaction.revealedHintLevel}/3)")
                                }

                                AnimatedVisibility(visible = interaction.revealedHintLevel > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = "${strings.hintLevelPrefix} 1: ${session.practiceHint}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            )
                                            if (interaction.revealedHintLevel >= 2) {
                                                Text(
                                                    text = "${strings.hintLevelPrefix} 2: ${session.foundationalRule}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                )
                                            }
                                            if (interaction.revealedHintLevel >= 3 && session.workedMiniExample.isNotBlank()) {
                                                Text(
                                                    text = "${strings.hintLevelPrefix} 3: ${session.workedMiniExample}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (!isPracticeComplete) {
                                OutlinedTextField(
                                    value = interaction.practiceAnswer,
                                    onValueChange = onPracticeAnswerChange,
                                    placeholder = { Text(strings.practiceAnswerPlaceholder) },
                                    minLines = 2,
                                    enabled = !interaction.practiceEvaluating,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("practice_answer_input"),
                                )
                                OutlinedTextField(
                                    value = interaction.practiceReasoning,
                                    onValueChange = onPracticeReasoningChange,
                                    placeholder = { Text(strings.practiceReasoningPlaceholder) },
                                    minLines = 1,
                                    enabled = !interaction.practiceEvaluating,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("practice_reasoning_input"),
                                )

                                if (!interaction.practiceError.isNullOrBlank()) {
                                    ErrorBanner(title = strings.genericErrorTitle, message = interaction.practiceError)
                                }

                                Button(
                                    onClick = { onSubmitMicroPractice(session) },
                                    enabled = !interaction.practiceEvaluating && interaction.practiceAnswer.isNotBlank(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("check_understanding_button"),
                                ) {
                                    if (interaction.practiceEvaluating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp,
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(strings.evaluatingPractice)
                                    } else {
                                        Text(strings.checkUnderstandingButton)
                                    }
                                }
                            }

                            interaction.practiceEvaluation?.let { eval ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (eval.passed) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    },
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = eval.feedbackMessage,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        if (!eval.passed && eval.nextHint.isNotBlank()) {
                                            Text(
                                                text = eval.nextHint,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            )
                                        }
                                        if (eval.simplerSubSkillTip.isNotBlank()) {
                                            Text(
                                                text = eval.simplerSubSkillTip,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }

                            if (isPracticeComplete) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                        )
                                        Text(
                                            text = strings.foundationStrongerBanner,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Independent Original Problem Retry & Before/After
                val isRetryComplete = session.retryCompleted || interaction.retryVerification?.verified == true
                if (session.diagnosticStatus != "correct_work") {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = strings.originalRetryTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = strings.originalRetryPrompt,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (session.originalQuestion.isNotBlank()) {
                                LtrMathBlock(expression = session.originalQuestion)
                            }

                            if (isRetryComplete) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = strings.retryVerifiedSuccess,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                        val finalWork = session.studentRetryWork.ifBlank { interaction.retryWork }
                                        if (finalWork.isNotBlank()) {
                                            LtrMathBlock(expression = finalWork)
                                        }
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = interaction.retryWork,
                                    onValueChange = onRetryWorkChange,
                                    placeholder = { Text(strings.retryWorkPlaceholder) },
                                    minLines = 3,
                                    enabled = !interaction.retryVerifying,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("retry_work_input"),
                                )

                                if (!interaction.retryError.isNullOrBlank()) {
                                    ErrorBanner(title = strings.genericErrorTitle, message = interaction.retryError)
                                }

                                interaction.retryVerification?.let { ver ->
                                    if (!ver.verified) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.tertiaryContainer,
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(ver.feedbackMessage, style = MaterialTheme.typography.bodyMedium)
                                                if (ver.coachingNudge.isNotBlank()) {
                                                    Text(ver.coachingNudge, style = MaterialTheme.typography.bodySmall)
                                                }
                                            }
                                        }
                                    }
                                }

                                Button(
                                    onClick = { onSubmitRetry(session) },
                                    enabled = !interaction.retryVerifying && interaction.retryWork.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("submit_retry_button"),
                                ) {
                                    if (interaction.retryVerifying) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = MaterialTheme.colorScheme.onSecondary,
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Text(strings.submitRetryButton)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun SectionCard(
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
