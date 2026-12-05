package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val preferredLanguage: String = "en",
    val dailyGoalMinutes: Long = 10L,
    val streakDays: Long = 0L,
    val knowledgePoints: Long = 0L,
    val repairedGapsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DiagnosticSessionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "Auto-detect",
    val language: String = "en",
    val originalQuestion: String = "",
    val studentAttempt: String = "",
    val imageAttached: Boolean = false,
    val imageSummaryNote: String = "",
    val diagnosticStatus: String = "diagnosed",
    val confidenceLevel: String = "moderate",
    val foundationalRule: String = "",
    val skillNodeId: String = "general_reasoning",
    val suspectedDivergenceStep: String = "",
    val exactStudentEvidence: String = "",
    val whatDidCorrectly: String = "",
    val reverseCauseExplanation: String = "",
    val downstreamEffects: String = "",
    val rescueCapsuleExplanation: String = "",
    val workedMiniExample: String = "",
    val microPracticeQuestion: String = "",
    val practiceHint: String = "",
    val nextStudentAction: String = "",
    val clarificationRequest: String = "",
    val practicePassed: Boolean = false,
    val practiceAttemptsCount: Long = 0L,
    val retryCompleted: Boolean = false,
    val studentRetryWork: String = "",
    val topic: String = "",
    val difficultyLevel: String = "intermediate",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SkillMasteryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val skillId: String = "",
    val skillTitleEn: String = "",
    val skillTitleAr: String = "",
    val subject: String = "",
    val masteryState: String = "not_assessed",
    val gapsObservedCount: Long = 0L,
    val successfulRepairsCount: Long = 0L,
    val lastEvidenceSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FormulaNoteDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val ruleTitle: String = "",
    val ruleSummary: String = "",
    val workedExample: String = "",
    val personalNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GuidedSessionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "Auto-detect",
    val language: String = "en",
    val originalQuestion: String = "",
    val attachmentsCount: Long = 0L,
    val attachmentsSummary: String = "",
    val needsClarification: Boolean = false,
    val clarificationRequest: String = "",
    val detectedSubject: String = "Mathematics",
    val relevantConcept: String = "",
    val skillNodeId: String = "general_reasoning",
    val understandExplanation: String = "",
    val givenInfo: String = "",
    val whatIsAsked: String = "",
    val approachName: String = "",
    val approachWhy: String = "",
    val foundationalPrerequisites: String = "",
    val firstStepPrompt: String = "",
    val firstStepReason: String = "",
    val nextStudentPrompt: String = "",
    val suggestedChoices: List<String> = emptyList(),
    val currentStepIndex: Long = 1L,
    val completedStepsLog: List<String> = emptyList(),
    val latestCoachingFeedback: String = "",
    val understandingEvaluationPrompt: String = "",
    val finalUnderstandingPassed: Boolean = false,
    val guidedStatus: String = "active",
    val difficultyLevel: String = "intermediate",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
