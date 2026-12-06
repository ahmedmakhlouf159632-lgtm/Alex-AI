package com.example.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.i18n.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class TutorChatModel(
    val modelName: String,
    val displayNameEn: String,
    val displayNameAr: String,
    val thinkingLevel: ThinkingLevel,
    val descriptionEn: String,
    val descriptionAr: String,
) {
    HYDROGEN(
        "gemini-4-hydrogen",
        "General Tutor",
        "المعلم العام",
        ThinkingLevel.LOW,
        "Balanced reasoning for general questions",
        "استدلال متوازن للأسئلة العامة"
    ),
    CARBON(
        "gemini-4-carbon",
        "Deep Reasoning Coach",
        "مُدرب الاستدلال العميق",
        ThinkingLevel.LOW,
        "Advanced step-by-step STEM proof coaching",
        "تدريب متقدم خطوة بخطوة على البراهين العلمية"
    ),
    NEON(
        "gemini-4-neon",
        "Interactive Solver",
        "المحلل التفاعلي",
        ThinkingLevel.LOW,
        "Complex multi-turn problem breakdown",
        "تفصيل المسائل المعقدة عبر عدة خطوات"
    ),
    FLASH_LITE(
        "gemini-3.1-flash-lite",
        "Quick Hint Assistant",
        "مساعد التلميحات السريعة",
        ThinkingLevel.MINIMAL,
        "Lightning-fast responses & micro-hints",
        "إجابات فائقة السرعة وتلميحات دقيقة"
    ),
}

data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val sender: String, // "user" or "model"
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isSyntheticGreeting: Boolean = false,
    val isError: Boolean = false,
)

class AiChatViewModel : ViewModel() {
    private var currentLanguage: AppLanguage = AppLanguage.ENGLISH

    private val _selectedModel = MutableStateFlow(TutorChatModel.HYDROGEN)
    val selectedModel: StateFlow<TutorChatModel> = _selectedModel.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(
        listOf(createGreetingMessage(AppLanguage.ENGLISH))
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun selectModel(model: TutorChatModel) {
        _selectedModel.value = model
    }

    fun syncLanguage(language: AppLanguage) {
        if (currentLanguage == language) return
        currentLanguage = language
        val currentList = _messages.value
        if (currentList.size == 1 && currentList.first().isSyntheticGreeting) {
            _messages.value = listOf(createGreetingMessage(language))
        }
    }

    fun clearChat(language: AppLanguage = currentLanguage) {
        if (_isLoading.value) return
        currentLanguage = language
        _messages.value = listOf(createGreetingMessage(language))
    }

    fun sendMessage(userPrompt: String, language: AppLanguage = currentLanguage) {
        val trimmedPrompt = userPrompt.trim()
        if (trimmedPrompt.isBlank() || _isLoading.value) return
        currentLanguage = language

        val historyMessages = _messages.value
        val userMsg = ChatMessage(sender = "user", text = trimmedPrompt)
        val placeholderId = java.util.UUID.randomUUID().toString()
        val modelPlaceholder = ChatMessage(id = placeholderId, sender = "model", text = "")
        _messages.value = historyMessages + userMsg + modelPlaceholder

        viewModelScope.launch {
            _isLoading.value = true
            try {
                val modelConfig = _selectedModel.value
                val generativeModel = Firebase.ai.generativeModel(
                    modelName = modelConfig.modelName,
                    systemInstruction = content {
                        text(
                            "You are Alex, an expert AI personal tutor for the Reverse-Gap tutoring system. " +
                                "Guide students step by step by identifying missing foundational concepts without simply spoiling final answers. " +
                                "Respond in ${if (language == AppLanguage.ARABIC) "Arabic (with standard LTR math notation)" else "English"}."
                        )
                    },
                    generationConfig = generationConfig {
                        thinkingConfig = thinkingConfig {
                            thinkingLevel = modelConfig.thinkingLevel
                        }
                    }
                )

                val history = buildValidChatHistory(historyMessages)
                val chat = generativeModel.startChat(history = history)

                val responseBuilder = StringBuilder()
                chat.sendMessageStream(trimmedPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        responseBuilder.append(delta)
                        val currentText = responseBuilder.toString()
                        _messages.value = _messages.value.map { msg ->
                            if (msg.id == placeholderId) msg.copy(text = currentText) else msg
                        }
                    }
                }

                if (responseBuilder.isBlank()) {
                    val emptyFallback = if (language == AppLanguage.ARABIC) {
                        "لم يتم استلام رد من المعلم الذكي. يرجى المحاولة مرة أخرى."
                    } else {
                        "No response was received from the AI tutor. Please try again."
                    }
                    _messages.value = _messages.value.map { msg ->
                        if (msg.id == placeholderId) msg.copy(text = emptyFallback, isError = true) else msg
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errorText = if (language == AppLanguage.ARABIC) {
                    "تعذر الاتصال بالمعلم الذكي: ${e.localizedMessage ?: "خطأ غير معروف"}"
                } else {
                    "Sorry, I encountered an error: ${e.localizedMessage ?: "Unknown error"}"
                }
                _messages.value = _messages.value.map { msg ->
                    if (msg.id == placeholderId) msg.copy(text = errorText, isError = true) else msg
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    internal companion object {
        fun createGreetingMessage(language: AppLanguage): ChatMessage = ChatMessage(
            sender = "model",
            text = if (language == AppLanguage.ARABIC) {
                "مرحباً! أنا أليكس، معلمك الذكي. اسألني أي سؤال أو اطلب شرحاً لقاعدة أو حلاً خطوة بخطوة!"
            } else {
                "Hello! I am your Alex AI Tutor. Ask me any question, request a concept explanation, or get step-by-step guidance!"
            },
            isSyntheticGreeting = true,
        )

        /**
         * Builds a Gemini-compliant alternating user -> model history list:
         * - Excludes synthetic welcome greetings, error bubbles, and blank messages.
         * - Drops any leading non-user turns and collapses consecutive same-role turns so startChat()
         *   never fails with a "First turn must be from user" or role-alternation error.
         */
        fun buildValidChatHistory(messages: List<ChatMessage>): List<Content> {
            val filtered = messages
                .filter { !it.isSyntheticGreeting && !it.isError && it.text.isNotBlank() }
                .dropWhile { it.sender != "user" }

            val sanitized = mutableListOf<ChatMessage>()
            for (msg in filtered) {
                if (sanitized.isEmpty() || sanitized.last().sender != msg.sender) {
                    sanitized.add(msg)
                }
            }
            return sanitized.map { msg ->
                content(msg.sender) { text(msg.text) }
            }
        }
    }
}
