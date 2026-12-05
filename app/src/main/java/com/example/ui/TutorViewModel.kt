package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.FirebaseAiGuidedSolverEngine
import com.example.ai.GuidedFinalEvaluation
import com.example.ai.GuidedSolverService
import com.example.ai.GuidedStepFeedback
import com.example.ai.MicroPracticeEvaluation
import com.example.ai.RetryVerificationResult
import com.example.ai.ReverseDiagnosticService
import com.example.data.DiagnosticSessionDoc
import com.example.data.FormulaNoteDoc
import com.example.data.GuidedSessionDoc
import com.example.data.SkillMasteryDoc
import com.example.data.TutorRepository
import com.example.data.UserProfileDoc
import com.example.domain.KnowledgeTaxonomy
import com.example.i18n.AppLanguage
import com.example.util.ProcessedSolutionImage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface DiagnosticFlowState {
    data object Idle : DiagnosticFlowState
    data class Loading(val stage: Int) : DiagnosticFlowState
    data class Ready(val sessionId: String) : DiagnosticFlowState
    data class Error(val message: String) : DiagnosticFlowState
}

data class WorkspaceDraftState(
    val selectedSubject: String = "Auto-detect",
    val originalQuestion: String = "",
    val studentAttempt: String = "",
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList(),
    val attachedImage: ProcessedSolutionImage? = null,
    val imageProcessing: Boolean = false,
)

data class SessionInteractionState(
    val activeSessionId: String? = null,
    val practiceAnswer: String = "",
    val practiceReasoning: String = "",
    val practiceEvaluating: Boolean = false,
    val practiceEvaluation: MicroPracticeEvaluation? = null,
    val practiceError: String? = null,
    val revealedHintLevel: Int = 0,
    val retryWork: String = "",
    val retryVerifying: Boolean = false,
    val retryVerification: RetryVerificationResult? = null,
    val retryError: String? = null,
    val noteSavedBanner: Boolean = false,
)

data class GuidedDraftState(
    val selectedSubject: String = "Auto-detect",
    val questionText: String = "",
    val attachments: List<ProcessedSolutionImage> = emptyList(),
    val attachmentsProcessing: Boolean = false,
)

data class GuidedSessionInteractionState(
    val activeSessionId: String? = null,
    val stepInput: String = "",
    val submittingStep: Boolean = false,
    val latestStepFeedback: GuidedStepFeedback? = null,
    val readyForFinalCheck: Boolean = false,
    val reflectionInput: String = "",
    val verifyingUnderstanding: Boolean = false,
    val finalEvaluation: GuidedFinalEvaluation? = null,
    val noteSavedBanner: Boolean = false,
    val error: String? = null,
)

enum class SolverStepPhase(val index: Int) {
    UNDERSTAND(0),
    APPROACH(1),
    SOLVE(2),
    VERIFY(3);

    companion object {
        fun fromIndex(index: Int): SolverStepPhase =
            entries.firstOrNull { it.index == index } ?: UNDERSTAND
    }
}

data class SolverStep(
    val sessionId: String? = null,
    val stepNumber: Int = 1,
    val phase: SolverStepPhase = SolverStepPhase.UNDERSTAND,
    val explanation: String = "",
    val promptForStudent: String = "",
    val suggestedChoices: List<String> = emptyList(),
    val userActionRequired: Boolean = false,
    val isAiPaused: Boolean = false,
    val isProcessing: Boolean = false,
    val isCompleted: Boolean = false,
    val completedStepsCount: Int = 0,
)

