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

private const val GUIDED_TAG = "GuidedSolverAI"
private const val GUIDED_PRIMARY_TIMEOUT_MS = 25_000L
private const val GUIDED_FALLBACK_TIMEOUT_MS = 35_000L

private val GUIDED_TRANSIENT_STATUS = Regex("\\b(?:429|503|504)\\b")
private val GUIDED_NON_TRANSIENT_STATUS = Regex("\\b(?:400|401|403)\\b")
private val GUIDED_TRANSIENT_PHRASES = listOf(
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

data class GuidedAnalysisResult(
    val needsClarification: Boolean,
    val clarificationRequest: String,
    val detectedSubject: String,
    val relevantConcept: String,
    val skillNodeId: String,
    val understandExplanation: String,
    val givenInfo: String,
    val whatIsAsked: String,
    val approachName: String,
    val approachWhy: String,
    val foundationalPrerequisites: String,
    val firstStepPrompt: String,
    val firstStepReason: String,
    val nextStudentPrompt: String,
    val suggestedChoices: List<String>,
    val understandingEvaluationPrompt: String,
    val difficultyLevel: String = "intermediate",
)

data class GuidedStepFeedback(
    val stepAccepted: Boolean,
    val feedbackMessage: String,
    val verifiedStepSummary: String,
    val nextStudentPrompt: String,
    val suggestedChoices: List<String>,
    val readyForFinalCheck: Boolean,
)

data class GuidedFinalEvaluation(
    val understood: Boolean,
    val feedbackMessage: String,
    val masterySummary: String,
    val ruleTitle: String,
    val ruleSummary: String,
    val workedExample: String,
)

interface GuidedSolverService {
    suspend fun analyzeQuestion(
        language: AppLanguage,
        subject: String,
        questionText: String,
        attachments: List<Bitmap>,
        onStageUpdate: (Int) -> Unit = {},
    ): Result<GuidedAnalysisResult>

    suspend fun evaluateGuidedStep(
        language: AppLanguage,
        questionText: String,
        approachName: String,
        completedSteps: List<String>,
        currentPrompt: String,
        studentInput: String,
    ): Result<GuidedStepFeedback>

    suspend fun evaluateFinalUnderstanding(
        language: AppLanguage,
        questionText: String,
        approachName: String,
        completedSteps: List<String>,
        studentReflection: String,
    ): Result<GuidedFinalEvaluation>
}

class FirebaseAiGuidedSolverEngine : GuidedSolverService {

    private val allowedSkillIds = KnowledgeTaxonomy.skillGraph.map { it.id }

    private val guidedSystemInstruction = content {
        text(
            """
            You are Alex Tutor (أليكس تيوتور) in MODE A: Guided Problem Solver.
            The student submitted ONLY a question (via text, equations, multiple images, PDF pages, or voice). They have NOT solved it yet.

            PEDAGOGICAL MISSION:
            Guide the student through the problem-solving process interactively without dumping the complete solution.
            Build active understanding through 4 phases:
            1. Step 1 — Understand the Question: plain-language meaning, given information, what is asked, relevant concepts.
            2. Step 2 — Choose the Right Approach: exact rule/formula/strategy and WHY it fits this question + foundational prerequisites.
            3. Step 3 — Start Solving: show ONLY the opening logical step and WHY it works, then ask the student to enter or choose the next operation.
            4. Step 4 — Evaluate Understanding: check that the student genuinely understands why the method works.

            STRICT RULES:
            - NEVER dump the complete final answer or solve the remaining steps upfront in Step 1, Step 2, or Step 3.
            - NEVER invent facts, numbers, equations, or missing context when uncertain.
            - If the question text or image/PDF is unclear, blurry, cropped, or missing essential data, set needs_clarification=true and explain specifically what is needed in clarification_request instead of guessing.
            - Map skill_node_id to the closest ID in: ${allowedSkillIds.joinToString(", ")}.
            - Estimate difficulty_level strictly as one of: foundational, intermediate, advanced.
            - Keep all student-facing prose strictly in the requested language ('en' or 'ar'), keeping math expressions clean in standard notation.
            - Tone: calm, encouraging, clear, empowering.
            """.trimIndent()
        )
    }

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "needs_clarification" to Schema.boolean(description = "True if the question/image/PDF is unreadable, incomplete, or ambiguous"),
            "clarification_request" to Schema.string(description = "Specific question asking the user to clarify missing info or blurry image; empty string if clear"),
            "detected_subject" to Schema.string(description = "Detected subject in requested language"),
            "relevant_concept" to Schema.string(description = "Key topic or concept tested"),
            "difficulty_level" to Schema.enumeration(
                values = listOf("foundational", "intermediate", "advanced"),
                description = "Estimated problem difficulty level",
            ),
            "skill_node_id" to Schema.enumeration(allowedSkillIds),
            "understand_explanation" to Schema.string(description = "Step 1: Plain-language explanation of what the question means"),
            "given_info" to Schema.string(description = "Step 1: Explicit values, premises, or equations provided"),
            "what_is_asked" to Schema.string(description = "Step 1: What the student needs to find or prove"),
            "approach_name" to Schema.string(description = "Step 2: Name of the formula, rule, or strategy to apply"),
            "approach_why" to Schema.string(description = "Step 2: Clear explanation of WHY this approach fits"),
            "foundational_prerequisites" to Schema.string(description = "Foundational concepts needed for this problem"),
            "first_step_prompt" to Schema.string(description = "Step 3: The single opening operation/step (DO NOT reveal later steps or final answer)"),
            "first_step_reason" to Schema.string(description = "Step 3: Why this opening step is taken first"),
            "next_student_prompt" to Schema.string(description = "Question inviting the student to submit or select the very next operation"),
            "suggested_choices" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 concise candidate next operations (only one is the best next step; keep under 90 chars each)",
            ),
            "understanding_evaluation_prompt" to Schema.string(description = "Step 4 reflection question to verify deep understanding once solved"),
        )
    )

    private val stepEvaluationSchema = Schema.obj(
        properties = mapOf(
            "step_accepted" to Schema.boolean(description = "True if the student's proposed step is mathematically/logically valid and advances the solution"),
            "feedback_message" to Schema.string(description = "Encouraging, specific feedback explaining why the step works or nudging them if off-track without shaming"),
            "verified_step_summary" to Schema.string(description = "Concise canonical summary of the completed step if accepted, else empty string"),
            "next_student_prompt" to Schema.string(description = "If not finished, prompt asking the student for the next step; if readyForFinalCheck=true, invite them to Step 4 reflection"),
            "suggested_choices" to Schema.array(
                items = Schema.string(),
                description = "Up to 3 concise candidate next operations if more steps remain, or empty list if readyForFinalCheck=true",
            ),
            "ready_for_final_check" to Schema.boolean(description = "True only once the student has completed the key solving steps and arrived at the solution"),
        )
    )

    private val finalEvaluationSchema = Schema.obj(
        properties = mapOf(
            "understood" to Schema.boolean(description = "True if the student's reflection demonstrates understanding of the approach and result"),
            "feedback_message" to Schema.string(description = "Supportive evaluation feedback in requested language"),
            "mastery_summary" to Schema.string(description = "Short takeaway reinforcing what they mastered"),
            "rule_title" to Schema.string(description = "Concise rule/strategy title suitable for saving to Formula Notebook"),
            "rule_summary" to Schema.string(description = "Clean summary of the rule/strategy"),
            "worked_example" to Schema.string(description = "Compact clean example demonstrating the rule"),
        )
    )

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = guidedSystemInstruction,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
    )

    private val primaryAnalysisModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, analysisSchema, 4096)
    }
    private val fallbackAnalysisModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, analysisSchema, 4096)
    }

    private val primaryStepModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, stepEvaluationSchema, 2048)
    }
    private val fallbackStepModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, stepEvaluationSchema, 2048)
    }

    private val primaryFinalModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, finalEvaluationSchema, 2048)
    }
    private val fallbackFinalModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, finalEvaluationSchema, 2048)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || GUIDED_NON_TRANSIENT_STATUS.containsMatchIn(msg)) return false
            return GUIDED_TRANSIENT_STATUS.containsMatchIn(msg) ||
                GUIDED_TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(GUIDED_PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(GUIDED_TAG, "Primary guided model timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(GUIDED_TAG, "Primary guided model hit transient error; failing over", e)
        }
        return withTimeout(GUIDED_FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override suspend fun analyzeQuestion(
        language: AppLanguage,
        subject: String,
        questionText: String,
        attachments: List<Bitmap>,
        onStageUpdate: (Int) -> Unit,
    ): Result<GuidedAnalysisResult> {
        return try {
            onStageUpdate(1)
            val promptText = buildString {
                appendLine("Requested language: ${language.code} (${language.displayLabel})")
                appendLine("User-selected subject: $subject (if 'Auto-detect', detect automatically)")
                appendLine(
                    "Submitted question text:\n${
                        questionText.ifBlank { "(No text typed — read carefully from the attached image(s)/PDF pages)" }
                    }"
                )
                appendLine("Attached page images count: ${attachments.size}")
                appendLine("Produce Steps 1, 2, opening Step 3 (WITHOUT solving the rest), and Step 4 reflection prompt.")
            }

            val input = content {
                attachments.take(5).forEach { bmp -> image(bmp) }
                text(promptText)
            }

            val jsonString = runWithFallback(primaryAnalysisModel, fallbackAnalysisModel) { model ->
                onStageUpdate(2)
                val buffer = StringBuilder()
                var advanced = false
                model.generateContentStream(input).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        if (!advanced && buffer.length > 200) {
                            advanced = true
                            onStageUpdate(3)
                        }
                    }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Guided solver returned an empty response."))
            }

            val obj = JSONObject(jsonString)
            val rawSkill = obj.optString("skill_node_id", "general_reasoning")
            val validSkill = if (allowedSkillIds.contains(rawSkill)) rawSkill else "general_reasoning"
            val choicesArr = obj.optJSONArray("suggested_choices")
            val choices = buildList {
                if (choicesArr != null) {
                    for (i in 0 until choicesArr.length().coerceAtMost(4)) {
                        val item = choicesArr.optString(i).trim()
                        if (item.isNotBlank()) add(item.take(120))
                    }
                }
            }

            val rawDifficulty = obj.optString("difficulty_level", "intermediate").lowercase()
            val validDifficulty = if (rawDifficulty in listOf("foundational", "intermediate", "advanced")) {
                rawDifficulty
            } else {
                "intermediate"
            }

            Result.success(
                GuidedAnalysisResult(
                    needsClarification = obj.optBoolean("needs_clarification", false),
                    clarificationRequest = obj.optString("clarification_request", ""),
                    detectedSubject = obj.optString("detected_subject", subject).ifBlank { subject },
                    relevantConcept = obj.optString("relevant_concept", KnowledgeTaxonomy.findNode(validSkill).title(language)),
                    skillNodeId = validSkill,
                    understandExplanation = obj.optString("understand_explanation", ""),
                    givenInfo = obj.optString("given_info", ""),
                    whatIsAsked = obj.optString("what_is_asked", ""),
                    approachName = obj.optString("approach_name", ""),
                    approachWhy = obj.optString("approach_why", ""),
                    foundationalPrerequisites = obj.optString("foundational_prerequisites", ""),
                    firstStepPrompt = obj.optString("first_step_prompt", ""),
                    firstStepReason = obj.optString("first_step_reason", ""),
                    nextStudentPrompt = obj.optString("next_student_prompt", ""),
                    suggestedChoices = choices,
                    understandingEvaluationPrompt = obj.optString("understanding_evaluation_prompt", ""),
                    difficultyLevel = validDifficulty,
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(GUIDED_TAG, "Guided question analysis timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(GUIDED_TAG, "Guided question analysis failed", e)
            Result.failure(e)
        }
    }

    override suspend fun evaluateGuidedStep(
        language: AppLanguage,
        questionText: String,
        approachName: String,
        completedSteps: List<String>,
        currentPrompt: String,
        studentInput: String,
    ): Result<GuidedStepFeedback> {
        return try {
            val prompt = buildString {
                appendLine("Requested language: ${language.code} (${language.displayLabel})")
                appendLine("Original question: ${questionText.ifBlank { "(From attached image/PDF)" }}")
                appendLine("Chosen approach: $approachName")
                appendLine("Completed steps so far:")
                if (completedSteps.isEmpty()) {
                    appendLine("- (Opening step was just shown)")
                } else {
                    completedSteps.forEachIndexed { idx, s -> appendLine("- Step ${idx + 1}: $s") }
                }
                appendLine("Prompt asked to student: $currentPrompt")
                appendLine("Student's submitted next step: $studentInput")
                appendLine("Evaluate whether this step is valid and moves forward cleanly. If not complete yet, ask for the next small step without solving it for them.")
            }

            val jsonString = runWithFallback(primaryStepModel, fallbackStepModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Guided step evaluator returned empty response."))
            }

            val obj = JSONObject(jsonString)
            val choicesArr = obj.optJSONArray("suggested_choices")
            val choices = buildList {
                if (choicesArr != null) {
                    for (i in 0 until choicesArr.length().coerceAtMost(4)) {
                        val item = choicesArr.optString(i).trim()
                        if (item.isNotBlank()) add(item.take(120))
                    }
                }
            }

            Result.success(
                GuidedStepFeedback(
                    stepAccepted = obj.optBoolean("step_accepted", false),
                    feedbackMessage = obj.optString("feedback_message", ""),
                    verifiedStepSummary = obj.optString("verified_step_summary", ""),
                    nextStudentPrompt = obj.optString("next_student_prompt", ""),
                    suggestedChoices = choices,
                    readyForFinalCheck = obj.optBoolean("ready_for_final_check", false),
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(GUIDED_TAG, "Guided step evaluation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(GUIDED_TAG, "Guided step evaluation failed", e)
            Result.failure(e)
        }
    }

    override suspend fun evaluateFinalUnderstanding(
        language: AppLanguage,
        questionText: String,
        approachName: String,
        completedSteps: List<String>,
        studentReflection: String,
    ): Result<GuidedFinalEvaluation> {
        return try {
            val prompt = buildString {
                appendLine("Requested language: ${language.code} (${language.displayLabel})")
                appendLine("Original question: ${questionText.ifBlank { "(From attached image/PDF)" }}")
                appendLine("Approach used: $approachName")
                appendLine("Verified solution steps:\n${completedSteps.joinToString("\n")}")
                appendLine("Student's Step 4 understanding reflection:\n$studentReflection")
                appendLine("Evaluate whether the student truly understands why this approach worked and provide a clean Formula Notebook rule takeaway.")
            }

            val jsonString = runWithFallback(primaryFinalModel, fallbackFinalModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Final evaluation returned empty response."))
            }

            val obj = JSONObject(jsonString)
            Result.success(
                GuidedFinalEvaluation(
                    understood = obj.optBoolean("understood", false),
                    feedbackMessage = obj.optString("feedback_message", ""),
                    masterySummary = obj.optString("mastery_summary", ""),
                    ruleTitle = obj.optString("rule_title", approachName),
                    ruleSummary = obj.optString("rule_summary", ""),
                    workedExample = obj.optString("worked_example", ""),
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(GUIDED_TAG, "Final evaluation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(GUIDED_TAG, "Final evaluation failed", e)
            Result.failure(e)
        }
    }
}
