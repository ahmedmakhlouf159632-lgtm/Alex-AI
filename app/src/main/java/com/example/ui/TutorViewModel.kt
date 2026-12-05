package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.MicroPracticeEvaluation
import com.example.ai.RetryVerificationResult
import com.example.ai.ReverseDiagnosticService
import com.example.data.DiagnosticSessionDoc
import com.example.data.FormulaNoteDoc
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

class TutorViewModel(
    private val repository: TutorRepository,
    private val aiService: ReverseDiagnosticService,
    private val currentUserId: String,
    initialDisplayName: String,
    initialLanguage: AppLanguage,
    initialGoalMinutes: Int,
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

    private val _draft = MutableStateFlow(WorkspaceDraftState())
    val draft: StateFlow<WorkspaceDraftState> = _draft.asStateFlow()

    private val _diagnosticState = MutableStateFlow<DiagnosticFlowState>(DiagnosticFlowState.Idle)
    val diagnosticState: StateFlow<DiagnosticFlowState> = _diagnosticState.asStateFlow()

    private val _sessionUi = MutableStateFlow(SessionInteractionState())
    val sessionUi: StateFlow<SessionInteractionState> = _sessionUi.asStateFlow()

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
}
