package com.example.data

import android.content.Context
import com.example.R
import com.example.ai.GuidedAnalysisResult
import com.example.ai.ReverseDiagnosisResult
import com.example.domain.KnowledgeTaxonomy
import com.example.domain.MasteryState
import com.example.i18n.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TutorRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDocRef(uid: String) = db.collection("users").document(uid)

    fun observeUserProfile(userId: String): Flow<UserProfileDoc?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId"
        emitAll(
            userDocRef(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeSessions(userId: String): Flow<List<DiagnosticSessionDoc>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/diagnostic_sessions"
        emitAll(
            userDocRef(userId)
                .collection("diagnostic_sessions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DiagnosticSessionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSkillMastery(userId: String): Flow<List<SkillMasteryDoc>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/skill_mastery"
        emitAll(
            userDocRef(userId)
                .collection("skill_mastery")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SkillMasteryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeFormulaNotes(userId: String): Flow<List<FormulaNoteDoc>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/formula_notes"
        emitAll(
            userDocRef(userId)
                .collection("formula_notes")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FormulaNoteDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeGuidedSessions(userId: String): Flow<List<GuidedSessionDoc>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/guided_sessions"
        emitAll(
            userDocRef(userId)
                .collection("guided_sessions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GuidedSessionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        preferredLanguage: AppLanguage,
        dailyGoalMinutes: Int,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().ifBlank { "Learner" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "preferredLanguage" to preferredLanguage.code,
                    "dailyGoalMinutes" to dailyGoalMinutes.coerceIn(5, 120).toLong(),
                    "streakDays" to 1L,
                    "knowledgePoints" to 0L,
                    "repairedGapsCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(language: AppLanguage, dailyGoalMinutes: Int): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid)
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "preferredLanguage" to language.code,
                        "dailyGoalMinutes" to dailyGoalMinutes.coerceIn(5, 120).toLong(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDiagnosisSession(
        subject: String,
        language: AppLanguage,
        originalQuestion: String,
        studentAttempt: String,
        imageAttached: Boolean,
        diagnosis: ReverseDiagnosisResult,
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/diagnostic_sessions"
        return try {
            val uid = requireUserId()
            val sessionsCol = userDocRef(uid).collection("diagnostic_sessions")
            val docRef = sessionsCol.document()
            path = docRef.path

            val safeAttempt = studentAttempt.trim().ifBlank {
                diagnosis.imageSummaryNote.ifBlank { "[Handwritten solution image submitted]" }
            }.take(6000)

            val safeRule = diagnosis.foundationalRule.trim().ifBlank {
                KnowledgeTaxonomy.findNode(diagnosis.skillNodeId).title(language)
            }.take(200)

            val status = when (diagnosis.diagnosticStatus) {
                "needs_clarification", "correct_work", "diagnosed" -> diagnosis.diagnosticStatus
                else -> "diagnosed"
            }
            val confidence = when (diagnosis.confidenceLevel) {
                "high", "moderate", "insufficient_evidence" -> diagnosis.confidenceLevel
                else -> "moderate"
            }

            val payload = mapOf(
                "userId" to uid,
                "subject" to diagnosis.detectedSubject.ifBlank { subject }.take(64),
                "language" to language.code,
                "originalQuestion" to originalQuestion.trim().take(2000),
                "studentAttempt" to safeAttempt,
                "imageAttached" to imageAttached,
                "imageSummaryNote" to diagnosis.imageSummaryNote.take(500),
                "diagnosticStatus" to status,
                "confidenceLevel" to confidence,
                "foundationalRule" to safeRule,
                "skillNodeId" to diagnosis.skillNodeId.take(64),
                "suspectedDivergenceStep" to diagnosis.suspectedDivergenceStep.take(600),
                "exactStudentEvidence" to diagnosis.exactStudentEvidence.take(800),
                "whatDidCorrectly" to diagnosis.correctlyHandledSteps.take(1500),
                "reverseCauseExplanation" to diagnosis.reverseCauseExplanation.take(3000),
                "downstreamEffects" to diagnosis.downstreamEffects.take(1200),
                "rescueCapsuleExplanation" to diagnosis.rescueCapsuleExplanation.take(3500),
                "workedMiniExample" to diagnosis.workedMiniExample.take(1500),
                "microPracticeQuestion" to diagnosis.microPracticeQuestion.take(1000),
                "practiceHint" to diagnosis.practiceHint.take(800),
                "nextStudentAction" to diagnosis.nextStudentAction.take(800),
                "clarificationRequest" to diagnosis.clarificationRequest.take(800),
                "practicePassed" to false,
                "practiceAttemptsCount" to 0L,
                "retryCompleted" to false,
                "studentRetryWork" to "",
                "topic" to diagnosis.topic.trim().ifBlank { safeRule }.take(160),
                "difficultyLevel" to diagnosis.difficultyLevel.takeIf {
                    it in listOf("foundational", "intermediate", "advanced")
                }.orEmpty().ifBlank { "intermediate" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()

            // Record initial evidence on Knowledge Gap Map when diagnosis is concrete
            if (status != "needs_clarification") {
                upsertSkillEvidence(
                    uid = uid,
                    skillId = diagnosis.skillNodeId,
                    isGapObserved = (status == "diagnosed"),
                    isRepairSuccess = (status == "correct_work"),
                    evidenceSummary = diagnosis.exactStudentEvidence.ifBlank { safeRule }.take(600),
                )
            }

            // Award small diagnostic reflection points (+10)
            awardProfileProgress(uid = uid, pointsDelta = 10L, repairedDelta = 0L)

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordPracticeOutcome(
        sessionId: String,
        passed: Boolean,
        attemptsCount: Int,
        currentStatus: String,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/diagnostic_sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank())
            val ref = userDocRef(uid).collection("diagnostic_sessions").document(sessionId)
            path = ref.path
            val safeStatus = if (currentStatus == "repaired") "diagnosed" else currentStatus
            ref.update(
                mapOf(
                    "practicePassed" to passed,
                    "practiceAttemptsCount" to attemptsCount.coerceIn(0, 100).toLong(),
                    "diagnosticStatus" to safeStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            if (passed) {
                awardProfileProgress(uid = uid, pointsDelta = 25L, repairedDelta = 0L)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordRetryCompletion(
        sessionId: String,
        skillNodeId: String,
        revisedWork: String,
        evidenceSummary: String,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/diagnostic_sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank())
            val ref = userDocRef(uid).collection("diagnostic_sessions").document(sessionId)
            path = ref.path
            ref.update(
                mapOf(
                    "retryCompleted" to true,
                    "studentRetryWork" to revisedWork.trim().take(4000),
                    "diagnosticStatus" to "repaired",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            upsertSkillEvidence(
                uid = uid,
                skillId = skillNodeId,
                isGapObserved = false,
                isRepairSuccess = true,
                evidenceSummary = evidenceSummary.take(600),
            )

            awardProfileProgress(uid = uid, pointsDelta = 40L, repairedDelta = 1L)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun upsertSkillEvidence(
        uid: String,
        skillId: String,
        isGapObserved: Boolean,
        isRepairSuccess: Boolean,
        evidenceSummary: String,
    ) {
        val node = KnowledgeTaxonomy.findNode(skillId)
        val skillRef = userDocRef(uid).collection("skill_mastery").document(node.id)
        try {
            val snap = skillRef.get().await()
            if (!snap.exists()) {
                val initState = when {
                    isGapObserved -> MasteryState.NEEDS_PRACTICE.wireValue
                    isRepairSuccess -> MasteryState.IMPROVING.wireValue
                    else -> MasteryState.NOT_ASSESSED.wireValue
                }
                skillRef.set(
                    mapOf(
                        "userId" to uid,
                        "skillId" to node.id,
                        "skillTitleEn" to node.titleEn.take(120),
                        "skillTitleAr" to node.titleAr.take(120),
                        "subject" to node.subject.take(64),
                        "masteryState" to initState,
                        "gapsObservedCount" to if (isGapObserved) 1L else 0L,
                        "successfulRepairsCount" to if (isRepairSuccess) 1L else 0L,
                        "lastEvidenceSummary" to evidenceSummary.take(600),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val existingGaps = (snap.getLong("gapsObservedCount") ?: 0L) + if (isGapObserved) 1L else 0L
                val existingRepairs = (snap.getLong("successfulRepairsCount") ?: 0L) + if (isRepairSuccess) 1L else 0L
                // Mastery requires repeated successful evidence across varied exercises, not a single answer
                val nextState = when {
                    isGapObserved && existingRepairs == 0L -> MasteryState.NEEDS_PRACTICE.wireValue
                    isGapObserved -> MasteryState.IMPROVING.wireValue
                    existingRepairs >= 3L -> MasteryState.MASTERED.wireValue
                    existingRepairs == 2L -> MasteryState.DEMONSTRATED.wireValue
                    existingRepairs == 1L -> MasteryState.IMPROVING.wireValue
                    else -> MasteryState.NOT_ASSESSED.wireValue
                }
                skillRef.update(
                    mapOf(
                        "skillTitleEn" to node.titleEn.take(120),
                        "skillTitleAr" to node.titleAr.take(120),
                        "subject" to node.subject.take(64),
                        "masteryState" to nextState,
                        "gapsObservedCount" to existingGaps.coerceAtMost(1000L),
                        "successfulRepairsCount" to existingRepairs.coerceAtMost(1000L),
                        "lastEvidenceSummary" to evidenceSummary.take(600),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, skillRef.path)
        }
    }

    private suspend fun awardProfileProgress(uid: String, pointsDelta: Long, repairedDelta: Long) {
        val ref = userDocRef(uid)
        try {
            val snap = ref.get().await()
            if (snap.exists()) {
                val currentPts = snap.getLong("knowledgePoints") ?: 0L
                val currentRepaired = snap.getLong("repairedGapsCount") ?: 0L
                ref.update(
                    mapOf(
                        "knowledgePoints" to (currentPts + pointsDelta).coerceAtMost(1_000_000L),
                        "repairedGapsCount" to (currentRepaired + repairedDelta).coerceAtMost(10_000L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
        }
    }

    suspend fun saveFormulaNote(
        subject: String,
        ruleTitle: String,
        ruleSummary: String,
        workedExample: String,
        personalNote: String,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/formula_notes"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("formula_notes").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "subject" to subject.trim().ifBlank { "General" }.take(64),
                    "ruleTitle" to ruleTitle.trim().take(160),
                    "ruleSummary" to ruleSummary.trim().take(2500),
                    "workedExample" to workedExample.trim().take(1500),
                    "personalNote" to personalNote.trim().take(2000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFormulaNote(noteId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/formula_notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank())
            val ref = userDocRef(uid).collection("formula_notes").document(noteId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveGuidedSession(
        subject: String,
        language: AppLanguage,
        originalQuestion: String,
        attachmentsCount: Int,
        attachmentsSummary: String,
        analysis: GuidedAnalysisResult,
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/guided_sessions"
        return try {
            val uid = requireUserId()
            val ref = userDocRef(uid).collection("guided_sessions").document()
            path = ref.path
            val status = if (analysis.needsClarification) "needs_clarification" else "active"
            val safeDetected = analysis.detectedSubject.trim().ifBlank { subject }.take(64)
            val safeConcept = analysis.relevantConcept.trim().ifBlank {
                KnowledgeTaxonomy.findNode(analysis.skillNodeId).title(language)
            }.take(200)

            val payload = mapOf(
                "userId" to uid,
                "subject" to subject.trim().ifBlank { "Auto-detect" }.take(64),
                "language" to language.code,
                "originalQuestion" to originalQuestion.trim().take(4000),
                "attachmentsCount" to attachmentsCount.coerceIn(0, 10).toLong(),
                "attachmentsSummary" to attachmentsSummary.trim().take(500),
                "needsClarification" to analysis.needsClarification,
                "clarificationRequest" to analysis.clarificationRequest.trim().take(1000),
                "detectedSubject" to safeDetected,
                "relevantConcept" to safeConcept,
                "skillNodeId" to analysis.skillNodeId.take(64),
                "understandExplanation" to analysis.understandExplanation.trim().take(2500),
                "givenInfo" to analysis.givenInfo.trim().take(1500),
                "whatIsAsked" to analysis.whatIsAsked.trim().take(1500),
                "approachName" to analysis.approachName.trim().take(200),
                "approachWhy" to analysis.approachWhy.trim().take(2000),
                "foundationalPrerequisites" to analysis.foundationalPrerequisites.trim().take(1000),
                "firstStepPrompt" to analysis.firstStepPrompt.trim().take(1500),
                "firstStepReason" to analysis.firstStepReason.trim().take(1500),
                "nextStudentPrompt" to analysis.nextStudentPrompt.trim().take(1200),
                "suggestedChoices" to analysis.suggestedChoices.take(6).map { it.take(150) },
                "currentStepIndex" to 1L,
                "completedStepsLog" to emptyList<String>(),
                "latestCoachingFeedback" to "",
                "understandingEvaluationPrompt" to analysis.understandingEvaluationPrompt.trim().take(1200),
                "finalUnderstandingPassed" to false,
                "guidedStatus" to status,
                "difficultyLevel" to analysis.difficultyLevel.takeIf {
                    it in listOf("foundational", "intermediate", "advanced")
                }.orEmpty().ifBlank { "intermediate" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            awardProfileProgress(uid = uid, pointsDelta = 10L, repairedDelta = 0L)
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun advanceGuidedStep(
        sessionId: String,
        nextStepIndex: Long,
        completedStepsLog: List<String>,
        nextStudentPrompt: String,
        suggestedChoices: List<String>,
        coachingFeedback: String,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/guided_sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank())
            val ref = userDocRef(uid).collection("guided_sessions").document(sessionId)
            path = ref.path
            ref.update(
                mapOf(
                    "currentStepIndex" to nextStepIndex.coerceIn(1L, 20L),
                    "completedStepsLog" to completedStepsLog.takeLast(20).map { it.take(400) },
                    "nextStudentPrompt" to nextStudentPrompt.trim().take(1200),
                    "suggestedChoices" to suggestedChoices.take(6).map { it.take(150) },
                    "latestCoachingFeedback" to coachingFeedback.trim().take(2000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            awardProfileProgress(uid = uid, pointsDelta = 10L, repairedDelta = 0L)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeGuidedSession(
        sessionId: String,
        skillNodeId: String,
        finalStepIndex: Long,
        completedStepsLog: List<String>,
        coachingFeedback: String,
        evidenceSummary: String,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/guided_sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank())
            val ref = userDocRef(uid).collection("guided_sessions").document(sessionId)
            path = ref.path
            ref.update(
                mapOf(
                    "finalUnderstandingPassed" to true,
                    "guidedStatus" to "completed",
                    "latestCoachingFeedback" to coachingFeedback.trim().take(2000),
                    "completedStepsLog" to completedStepsLog.takeLast(20).map { it.take(400) },
                    "currentStepIndex" to finalStepIndex.coerceIn(1L, 20L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            upsertSkillEvidence(
                uid = uid,
                skillId = skillNodeId,
                isGapObserved = false,
                isRepairSuccess = true,
                evidenceSummary = evidenceSummary.take(600),
            )
            awardProfileProgress(uid = uid, pointsDelta = 40L, repairedDelta = 1L)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resetAllLearningData(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = userDocRef(uid)
            path = userRef.path
            listOf("diagnostic_sessions", "guided_sessions", "skill_mastery", "formula_notes").forEach { sub ->
                val docs = userRef.collection(sub).get().await()
                docs.documents.forEach { it.reference.delete().await() }
            }
            if (userRef.get().await().exists()) {
                userRef.update(
                    mapOf(
                        "knowledgePoints" to 0L,
                        "repairedGapsCount" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
