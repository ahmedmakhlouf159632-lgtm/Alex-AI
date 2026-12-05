package com.example.ai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.ai.type.ThinkingLevel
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
    val timestamp: Long = System.currentTimeMillis()
)

class AiChatViewModel : ViewModel() {
    private val _selectedModel = MutableStateFlow(TutorChatModel.HYDROGEN)
    val selectedModel: StateFlow<TutorChatModel> = _selectedModel.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                sender = "model",
                text = "Hello! I am your Alex AI Tutor. Ask me any question, request a concept explanation, or get step-by-step guidance!"
            )
        )
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun selectModel(model: TutorChatModel) {
        _selectedModel.value = model
    }

    fun sendMessage(userPrompt: String) {
        if (userPrompt.isBlank()) return
        val userMsg = ChatMessage(sender = "user", text = userPrompt)
        _messages.value = _messages.value + userMsg

        viewModelScope.launch {
            _isLoading.value = true
            try {
                val modelConfig = _selectedModel.value
                val generativeModel = Firebase.ai.generativeModel(
                    modelName = modelConfig.modelName,
                    systemInstruction = content {
                        text("You are Alex, an expert AI personal tutor for the Reverse-Gap tutoring system. Your purpose is to guide students by identifying their missing concepts and helping them solve math, science, and logic problems step by step without just giving away answers.")
                    },
                    generationConfig = generationConfig {
                        thinkingConfig = thinkingConfig {
                            thinkingLevel = modelConfig.thinkingLevel
                        }
                    }
                )

                val history = _messages.value.dropLast(1).map {
                    content(it.sender) { text(it.text) }
                }

                val chat = generativeModel.startChat(
                    history = history
                )

                val responseBuilder = StringBuilder()
                val placeholderId = java.util.UUID.randomUUID().toString()
                val modelPlaceholder = ChatMessage(id = placeholderId, sender = "model", text = "")
                _messages.value = _messages.value + modelPlaceholder

                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        responseBuilder.append(delta)
                        val currentText = responseBuilder.toString()
                        _messages.value = _messages.value.map { msg ->
                            if (msg.id == placeholderId) msg.copy(text = currentText) else msg
                        }
                    }
                }
            } catch (e: Exception) {
                val errorMsg = ChatMessage(sender = "model", text = "Sorry, I encountered an error: ${e.localizedMessage ?: "Unknown error"}")
                _messages.value = _messages.value + errorMsg
            } finally {
                _isLoading.value = false
            }
        }
    }
}
