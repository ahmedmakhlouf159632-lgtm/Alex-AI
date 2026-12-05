package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.KnowledgeTaxonomy
import com.example.i18n.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ReverseDiagnosticAI"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ReverseDiagnosisResult(
    val selectedLanguage: String,
    val diagnosticStatus: String,
    val evidenceSufficiency: String,
    val confidenceLevel: String,
    val detectedSubject: String,
    val originalQuestionSummary: String,
    val correctlyHandledSteps: String,
    val suspectedDivergenceStep: String,
    val exactStudentEvidence: String,
    val foundationalRule: String,
    val skillNodeId: String,
    val reverseCauseExplanation: String,
    val downstreamEffects: String,
    val rescueCapsuleExplanation: String,
    val workedMiniExample: String,
    val microPracticeQuestion: String,
    val practiceHint: String,
    val nextStudentAction: String,
    val clarificationRequest: String,
    val imageSummaryNote: String,
    val topic: String = "",
    val difficultyLevel: String = "intermediate",
)

data class MicroPracticeEvaluation(
    val passed: Boolean,
    val feedbackMessage: String,
    val nextHint: String,
    val simplerSubSkillTip: String,
)

data class RetryVerificationResult(
    val verified: Boolean,
    val feedbackMessage: String,
    val coachingNudge: String,
)

interface ReverseDiagnosticService {
    suspend fun diagnoseSolution(
        language: AppLanguage,
        subject: String,
        originalQuestion: String,
        studentAttempt: String,
        solutionBitmap: Bitmap?,
        onStageUpdate: (Int) -> Unit = {},
    ): Result<ReverseDiagnosisResult>

    suspend fun evaluateMicroPractice(
        language: AppLanguage,
        foundationalRule: String,
        microPracticeQuestion: String,
        studentAnswer: String,
        studentReasoning: String,
        attemptNumber: Int,
    ): Result<MicroPracticeEvaluation>

    suspend fun verifyIndependentRetry(
        language: AppLanguage,
        originalQuestion: String,
        foundationalRule: String,
        revisedSolution: String,
    ): Result<RetryVerificationResult>
}

class FirebaseAiDiagnosticEngine : ReverseDiagnosticService {

    private val allowedSkillIds = KnowledgeTaxonomy.skillGraph.map { it.id }

    private val diagnosisSystemInstruction = content {
        text(
            """
            You are Alex Tutor (أليكس تيوتور), an expert diagnostic educator.
            Your mission is NOT to solve the student's homework.
            Your mission is to trace the student's written reasoning backward from the final step to identify the earliest demonstrated knowledge gap responsible for the error and provide a 3-minute Rescue Capsule + micro-practice that repairs it.

            EVIDENCE RULES:
            1. Rely ONLY on information explicitly visible in the student's text or uploaded image.
            2. Never invent steps, numbers, symbols, equations, answers, or assumptions when uncertain.
            3. If handwriting, symbols, or expressions are blurry, cropped, or ambiguous, set diagnosticStatus='needs_clarification', confidenceLevel='insufficient_evidence', and specify exactly what is unclear in clarificationRequest.
            4. Never attribute an error the student did not make. Never assume the student's age, grade, or curriculum.
            5. If the student's work is completely correct, set diagnosticStatus='correct_work' and acknowledge their valid reasoning without inventing a gap.
            6. If multiple errors exist, prioritize the earliest foundational divergence and explain downstream consequences separately.

            REVERSE-TRACE RULES:
            1. Read from the last written step backward to locate the earliest valid-reasoning departure.
            2. Automatically identify the subject, specific educational topic, difficulty_level (foundational, intermediate, or advanced), and exact foundational rule, mapping skillNodeId to the closest ID in: ${allowedSkillIds.joinToString(", ")}.

            STRICTLY FORBIDDEN:
            - NEVER give the complete final answer to the student's original question.
            - NEVER solve the student's final step for them.
            - NEVER reveal the answer to the micro-practice question inside practiceHint or rescueCapsuleExplanation.

            OUTPUT LANGUAGE & TONE:
            - Write all student-facing text strictly in the requested language ('en' English or 'ar' Arabic).
            - Keep mathematical expressions clean in standard notation (e.g. -2(x - 5) = -2x + 10).
            - Tone: calm, encouraging, practical, respectful, never judgmental.
            """.trimIndent()
        )
    }