fun computeSolverStep(
    session: GuidedSessionDoc?,
    phase: SolverStepPhase,
    interaction: GuidedSessionInteractionState,
): SolverStep {
    if (session == null) return SolverStep(phase = phase)

    val isDone = session.guidedStatus == "completed" && session.finalUnderstandingPassed
    val isProcessing = interaction.submittingStep || interaction.verifyingUnderstanding
    val stepNum = (session.currentStepIndex.toInt()).coerceAtLeast(1)

    return when (phase) {
        SolverStepPhase.UNDERSTAND -> SolverStep(
            sessionId = session.id,
            stepNumber = 1,
            phase = phase,
            explanation = session.understandExplanation,
            promptForStudent = "",
            suggestedChoices = emptyList(),
            userActionRequired = false,
            isAiPaused = false,
            isProcessing = isProcessing,
            isCompleted = isDone,
            completedStepsCount = session.completedStepsLog.size,
        )
        SolverStepPhase.APPROACH -> SolverStep(
            sessionId = session.id,
            stepNumber = 2,
            phase = phase,
            explanation = session.approachWhy.ifBlank { session.approachName },
            promptForStudent = "",
            suggestedChoices = emptyList(),
            userActionRequired = false,
            isAiPaused = false,
            isProcessing = isProcessing,
            isCompleted = isDone,
            completedStepsCount = session.completedStepsLog.size,
        )
        SolverStepPhase.SOLVE -> {
            val activePrompt = interaction.latestStepFeedback?.nextStudentPrompt?.ifBlank { null }
                ?: session.nextStudentPrompt
            val activeChoices = interaction.latestStepFeedback?.suggestedChoices?.takeIf { it.isNotEmpty() }
                ?: session.suggestedChoices
            val awaitingDecision = !isDone && !isProcessing && !interaction.readyForFinalCheck
            SolverStep(
                sessionId = session.id,
                stepNumber = stepNum.coerceAtLeast(3),
                phase = phase,
                explanation = interaction.latestStepFeedback?.feedbackMessage
                    ?: session.latestCoachingFeedback.ifBlank { session.firstStepReason },
                promptForStudent = activePrompt,
                suggestedChoices = activeChoices,
                userActionRequired = awaitingDecision,
                isAiPaused = awaitingDecision,
                isProcessing = isProcessing,
                isCompleted = isDone || interaction.readyForFinalCheck,
                completedStepsCount = session.completedStepsLog.size,
            )
        }
        SolverStepPhase.VERIFY -> {
            val verificationDone = isDone || interaction.finalEvaluation?.understood == true
            val canVerify = verificationDone || interaction.readyForFinalCheck || session.completedStepsLog.isNotEmpty()
            val awaitingReflection = !verificationDone && canVerify && !isProcessing
            SolverStep(
                sessionId = session.id,
                stepNumber = 4,
                phase = phase,
                explanation = interaction.finalEvaluation?.feedbackMessage
                    ?: session.understandingEvaluationPrompt,
                promptForStudent = session.understandingEvaluationPrompt,
                suggestedChoices = emptyList(),
                userActionRequired = awaitingReflection,
                isAiPaused = awaitingReflection,
                isProcessing = isProcessing,
                isCompleted = verificationDone,
                completedStepsCount = session.completedStepsLog.size,
            )
        }
    }
}

