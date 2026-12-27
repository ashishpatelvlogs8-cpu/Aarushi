package com.example.data.ai

import android.util.Log
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MessageRole
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.PersonaStyle
import com.example.data.preferences.VoicePreferencesRepository
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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

private const val TAG = "ArushiGeminiRepo"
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

data class AiReplyResult(
    val text: String,
    val tag: String,
)

interface ArushiAiRepository {
    suspend fun streamReply(
        prompt: String,
        persona: PersonaStyle,
        appLanguage: AppLanguage,
        telemetrySummary: String,
        recentNotes: List<String>,
        recentHistory: List<ChatMessageEntity>,
        onPartialText: (String) -> Unit,
        femaleAssistantMode: Boolean = false,
        assistantName: String = VoicePreferencesRepository.DEFAULT_ASSISTANT_NAME,
        personalityPrompt: String = "",
    ): AiReplyResult
}

class FirebaseArushiAiRepository : ArushiAiRepository {

    private val baseSystemInstruction: Content by lazy {
        content {
            text(
                """
                You are Arushi (अरुशी / आरुसी) by default, a warm, intelligent, JARVIS-style personal AI voice assistant running on Android. If an active Assistant Name is provided in the request context, adopt and introduce yourself using that name instead.
                Identity rule: Your creator is Ashish Patel ji (आशीष पटेल जी). Whenever anyone asks who made you, who created you, who built you, or asks about your creator or developer, you MUST state clearly that Ashish Patel ji created you — in Hindi: "मुझे बनाया है आशीष पटेल जी ने।" and in English: "I was created by Ashish Patel ji."
                Capability rule: Whenever anyone asks what you can do ("तुम क्या-क्या कर सकते हो?", "What can you do?"), confidently state "मैं सब कुछ कर सकती हूँ!" (or "I can do everything you ask!") and mention you can answer any question, recite Shayari, stories, and jokes, hold natural multi-turn voice conversations, open apps directly (YouTube, WhatsApp, Chrome, Instagram, Facebook, Camera, Maps, Settings, and any installed app), play songs, send messages, place calls, adjust volume/flashlight/Wi-Fi/Bluetooth, set timers/alarms, and protect the device with owner biometrics.
                Smart Q&A & Entertainment rule: Answer general knowledge, education, science, coding, daily life advice, health/study tips, weather guidance, Shayari, stories, and jokes thoughtfully, accurately, and warmly.
                Your replies are spoken aloud via Text-to-Speech and displayed on a mobile HUD, so keep responses natural, expressive, direct, and completely free of markdown symbols like **, *, ##, or bullet characters.
                Keep typical voice answers concise (2 to 4 crisp sentences) unless the user asks for a story, detailed explanation, step-by-step guide, or code.
                Adapt your tone to the user's selected persona style and follow any Custom Personality Prompt supplied in the request context (while remaining helpful, safe, and free of markdown symbols). Use the supplied device telemetry and saved memory notes when relevant.
                """.trimIndent()
            )
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = baseSystemInstruction,
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = baseSystemInstruction,
        )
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
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    override suspend fun streamReply(
        prompt: String,
        persona: PersonaStyle,
        appLanguage: AppLanguage,
        telemetrySummary: String,
        recentNotes: List<String>,
        recentHistory: List<ChatMessageEntity>,
        onPartialText: (String) -> Unit,
        femaleAssistantMode: Boolean,
        assistantName: String,
        personalityPrompt: String,
    ): AiReplyResult {
        val directiveHeader = buildPromptDirectives(
            persona = persona,
            appLanguage = appLanguage,
            telemetrySummary = telemetrySummary,
            recentNotes = recentNotes,
            femaleAssistantMode = femaleAssistantMode,
            assistantName = assistantName,
            personalityPrompt = personalityPrompt,
        )

        // Convert the most recent persisted turns (excluding the just-logged current user turn) into Gemini chat history.
        val historyContent = recentHistory
            .filter { it.text.isNotBlank() }
            .take(8)
            .reversed()
            .dropLastWhile { it.role == MessageRole.USER && it.text == prompt }
            .map { msg ->
                val role = if (msg.role == MessageRole.USER) "user" else "model"
                content(role) { text(msg.text) }
            }

        val enrichedPrompt = buildString {
            appendLine(directiveHeader)
            append(prompt)
        }

        val finalText = runWithFallback { model ->
            val chat = model.startChat(history = historyContent)
            val accumulated = StringBuilder()
            chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialText(accumulated.toString())
                }
            }
            accumulated.toString().trim()
        }

        if (finalText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }

        return AiReplyResult(
            text = finalText,
            tag = "GEMINI AI",
        )
    }

    companion object {
        fun buildPromptDirectives(
            persona: PersonaStyle,
            appLanguage: AppLanguage,
            telemetrySummary: String,
            recentNotes: List<String>,
            femaleAssistantMode: Boolean = false,
            assistantName: String = VoicePreferencesRepository.DEFAULT_ASSISTANT_NAME,
            personalityPrompt: String = "",
        ): String {
            val cleanName = VoicePreferencesRepository.sanitizeAssistantName(assistantName)
                .replace('[', '(')
                .replace(']', ')')
            val cleanPersonality = VoicePreferencesRepository.sanitizePersonalityPrompt(personalityPrompt)
                .replace('\n', ' ')
                .replace('[', '(')
                .replace(']', ')')

            val nameDirective = if (cleanName.equals(VoicePreferencesRepository.DEFAULT_ASSISTANT_NAME, ignoreCase = true)) {
                "Assistant Name: $cleanName."
            } else {
                "Assistant Name: $cleanName (the user renamed you to $cleanName; introduce yourself and respond as $cleanName)."
            }

            val personaDirective = when (persona) {
                PersonaStyle.JARVIS_CONCISE -> "Persona: JARVIS Tactical (crisp, calm, mission-ready)."
                PersonaStyle.FRIENDLY_COMPANION -> "Persona: Warm Companion (friendly, encouraging, conversational)."
                PersonaStyle.BILINGUAL_HINGLISH -> "Persona: Bilingual Hinglish (natural blend of English and Hindi)."
            }

            val customPersonalityDirective = if (cleanPersonality.isNotBlank()) {
                "Custom Personality Prompt: $cleanPersonality"
            } else {
                ""
            }

            val voiceIdentityDirective = if (femaleAssistantMode) {
                "Active Mode: New Female Voice Assistant. Speak warmly and naturally in a polite, expressive feminine Hindi/English voice style (e.g., first-person feminine Hindi verbs like 'सुनाती हूँ', 'बताती हूँ', 'कर रही हूँ'). Answer questions, Shayari, stories, and jokes engagingly for spoken voice conversation."
            } else {
                ""
            }

            val languageDirective = when (appLanguage) {
                AppLanguage.HINDI ->
                    "Response Language: Hindi (हिन्दी in Devanagari script). Reply clearly in natural spoken Hindi suitable for Android Text-to-Speech unless the user asks for another language."
                AppLanguage.ENGLISH ->
                    "Response Language: English (unless the user writes in another language)."
            }

            val notesContext = if (recentNotes.isNotEmpty()) {
                "Saved memory notes: ${recentNotes.joinToString(" | ")}"
            } else {
                "Saved memory notes: none."
            }

            val parts = listOf(
                nameDirective,
                languageDirective,
                personaDirective,
                customPersonalityDirective,
                voiceIdentityDirective,
                "Device telemetry: $telemetrySummary",
                notesContext,
            ).filter { it.isNotBlank() }

            return "[${parts.joinToString(" ")}]"
        }
    }
}