    private val diagnosisSchema = Schema.obj(
        properties = mapOf(
            "selected_language" to Schema.enumeration(listOf("en", "ar")),
            "diagnostic_status" to Schema.enumeration(
                listOf("diagnosed", "needs_clarification", "correct_work")
            ),
            "evidence_sufficiency" to Schema.enumeration(
                listOf("sufficient", "partial", "insufficient")
            ),
            "confidence_level" to Schema.enumeration(
                listOf("high", "moderate", "insufficient_evidence")
            ),
            "detected_subject" to Schema.string(description = "Detected subject name in selected language"),
            "topic" to Schema.string(description = "Specific topic or sub-concept being practiced in selected language"),
            "difficulty_level" to Schema.enumeration(
                values = listOf("foundational", "intermediate", "advanced"),
                description = "Estimated difficulty level of the problem",
            ),
            "original_question_summary" to Schema.string(description = "Concise summary of the original question if supplied or inferable"),
            "correctly_handled_steps" to Schema.string(description = "Section 1: What the student did correctly based on visible evidence"),
            "suspected_divergence_step" to Schema.string(description = "Exact step where valid reasoning first diverged"),
            "exact_student_evidence" to Schema.string(description = "Quoted evidence from the student's work"),
            "foundational_rule" to Schema.string(description = "Clear concise name of the missing foundational rule"),
            "skill_node_id" to Schema.enumeration(allowedSkillIds),
            "reverse_cause_explanation" to Schema.string(description = "Section 2: Calm reverse-trace explanation from final step back to earliest divergence"),
            "downstream_effects" to Schema.string(description = "How that single root gap affected later steps"),
            "rescue_capsule_explanation" to Schema.string(description = "Section 3: 3-minute Rescue Capsule explaining the missing rule and why it matters"),
            "worked_mini_example" to Schema.string(description = "One simple worked example DIFFERENT from the student's original question"),
            "micro_practice_question" to Schema.string(description = "One short micro-practice question testing the repaired rule without giving its answer"),
            "practice_hint" to Schema.string(description = "A gentle directional hint without revealing the answer"),
            "next_student_action" to Schema.string(description = "Section 4: Encouraging next step inviting micro-practice and independent retry without spoiling the answer"),
            "clarification_request" to Schema.string(description = "Specific question if image/text is unclear, else empty string"),
            "image_summary_note" to Schema.string(description = "Short transcription summary of attached handwritten work if image provided, else empty string"),
        )
    )

    private val practiceEvaluationSchema = Schema.obj(
        properties = mapOf(
            "passed" to Schema.boolean(description = "True only if the student's answer correctly applies the foundational rule"),
            "feedback_message" to Schema.string(description = "Calm, encouraging feedback in requested language without shaming"),
            "next_hint" to Schema.string(description = "Graduated hint if not passed (never reveal the direct final answer on early attempts)"),
            "simpler_sub_skill_tip" to Schema.string(description = "Small breakdown tip or reinforcement note"),
        )
    )

    private val retryVerificationSchema = Schema.obj(
        properties = mapOf(
            "verified" to Schema.boolean(description = "True if the student independently resolved the original gap and reached valid reasoning"),
            "feedback_message" to Schema.string(description = "Supportive assessment of the revised work in requested language"),
            "coaching_nudge" to Schema.string(description = "If not yet verified, a focused nudge pointing to the remaining slip without solving the whole problem"),
        )
    )

    private fun createDiagnosisModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = diagnosisSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = diagnosisSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private fun createEvaluationModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = diagnosisSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryDiagnosisModel by lazy {
        createDiagnosisModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }
    private val fallbackDiagnosisModel by lazy {
        createDiagnosisModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryPracticeModel by lazy {
        createEvaluationModel("gemini-4-hydrogen", ThinkingLevel.LOW, practiceEvaluationSchema)
    }
    private val fallbackPracticeModel by lazy {
        createEvaluationModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, practiceEvaluationSchema)
    }

    private val primaryRetryModel by lazy {
        createEvaluationModel("gemini-4-hydrogen", ThinkingLevel.LOW, retryVerificationSchema)
    }
    private val fallbackRetryModel by lazy {
        createEvaluationModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, retryVerificationSchema)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override suspend fun diagnoseSolution(
        language: AppLanguage,
        subject: String,
        originalQuestion: String,
        studentAttempt: String,
        solutionBitmap: Bitmap?,
        onStageUpdate: (Int) -> Unit,
    ): Result<ReverseDiagnosisResult> {
        return try {
            onStageUpdate(1)
            val promptText = buildString {
                appendLine("Requested output language: ${language.code} (${language.displayLabel})")
                appendLine("Selected subject: $subject")
                appendLine(
                    "Original question: ${
                        originalQuestion.ifBlank { "(Not provided by student — reconstruct only if directly evident, otherwise note uncertainty)" }
                    }"
                )
                appendLine(
                    "Student's written attempt:\n${
                        studentAttempt.ifBlank { "(Student attached an image of their handwritten attempt — transcribe visible steps carefully)" }
                    }"
                )
                appendLine("Perform reverse diagnosis from the final written step backward. NEVER output the final answer to the original question.")
            }

            val inputContent = content {
                if (solutionBitmap != null) {
                    image(solutionBitmap)
                }
                text(promptText)
            }