class TutorViewModel(
    private val repository: TutorRepository,
    private val aiService: ReverseDiagnosticService,
    private val currentUserId: String,
    initialDisplayName: String,
    initialLanguage: AppLanguage,
    initialGoalMinutes: Int,
    private val guidedService: GuidedSolverService = FirebaseAiGuidedSolverEngine(),
) : ViewModel() {

    private companion object {
        const val TAG = "TutorViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                displayName = initialDisplayName,
                preferredLanguage = initialLanguage,
                dailyGoalMinutes = initialGoalMinutes,
            )
        }
    }

    val profileState: StateFlow<DataUiState<UserProfileDoc?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfileDoc?, DataUiState<UserProfileDoc?>> { DataUiState.Success(it) }
            .catch { err ->
                val fsErr = generateSequence(err) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && err is CancellationException) throw err
                val root = fsErr ?: err
                Log.w(TAG, "Error observing profile", root)
                emit(DataUiState.Error(root.message ?: "Failed to load profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DataUiState.Loading)

    val sessionsState: StateFlow<DataUiState<List<DiagnosticSessionDoc>>> =
        repository.observeSessions(currentUserId)
            .map<List<DiagnosticSessionDoc>, DataUiState<List<DiagnosticSessionDoc>>> { DataUiState.Success(it) }
            .catch { err ->
                val fsErr = generateSequence(err) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && err is CancellationException) throw err
                val root = fsErr ?: err
                Log.w(TAG, "Error observing sessions", root)
                emit(DataUiState.Error(root.message ?: "Failed to load diagnostic history"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DataUiState.Loading)

    val skillsState: StateFlow<DataUiState<List<SkillMasteryDoc>>> =
        repository.observeSkillMastery(currentUserId)
            .map<List<SkillMasteryDoc>, DataUiState<List<SkillMasteryDoc>>> { DataUiState.Success(it) }
            .catch { err ->
                val fsErr = generateSequence(err) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && err is CancellationException) throw err
                val root = fsErr ?: err
                Log.w(TAG, "Error observing skill mastery", root)
                emit(DataUiState.Error(root.message ?: "Failed to load Knowledge Gap Map"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DataUiState.Loading)

    val notesState: StateFlow<DataUiState<List<FormulaNoteDoc>>> =
        repository.observeFormulaNotes(currentUserId)
            .map<List<FormulaNoteDoc>, DataUiState<List<FormulaNoteDoc>>> { DataUiState.Success(it) }
            .catch { err ->
                val fsErr = generateSequence(err) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && err is CancellationException) throw err
                val root = fsErr ?: err
                Log.w(TAG, "Error observing formula notes", root)
                emit(DataUiState.Error(root.message ?: "Failed to load Formula Notebook"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DataUiState.Loading)

    val guidedSessionsState: StateFlow<DataUiState<List<GuidedSessionDoc>>> =
        repository.observeGuidedSessions(currentUserId)
            .map<List<GuidedSessionDoc>, DataUiState<List<GuidedSessionDoc>>> { DataUiState.Success(it) }
            .catch { err ->
                val fsErr = generateSequence(err) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && err is CancellationException) throw err
                val root = fsErr ?: err
                Log.w(TAG, "Error observing guided sessions", root)
                emit(DataUiState.Error(root.message ?: "Failed to load guided sessions"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DataUiState.Loading)

    private val _draft = MutableStateFlow(WorkspaceDraftState())
    val draft: StateFlow<WorkspaceDraftState> = _draft.asStateFlow()

    private val _diagnosticState = MutableStateFlow<DiagnosticFlowState>(DiagnosticFlowState.Idle)
    val diagnosticState: StateFlow<DiagnosticFlowState> = _diagnosticState.asStateFlow()

    private val _sessionUi = MutableStateFlow(SessionInteractionState())
    val sessionUi: StateFlow<SessionInteractionState> = _sessionUi.asStateFlow()

    private val _guidedDraft = MutableStateFlow(GuidedDraftState())
    val guidedDraft: StateFlow<GuidedDraftState> = _guidedDraft.asStateFlow()

    private val _guidedFlowState = MutableStateFlow<DiagnosticFlowState>(DiagnosticFlowState.Idle)
    val guidedFlowState: StateFlow<DiagnosticFlowState> = _guidedFlowState.asStateFlow()

    private val _guidedUi = MutableStateFlow(GuidedSessionInteractionState())
    val guidedUi: StateFlow<GuidedSessionInteractionState> = _guidedUi.asStateFlow()

    private val _solverStep = MutableStateFlow(SolverStep())
    val solverStep: StateFlow<SolverStep> = _solverStep.asStateFlow()

    fun selectSubject(subjectId: String) {
        _draft.value = _draft.value.copy(selectedSubject = subjectId)
    }

    fun updateOriginalQuestion(text: String) {
        _draft.value = _draft.value.copy(originalQuestion = text)
    }

    fun updateStudentAttempt(text: String) {
        val current = _draft.value
        if (text == current.studentAttempt) return
        val newUndo = (current.undoStack + current.studentAttempt).takeLast(25)
        _draft.value = current.copy(
            studentAttempt = text,
            undoStack = newUndo,
            redoStack = emptyList(),
        )
    }

    fun appendVoiceTranscript(transcript: String) {
        val clean = transcript.trim()
        if (clean.isBlank()) return
        val current = _draft.value.studentAttempt
        val combined = if (current.isBlank()) clean else "$current\n$clean"
        updateStudentAttempt(combined)
    }

    fun undoAttempt() {
        val current = _draft.value
        val previous = current.undoStack.lastOrNull() ?: return
        _draft.value = current.copy(
            studentAttempt = previous,
            undoStack = current.undoStack.dropLast(1),
            redoStack = (current.redoStack + current.studentAttempt).takeLast(25),
        )
    }

    fun redoAttempt() {
        val current = _draft.value
        val next = current.redoStack.lastOrNull() ?: return
        _draft.value = current.copy(
            studentAttempt = next,
            undoStack = (current.undoStack + current.studentAttempt).takeLast(25),
            redoStack = current.redoStack.dropLast(1),
        )
    }

    fun clearAttempt() {
        val current = _draft.value
        if (current.studentAttempt.isNotEmpty()) {
            _draft.value = current.copy(
                studentAttempt = "",
                undoStack = (current.undoStack + current.studentAttempt).takeLast(25),
                redoStack = emptyList(),
            )
        }
    }

    fun setImageProcessing(processing: Boolean) {
        _draft.value = _draft.value.copy(imageProcessing = processing)
    }

    fun setAttachedImage(image: ProcessedSolutionImage?) {
        _draft.value = _draft.value.copy(attachedImage = image, imageProcessing = false)
    }

    fun prefillForSkill(skillId: String, language: AppLanguage) {
        val node = KnowledgeTaxonomy.findNode(skillId)
        _draft.value = WorkspaceDraftState(
            selectedSubject = node.subject,
            originalQuestion = "",
            studentAttempt = "",
        )
        _diagnosticState.value = DiagnosticFlowState.Idle
    }

    fun loadSampleProblem(language: AppLanguage) {
        if (language == AppLanguage.ARABIC) {
            _draft.value = WorkspaceDraftState(
                selectedSubject = "Algebra",
                originalQuestion = "بسّط المقدار: -2(x - 5) + 3x",
                studentAttempt = "الخطوة ١: -2(x - 5) + 3x\nالخطوة ٢: -2x - 10 + 3x\nالخطوة ٣: x - 10",
            )
        } else {
            _draft.value = WorkspaceDraftState(
                selectedSubject = "Algebra",
                originalQuestion = "Simplify: -2(x - 5) + 3x",
                studentAttempt = "Step 1: -2(x - 5) + 3x\nStep 2: -2x - 10 + 3x\nStep 3: x - 10",
            )
        }
        _diagnosticState.value = DiagnosticFlowState.Idle
    }

    fun runReverseDiagnosis(language: AppLanguage, onSessionReady: (String) -> Unit) {
        val currentDraft = _draft.value
        if (currentDraft.studentAttempt.isBlank() && currentDraft.attachedImage == null) {
            _diagnosticState.value = DiagnosticFlowState.Error(
                if (language == AppLanguage.ARABIC) {
                    "يرجى كتابة خطوات محاولتك أو إرفاق صورة للحل قبل التشخيص."
                } else {
                    "Please enter your step-by-step attempt or attach a photo of your solution."
                }
            )
            return
        }

        viewModelScope.launch {
            _diagnosticState.value = DiagnosticFlowState.Loading(stage = 0)
            val aiResult = aiService.diagnoseSolution(
                language = language,
                subject = currentDraft.selectedSubject,
                originalQuestion = currentDraft.originalQuestion,
                studentAttempt = currentDraft.studentAttempt,
                solutionBitmap = currentDraft.attachedImage?.bitmap,
                onStageUpdate = { stage ->
                    _diagnosticState.value = DiagnosticFlowState.Loading(stage)
                },
            )

            aiResult.fold(
                onSuccess = { diagnosis ->
                    val saveResult = repository.saveDiagnosisSession(
                        subject = currentDraft.selectedSubject,
                        language = language,
                        originalQuestion = currentDraft.originalQuestion,
                        studentAttempt = currentDraft.studentAttempt,
                        imageAttached = currentDraft.attachedImage != null,
                        diagnosis = diagnosis,
                    )
                    saveResult.fold(
                        onSuccess = { sessionId ->
                            openSession(sessionId)
                            _diagnosticState.value = DiagnosticFlowState.Ready(sessionId)
                            onSessionReady(sessionId)
                        },
                        onFailure = { err ->
                            _diagnosticState.value = DiagnosticFlowState.Error(
                                err.localizedMessage ?: "Failed to save diagnostic session."
                            )
                        }
                    )
                },
                onFailure = { err ->
                    _diagnosticState.value = DiagnosticFlowState.Error(
                        err.localizedMessage ?: "Unable to complete reverse diagnosis. Please check connectivity and try again."
                    )
                }
            )
        }
    }

    fun dismissDiagnosticError() {
        _diagnosticState.value = DiagnosticFlowState.Idle
    }

    fun openSession(sessionId: String) {
        _diagnosticState.value = DiagnosticFlowState.Idle
        _sessionUi.value = SessionInteractionState(activeSessionId = sessionId)
    }

    fun updatePracticeAnswer(text: String) {
        _sessionUi.value = _sessionUi.value.copy(practiceAnswer = text, practiceError = null)
    }

    fun updatePracticeReasoning(text: String) {
        _sessionUi.value = _sessionUi.value.copy(practiceReasoning = text)
    }

    fun revealNextHint() {
        val current = _sessionUi.value.revealedHintLevel
        if (current < 3) {
            _sessionUi.value = _sessionUi.value.copy(revealedHintLevel = current + 1)
        }
    }

    fun submitMicroPractice(session: DiagnosticSessionDoc, language: AppLanguage) {
        val answer = _sessionUi.value.practiceAnswer.trim()
        if (answer.isBlank()) return

        val nextAttemptCount = session.practiceAttemptsCount.toInt() + 1
        viewModelScope.launch {
            _sessionUi.value = _sessionUi.value.copy(practiceEvaluating = true, practiceError = null)
            val result = aiService.evaluateMicroPractice(
                language = language,
                foundationalRule = session.foundationalRule,
                microPracticeQuestion = session.microPracticeQuestion,
                studentAnswer = answer,
                studentReasoning = _sessionUi.value.practiceReasoning,
                attemptNumber = nextAttemptCount,
            )
            result.fold(
                onSuccess = { eval ->
                    repository.recordPracticeOutcome(
                        sessionId = session.id,
                        passed = eval.passed,
                        attemptsCount = nextAttemptCount,
                        currentStatus = session.diagnosticStatus,
                    )
                    _sessionUi.value = _sessionUi.value.copy(
                        practiceEvaluating = false,
                        practiceEvaluation = eval,
                    )
                },
                onFailure = { err ->
                    _sessionUi.value = _sessionUi.value.copy(
                        practiceEvaluating = false,
                        practiceError = err.localizedMessage ?: "Could not evaluate practice answer.",
                    )
                }
            )
        }
    }

    fun updateRetryWork(text: String) {
        _sessionUi.value = _sessionUi.value.copy(retryWork = text, retryError = null)
    }

    fun submitIndependentRetry(session: DiagnosticSessionDoc, language: AppLanguage) {
        val work = _sessionUi.value.retryWork.trim()
        if (work.isBlank()) return

        viewModelScope.launch {
            _sessionUi.value = _sessionUi.value.copy(retryVerifying = true, retryError = null)
            val result = aiService.verifyIndependentRetry(
                language = language,
                originalQuestion = session.originalQuestion,
                foundationalRule = session.foundationalRule,
                revisedSolution = work,
            )
            result.fold(
                onSuccess = { verification ->
                    if (verification.verified) {
                        repository.recordRetryCompletion(
                            sessionId = session.id,
                            skillNodeId = session.skillNodeId,
                            revisedWork = work,
                            evidenceSummary = session.foundationalRule,
                        )
                    }
                    _sessionUi.value = _sessionUi.value.copy(
                        retryVerifying = false,
                        retryVerification = verification,
                    )
                },
                onFailure = { err ->
                    _sessionUi.value = _sessionUi.value.copy(
                        retryVerifying = false,
                        retryError = err.localizedMessage ?: "Unable to verify revised solution.",
                    )
                }
            )
        }
    }

    fun saveSessionToNotebook(session: DiagnosticSessionDoc) {
        viewModelScope.launch {
            val res = repository.saveFormulaNote(
                subject = session.subject,
                ruleTitle = session.foundationalRule,
                ruleSummary = session.rescueCapsuleExplanation,
                workedExample = session.workedMiniExample,
                personalNote = session.exactStudentEvidence,
            )
            if (res.isSuccess) {
                _sessionUi.value = _sessionUi.value.copy(noteSavedBanner = true)
            }
        }
    }

    fun clearNoteSavedBanner() {
        _sessionUi.value = _sessionUi.value.copy(noteSavedBanner = false)
    }

    fun addCustomNote(subject: String, title: String, summary: String, example: String, personal: String) {
        if (title.isBlank() || summary.isBlank()) return
        viewModelScope.launch {
            repository.saveFormulaNote(subject, title, summary, example, personal)
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteFormulaNote(noteId)
        }
    }

    fun syncPreferences(language: AppLanguage, dailyGoalMinutes: Int) {
        viewModelScope.launch {
            repository.updatePreferences(language, dailyGoalMinutes)
        }
    }

    fun resetLearningHistory() {
        viewModelScope.launch {
            repository.resetAllLearningData()
        }
    }

    // --- Mode A: Guided Problem Solver ---

    fun selectGuidedSubject(subjectId: String) {
        _guidedDraft.value = _guidedDraft.value.copy(selectedSubject = subjectId)
    }

    fun updateGuidedQuestion(text: String) {
        _guidedDraft.value = _guidedDraft.value.copy(questionText = text)
    }

    fun insertGuidedMathSymbol(symbol: String) {
        val current = _guidedDraft.value.questionText
        val separator = if (current.isEmpty() || current.endsWith(" ") || current.endsWith("\n")) "" else " "
        _guidedDraft.value = _guidedDraft.value.copy(questionText = "$current$separator$symbol")
    }

    fun appendGuidedVoiceTranscript(transcript: String) {
        val clean = transcript.trim()
        if (clean.isBlank()) return
        val current = _guidedDraft.value.questionText
        val combined = if (current.isBlank()) clean else "$current\n$clean"
        _guidedDraft.value = _guidedDraft.value.copy(questionText = combined)
    }

    fun setGuidedAttachmentsProcessing(processing: Boolean) {
        _guidedDraft.value = _guidedDraft.value.copy(attachmentsProcessing = processing)
    }

    fun addGuidedAttachments(items: List<ProcessedSolutionImage>) {
        if (items.isEmpty()) {
            _guidedDraft.value = _guidedDraft.value.copy(attachmentsProcessing = false)
            return
        }
        val combined = (_guidedDraft.value.attachments + items).take(5)
        _guidedDraft.value = _guidedDraft.value.copy(attachments = combined, attachmentsProcessing = false)
    }

    fun rotateGuidedAttachment(index: Int, rotated: ProcessedSolutionImage) {
        val list = _guidedDraft.value.attachments.toMutableList()
        if (index in list.indices) {
            list[index] = rotated
            _guidedDraft.value = _guidedDraft.value.copy(attachments = list)
        }
    }

    fun removeGuidedAttachment(index: Int) {
        val list = _guidedDraft.value.attachments.toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            _guidedDraft.value = _guidedDraft.value.copy(attachments = list)
        }
    }

    fun loadGuidedSampleQuestion(language: AppLanguage) {
        _guidedDraft.value = if (language == AppLanguage.ARABIC) {
            GuidedDraftState(
                selectedSubject = "Algebra",
                questionText = "حل المعادلة التالية خطوة بخطوة: 3(2x - 4) + 5 = 23",
            )
        } else {
            GuidedDraftState(
                selectedSubject = "Algebra",
                questionText = "Solve for x: 3(2x - 4) + 5 = 23",
            )
        }
        _guidedFlowState.value = DiagnosticFlowState.Idle
    }

    fun dismissGuidedError() {
        _guidedFlowState.value = DiagnosticFlowState.Idle
    }

    fun runGuidedAnalysis(language: AppLanguage, onSessionReady: (String) -> Unit) {
        val current = _guidedDraft.value
        if (current.questionText.isBlank() && current.attachments.isEmpty()) {
            _guidedFlowState.value = DiagnosticFlowState.Error(
                if (language == AppLanguage.ARABIC) {
                    "يرجى كتابة السؤال أو إرفاق صور أو ملف PDF أو تسجيل السؤال صوتياً أولاً."
                } else {
                    "Please type a question, attach photos/PDF, or dictate your question first."
                }
            )
            return
        }

        viewModelScope.launch {
            _guidedFlowState.value = DiagnosticFlowState.Loading(stage = 0)
            val bitmaps = current.attachments.map { it.bitmap }
            val summary = current.attachments.joinToString(", ") { it.sourceLabel }
            val result = guidedService.analyzeQuestion(
                language = language,
                subject = current.selectedSubject,
                questionText = current.questionText,
                attachments = bitmaps,
                onStageUpdate = { stage ->
                    _guidedFlowState.value = DiagnosticFlowState.Loading(stage)
                },
            )
            result.fold(
                onSuccess = { analysis ->
                    val saved = repository.saveGuidedSession(
                        subject = current.selectedSubject,
                        language = language,
                        originalQuestion = current.questionText,
                        attachmentsCount = current.attachments.size,
                        attachmentsSummary = summary,
                        analysis = analysis,
                    )
                    saved.fold(
                        onSuccess = { sessionId ->
                            openGuidedSession(sessionId)
                            _guidedFlowState.value = DiagnosticFlowState.Ready(sessionId)
                            onSessionReady(sessionId)
                        },
                        onFailure = { err ->
                            _guidedFlowState.value = DiagnosticFlowState.Error(
                                err.localizedMessage ?: "Failed to save guided session."
                            )
                        }
                    )
                },
                onFailure = { err ->
                    _guidedFlowState.value = DiagnosticFlowState.Error(
                        err.localizedMessage ?: "Unable to analyze this question right now."
                    )
                }
            )
        }
    }

    fun openGuidedSession(sessionId: String) {
        _guidedFlowState.value = DiagnosticFlowState.Idle
        _guidedUi.value = GuidedSessionInteractionState(activeSessionId = sessionId)
        _solverStep.value = SolverStep(
            sessionId = sessionId,
            stepNumber = 1,
            phase = SolverStepPhase.UNDERSTAND,
            userActionRequired = false,
            isAiPaused = false,
        )
    }

    fun dismissGuidedSessionError() {
        _guidedUi.value = _guidedUi.value.copy(error = null)
    }

    fun syncSolverStepWithSession(session: GuidedSessionDoc?) {
        if (session == null) return
        val current = _solverStep.value
        val targetPhase = if (current.sessionId != session.id) {
            when {
                session.finalUnderstandingPassed -> SolverStepPhase.VERIFY
                session.completedStepsLog.isNotEmpty() -> SolverStepPhase.SOLVE
                else -> SolverStepPhase.UNDERSTAND
            }
        } else {
            current.phase
        }
        _solverStep.value = computeSolverStep(
            session = session,
            phase = targetPhase,
            interaction = _guidedUi.value,
        )
    }

    fun selectSolverStepPhase(session: GuidedSessionDoc?, phase: SolverStepPhase) {
        _solverStep.value = computeSolverStep(
            session = session,
            phase = phase,
            interaction = _guidedUi.value,
        )
    }

    fun advanceSolverStep(session: GuidedSessionDoc?) {
        val nextIndex = (_solverStep.value.phase.index + 1).coerceAtMost(SolverStepPhase.VERIFY.index)
        selectSolverStepPhase(session, SolverStepPhase.fromIndex(nextIndex))
    }

    fun previousSolverStep(session: GuidedSessionDoc?) {
        val prevIndex = (_solverStep.value.phase.index - 1).coerceAtLeast(SolverStepPhase.UNDERSTAND.index)
        selectSolverStepPhase(session, SolverStepPhase.fromIndex(prevIndex))
    }

    fun updateGuidedStepInput(text: String) {
        _guidedUi.value = _guidedUi.value.copy(stepInput = text, error = null)
    }

    fun submitGuidedStep(session: GuidedSessionDoc, language: AppLanguage, submittedText: String? = null) {
        val answer = (submittedText ?: _guidedUi.value.stepInput).trim()
        if (answer.isBlank()) return

        viewModelScope.launch {
            _guidedUi.value = _guidedUi.value.copy(submittingStep = true, error = null)
            _solverStep.value = computeSolverStep(
                session = session,
                phase = SolverStepPhase.SOLVE,
                interaction = _guidedUi.value,
            )

            val result = guidedService.evaluateGuidedStep(
                language = language,
                questionText = session.originalQuestion,
                approachName = session.approachName,
                completedSteps = session.completedStepsLog,
                currentPrompt = session.nextStudentPrompt,
                studentInput = answer,
            )
            result.fold(
                onSuccess = { feedback ->
                    val updatedLog = if (feedback.stepAccepted) {
                        val stepEntry = feedback.verifiedStepSummary.ifBlank { answer }
                        val newLog = session.completedStepsLog + stepEntry
                        repository.advanceGuidedStep(
                            sessionId = session.id,
                            nextStepIndex = session.currentStepIndex + 1L,
                            completedStepsLog = newLog,
                            nextStudentPrompt = feedback.nextStudentPrompt,
                            suggestedChoices = feedback.suggestedChoices,
                            coachingFeedback = feedback.feedbackMessage,
                        )
                        newLog
                    } else {
                        session.completedStepsLog
                    }
                    val updatedUi = _guidedUi.value.copy(
                        submittingStep = false,
                        stepInput = if (feedback.stepAccepted) "" else _guidedUi.value.stepInput,
                        latestStepFeedback = feedback,
                        readyForFinalCheck = feedback.readyForFinalCheck || _guidedUi.value.readyForFinalCheck,
                    )
                    _guidedUi.value = updatedUi

                    val nextPhase = if (feedback.readyForFinalCheck) SolverStepPhase.VERIFY else SolverStepPhase.SOLVE
                    val syntheticUpdatedSession = session.copy(
                        completedStepsLog = updatedLog,
                        nextStudentPrompt = feedback.nextStudentPrompt.ifBlank { session.nextStudentPrompt },
                        suggestedChoices = feedback.suggestedChoices,
                        latestCoachingFeedback = feedback.feedbackMessage,
                    )
                    _solverStep.value = computeSolverStep(
                        session = syntheticUpdatedSession,
                        phase = nextPhase,
                        interaction = updatedUi,
                    )
                },
                onFailure = { err ->
                    val updatedUi = _guidedUi.value.copy(
                        submittingStep = false,
                        error = err.localizedMessage ?: "Could not review this step.",
                    )
                    _guidedUi.value = updatedUi
                    _solverStep.value = computeSolverStep(
                        session = session,
                        phase = SolverStepPhase.SOLVE,
                        interaction = updatedUi,
                    )
                }
            )
        }
    }

    fun updateGuidedReflection(text: String) {
        _guidedUi.value = _guidedUi.value.copy(reflectionInput = text, error = null)
    }

    fun submitGuidedUnderstanding(session: GuidedSessionDoc, language: AppLanguage) {
        val reflection = _guidedUi.value.reflectionInput.trim()
        if (reflection.isBlank()) return

        viewModelScope.launch {
            _guidedUi.value = _guidedUi.value.copy(verifyingUnderstanding = true, error = null)
            _solverStep.value = computeSolverStep(
                session = session,
                phase = SolverStepPhase.VERIFY,
                interaction = _guidedUi.value,
            )

            val result = guidedService.evaluateFinalUnderstanding(
                language = language,
                questionText = session.originalQuestion,
                approachName = session.approachName,
                completedSteps = session.completedStepsLog,
                studentReflection = reflection,
            )
            result.fold(
                onSuccess = { eval ->
                    if (eval.understood) {
                        repository.completeGuidedSession(
                            sessionId = session.id,
                            skillNodeId = session.skillNodeId,
                            finalStepIndex = (session.currentStepIndex + 1L).coerceAtLeast(4L),
                            completedStepsLog = session.completedStepsLog + reflection,
                            coachingFeedback = eval.feedbackMessage,
                            evidenceSummary = eval.masterySummary.ifBlank { session.approachName },
                        )
                    }
                    val updatedUi = _guidedUi.value.copy(
                        verifyingUnderstanding = false,
                        finalEvaluation = eval,
                    )
                    _guidedUi.value = updatedUi
                    _solverStep.value = computeSolverStep(
                        session = session.copy(
                            finalUnderstandingPassed = eval.understood,
                            guidedStatus = if (eval.understood) "completed" else session.guidedStatus,
                        ),
                        phase = SolverStepPhase.VERIFY,
                        interaction = updatedUi,
                    )
                },
                onFailure = { err ->
                    val updatedUi = _guidedUi.value.copy(
                        verifyingUnderstanding = false,
                        error = err.localizedMessage ?: "Could not verify understanding.",
                    )
                    _guidedUi.value = updatedUi
                    _solverStep.value = computeSolverStep(
                        session = session,
                        phase = SolverStepPhase.VERIFY,
                        interaction = updatedUi,
                    )
                }
            )
        }
    }

    fun saveGuidedRuleToNotebook(session: GuidedSessionDoc) {
        viewModelScope.launch {
            val eval = _guidedUi.value.finalEvaluation
            val res = repository.saveFormulaNote(
                subject = session.detectedSubject.ifBlank { session.subject },
                ruleTitle = eval?.ruleTitle?.ifBlank { session.approachName } ?: session.approachName,
                ruleSummary = eval?.ruleSummary?.ifBlank { session.approachWhy } ?: session.approachWhy,
                workedExample = eval?.workedExample?.ifBlank { session.firstStepPrompt } ?: session.firstStepPrompt,
                personalNote = session.originalQuestion,
            )
            if (res.isSuccess) {
                _guidedUi.value = _guidedUi.value.copy(noteSavedBanner = true)
            }
        }
    }
}
