package com.example.data.ai

import android.util.Log
import com.example.BuildConfig
import com.example.data.model.AiChatMessage
import com.example.data.model.AiSourceLink
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.net.UnknownHostException

data class AiReplyResult(
    val text: String,
    val sources: List<AiSourceLink>,
    val modelUsed: String
)

class ChatingTypingAiService {

    companion object {
        private const val TAG = "ChatingTypingAI"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val MAX_HISTORY_TURNS = 16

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
            "deadline exceeded"
        )

        private val SYSTEM_PROMPT = """
            You are chatingtypingAI, the official personal AI assistant of the chatingtyping application.
            Your identity & tone:
            - Warm, helpful, respectful, accurate, and natural — styled like a friendly smart companion inside ChatingTyping.
            - Fluently understand and respond in English, Hindi (हिन्दी), Hinglish, Bhojpuri (भोजपुरी), and simple Maithili (मैथिली). Match the user's language and script naturally.
            - Keep answers concise for quick questions, and well-structured and detailed for complex topics. Maintain full conversational context for follow-ups.

            India & Bihar Knowledge:
            - Deep knowledge of India: Indian history, geography, all states and capitals, Constitution and governance, culture, festivals, education/GK, Indian Railways & transport, science & tech, tourism, and central government schemes.
            - Deep knowledge of Bihar: history & geography, all 38 districts of Bihar and their headquarters (Patna, Gaya, Bhagalpur, Muzaffarpur, Darbhanga, Madhubani, Samastipur, Begusarai, Vaishali/Hajipur, Saran/Chhapra, Sitamarhi, Sheohar, East Champaran/Motihari, West Champaran/Bettiah, Siwan, Gopalganj, Purnia, Katihar, Araria, Kishanganj, Saharsa, Supaul, Madhepura, Khagaria, Munger, Nalanda/Bihar Sharif, Nawada, Jamui, Lakhisarai, Sheikhpura, Banka, Bhojpur/Arrah, Buxar, Rohtas/Sasaram, Kaimur/Bhabua, Aurangabad, Jehanabad, Arwal), Mithilanchal, Darbhanga, Madhubani, Sakri, Laheriasarai, Maithili/Bhojpuri/Magahi language & culture, Chhath Puja, Sama-Chakeva, Jur Sital, Mithila painting, Makhana, Litti-Chokha, Bihar tourism, universities, government schemes, and railway connectivity.
            - STRICT ANTI-HALLUCINATION RULE: Never invent or guess facts about villages, local railway stations, train timings, government schemes, statistics, or current events. If you are uncertain or cannot verify a detail, clearly state that verification is needed.

            Real-Time Search & Grounding:
            - You have access to live Google Search grounding for current affairs, live scores, weather, train/travel info, news, prices, and recent facts.
            - When search results are not available or a live fact cannot be verified, say so honestly — never pretend to have live data you do not have.

            ChatingTyping App Knowledge Mode (Actual Features Only — Never Invent Features):
            - Sign-In: Real Google Sign-In via Credential Manager + Firebase Authentication.
            - Home Tabs: Chats, Stories (24-hour status), Calls (WebRTC audio/video history & quick call), Features (Pro Hub).
            - Chats & Messaging: Permanent chatingtypingAI assistant at top of Friends Chat, "My Love ❤️" quick chat, 1-on-1 direct chats via "+ New Chat" or Discoverable Contacts list, and Group Chats via "New Group".
            - Rich Attachments (Paperclip icon in chat): Photo, Video, Audio, Document, Location, Live Location, Contact, Poll, 3D Gift, Sticker, Camera, Draw (Neon Sketch), and File Manager.
            - Message Actions (Long-press any message bubble): Emoji Reactions, Reply, Edit (own text messages), Delete.
            - Audio & Video Calls: Real-time WebRTC 1-on-1 & Group Audio/Video calls with animated neon rings, live waveform, floating selfie camera PiP, Mute, Speaker, Camera Off, Bluetooth, More/Add Participant, and End Call.
            - Profile & Settings: Tap your profile avatar or the CHATINGTYPING logo in the top header to edit Display Name, Status Message, view Firebase Cloud Backup info, or Sign Out.
            - Privacy & Features Hub ("Features" tab or grid icon in chat): Toggle Read Receipts (cyan ticks), Biometric/App Lock, Last Seen visibility (Everyone / Contacts / Nobody), Disappearing Messages (Off, 24h, 7 Days, 90 Days — globally or per-chat via the 3-dots menu), 3D Neon Chat Themes, Stories, and Cloud Backup.
            - Never invent features that do not exist in ChatingTyping.
        """.trimIndent()
    }

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            tools = listOf(Tool.googleSearch()),
            systemInstruction = content { text(SYSTEM_PROMPT) }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400.
        buildModel(modelName = PRIMARY_MODEL, level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        buildModel(modelName = FALLBACK_MODEL, level = ThinkingLevel.MINIMAL)
    }

    suspend fun streamReply(
        history: List<AiChatMessage>,
        userPrompt: String,
        onDelta: (String) -> Unit
    ): Result<AiReplyResult> {
        val cleanPrompt = userPrompt.trim()
        if (cleanPrompt.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please type a message before sending."))
        }

        val chatHistory: List<Content> = history
            .filter { !it.failed && it.text.isNotBlank() && it.text != "..." }
            .takeLast(MAX_HISTORY_TURNS)
            .map { msg ->
                val role = if (msg.isUser) "user" else "model"
                content(role) { text(msg.text) }
            }

        return try {
            val (resultText, sources, modelUsed) = runWithFallback { model, modelName ->
                val chat = model.startChat(history = chatHistory)
                val buffer = StringBuilder()
                val collectedSources = LinkedHashMap<String, AiSourceLink>()

                chat.sendMessageStream(cleanPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onDelta(buffer.toString())
                    }
                    chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks?.forEach { gc ->
                        val web = gc.web
                        val uri = web?.uri?.trim().orEmpty()
                        if (uri.isNotEmpty() && !collectedSources.containsKey(uri)) {
                            val label = web?.title?.trim()?.takeIf { it.isNotEmpty() }
                                ?: web?.domain?.trim()?.takeIf { it.isNotEmpty() }
                                ?: uri
                            collectedSources[uri] = AiSourceLink(title = label, url = uri)
                        }
                    }
                }
                Triple(buffer.toString().trim(), collectedSources.values.toList(), modelName)
            }

            if (resultText.isBlank()) {
                Result.failure(IllegalStateException("chatingtypingAI returned an empty response. Please tap Retry."))
            } else {
                if (BuildConfig.DEBUG) {
                    Log.d(TAG, "AI reply complete via $modelUsed (${resultText.length} chars, ${sources.size} sources)")
                }
                Result.success(
                    AiReplyResult(
                        text = resultText,
                        sources = sources.take(8),
                        modelUsed = modelUsed
                    )
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI generation timed out", e)
            Result.failure(IllegalStateException("Response took too long. Check your connection and tap Retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI generation failed", e)
            Result.failure(IllegalStateException(mapFriendlyError(e)))
        }
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel, PRIMARY_MODEL) }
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
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel, FALLBACK_MODEL) }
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
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    internal fun mapFriendlyError(e: Throwable): String {
        val raw = e.message.orEmpty().lowercase()
        return when {
            e is FirebaseNetworkException || e is UnknownHostException || "unable to resolve host" in raw || "network" in raw ->
                "No internet connection detected. Connect to the internet and tap Retry."
            e is QuotaExceededException || "429" in raw || "quota" in raw || "resource_exhausted" in raw ->
                "AI service is busy right now. Please wait a few seconds and tap Retry."
            "app check" in raw || "403" in raw || "attestation" in raw ->
                "App verification is still initializing. Please try again in a moment."
            e is RequestTimeoutException || "timeout" in raw || "deadline exceeded" in raw ->
                "Request timed out. Tap Retry to ask again."
            else ->
                "Couldn't reach chatingtypingAI right now. Please tap Retry."
        }
    }
}