            val jsonString = runWithFallback(primaryDiagnosisModel, fallbackDiagnosisModel) { model ->
                onStageUpdate(2)
                val buffer = StringBuilder()
                var advancedStage = false
                model.generateContentStream(inputContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        if (!advancedStage && buffer.length > 180) {
                            advancedStage = true
                            onStageUpdate(3)
                        }
                    }
                }
                onStageUpdate(4)
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Diagnostic model returned an empty response."))
            }

            val obj = JSONObject(jsonString)
            val rawSkillId = obj.optString("skill_node_id", "general_reasoning")
            val validSkillId = if (allowedSkillIds.contains(rawSkillId)) rawSkillId else "general_reasoning"

            val rawDifficulty = obj.optString("difficulty_level", "intermediate").lowercase()
            val validDifficulty = if (rawDifficulty in listOf("foundational", "intermediate", "advanced")) {
                rawDifficulty
            } else {
                "intermediate"
            }
            val fallbackTopic = KnowledgeTaxonomy.findNode(validSkillId).title(language)

            Result.success(
                ReverseDiagnosisResult(
                    selectedLanguage = obj.optString("selected_language", language.code),
                    diagnosticStatus = obj.optString("diagnostic_status", "diagnosed"),
                    evidenceSufficiency = obj.optString("evidence_sufficiency", "sufficient"),
                    confidenceLevel = obj.optString("confidence_level", "moderate"),
                    detectedSubject = obj.optString("detected_subject", subject),
                    originalQuestionSummary = obj.optString("original_question_summary", originalQuestion),
                    correctlyHandledSteps = obj.optString("correctly_handled_steps", ""),
                    suspectedDivergenceStep = obj.optString("suspected_divergence_step", ""),
                    exactStudentEvidence = obj.optString("exact_student_evidence", ""),
                    foundationalRule = obj.optString("foundational_rule", "").ifBlank { fallbackTopic },
                    skillNodeId = validSkillId,
                    reverseCauseExplanation = obj.optString("reverse_cause_explanation", ""),
                    downstreamEffects = obj.optString("downstream_effects", ""),
                    rescueCapsuleExplanation = obj.optString("rescue_capsule_explanation", ""),
                    workedMiniExample = obj.optString("worked_mini_example", ""),
                    microPracticeQuestion = obj.optString("micro_practice_question", ""),
                    practiceHint = obj.optString("practice_hint", ""),
                    nextStudentAction = obj.optString("next_student_action", ""),
                    clarificationRequest = obj.optString("clarification_request", ""),
                    imageSummaryNote = obj.optString("image_summary_note", ""),
                    topic = obj.optString("topic", "").ifBlank { fallbackTopic },
                    difficultyLevel = validDifficulty,
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Diagnosis timed out after fallback", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Diagnosis failed", e)
            Result.failure(e)
        }
    }

    override suspend fun evaluateMicroPractice(
        language: AppLanguage,
        foundationalRule: String,
        microPracticeQuestion: String,
        studentAnswer: String,
        studentReasoning: String,
        attemptNumber: Int,
    ): Result<MicroPracticeEvaluation> {
        return try {
            val prompt = """
                Requested output language: ${language.code} (${language.displayLabel})
                Foundational rule being practiced: $foundationalRule
                Micro-practice question: $microPracticeQuestion
                Student attempt #$attemptNumber answer: $studentAnswer
                Student reasoning (optional): ${studentReasoning.ifBlank { "(none)" }}

                Evaluate whether the student correctly applied the foundational rule.
                If incorrect: do NOT shame them; give a graduated hint (Attempt 1: gentle clue; Attempt 2: highlight exact rule; Attempt 3+: break down into a simpler comparable step without revealing the direct answer if avoidable).
            """.trimIndent()

            val jsonString = runWithFallback(primaryPracticeModel, fallbackPracticeModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Practice evaluator returned an empty response."))
            }

            val obj = JSONObject(jsonString)
            Result.success(
                MicroPracticeEvaluation(
                    passed = obj.optBoolean("passed", false),
                    feedbackMessage = obj.optString("feedback_message", ""),
                    nextHint = obj.optString("next_hint", ""),
                    simplerSubSkillTip = obj.optString("simpler_sub_skill_tip", ""),
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Practice evaluation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Practice evaluation failed", e)
            Result.failure(e)
        }
    }

    override suspend fun verifyIndependentRetry(
        language: AppLanguage,
        originalQuestion: String,
        foundationalRule: String,
        revisedSolution: String,
    ): Result<RetryVerificationResult> {
        return try {
            val prompt = """
                Requested output language: ${language.code} (${language.displayLabel})
                Original question: ${originalQuestion.ifBlank { "(From previous diagnostic session)" }}
                Target foundational rule repaired: $foundationalRule
                Student's independent revised solution:
                $revisedSolution

                Verify whether the student applied the repaired rule cleanly in their revised work.
                If still incomplete or incorrect, give a gentle coaching nudge without completing the problem for them.
            """.trimIndent()

            val jsonString = runWithFallback(primaryRetryModel, fallbackRetryModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Retry verifier returned an empty response."))
            }

            val obj = JSONObject(jsonString)
            Result.success(
                RetryVerificationResult(
                    verified = obj.optBoolean("verified", false),
                    feedbackMessage = obj.optString("feedback_message", ""),
                    coachingNudge = obj.optString("coaching_nudge", ""),
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Retry verification timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Retry verification failed", e)
            Result.failure(e)
        }
    }
}
