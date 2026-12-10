package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.example.data.AiCaptionSegment
import com.example.data.AiSceneSuggestion
import com.example.data.AiScriptResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private const val TAG = "AiVideoRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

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

class AiVideoRepository {

    private val captionSchema = Schema.obj(
        properties = mapOf(
            "captions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "startMs" to Schema.integer(description = "Start time in milliseconds"),
                        "endMs" to Schema.integer(description = "End time in milliseconds"),
                        "text" to Schema.string(description = "Short punchy subtitle line (max 6 words)"),
                        "highlight" to Schema.string(description = "Key emphasis word")
                    ),
                    optionalProperties = listOf("highlight")
                ),
                description = "Timed subtitle segments covering the video duration"
            )
        )
    )

    private val sceneAnalysisSchema = Schema.obj(
        properties = mapOf(
            "viralTitle" to Schema.string(description = "Catchy short video title in Spanish"),
            "recommendedHook" to Schema.string(description = "Opening 3-second text hook overlay"),
            "suggestedFilter" to Schema.enumeration(
                values = listOf("ORIGINAL", "WARM_SUN", "CYBERPUNK", "NOIR", "VHS_RETRO", "GOLDEN_HOUR", "FRESH_AIR", "VIVID"),
                description = "Best matching color filter preset"
            ),
            "suggestedEffect" to Schema.enumeration(
                values = listOf("NONE", "ZOOM_IN", "PULSE_BEAT", "SHAKE_CAM", "GLITCH_RGB", "FLASH_WHITE"),
                description = "Best matching dynamic motion effect"
            ),
            "suggestedPacing" to Schema.enumeration(
                values = listOf("NORMAL", "MONTAGE", "HERO", "BULLET", "FLASH_IN"),
                description = "Best speed curve preset"
            ),
            "musicMood" to Schema.string(description = "Recommended background music style and BPM"),
            "editingTips" to Schema.array(
                items = Schema.string(),
                description = "3 concise actionable editing tips in Spanish"
            )
        )
    )

    private val scriptSchema = Schema.obj(
        properties = mapOf(
            "hook" to Schema.string(description = "Attention-grabbing opening line (0-3s)"),
            "bodyLines" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 short spoken lines for the main video body"
            ),
            "callToAction" to Schema.string(description = "Strong closing CTA line"),
            "estimatedSeconds" to Schema.integer(description = "Estimated video duration in seconds")
        )
    )

    private fun buildTextConfig(level: ThinkingLevel, schema: Schema? = null) = generationConfig {
        if (schema != null) {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = 4096
        }
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildTextConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "Eres el director creativo y copiloto de edicion de video de CromoPro. " +
                        "Respondes siempre en espanol claro, practico y conciso, con consejos de edicion estilo CapCut " +
                        "(ritmo, hooks, transiciones, color, audio y retencion)."
                )
            }
        )
    }

    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTextConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "Eres el director creativo y copiloto de edicion de video de CromoPro. " +
                        "Respondes siempre en espanol claro, practico y conciso."
                )
            }
        )
    }

    private val primaryCaptionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildTextConfig(ThinkingLevel.LOW, captionSchema)
        )
    }

    private val fallbackCaptionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTextConfig(ThinkingLevel.MINIMAL, captionSchema)
        )
    }

    private val primaryAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildTextConfig(ThinkingLevel.LOW, sceneAnalysisSchema)
        )
    }

    private val fallbackAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTextConfig(ThinkingLevel.MINIMAL, sceneAnalysisSchema)
        )
    }

    private val primaryScriptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildTextConfig(ThinkingLevel.LOW, scriptSchema)
        )
    }

    private val fallbackScriptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTextConfig(ThinkingLevel.MINIMAL, scriptSchema)
        )
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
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
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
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
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateAutoCaptions(
        frames: List<Bitmap>,
        totalDurationMs: Long,
        spokenNotesOrLanguage: String
    ): List<AiCaptionSegment> {
        val safeDuration = totalDurationMs.coerceAtLeast(3000L)
        val prompt = content {
            frames.take(4).forEach { image(it) }
            text(
                "Genera subtitulos dinamicos estilo CapCut/Reels para un video de ${safeDuration}ms. " +
                    "Contexto o idioma del usuario: '$spokenNotesOrLanguage'. " +
                    "Divide los subtitulos en segmentos cortos (2 a 6 palabras) entre 0ms y ${safeDuration}ms sin superponerse."
            )
        }

        val jsonStr = runWithFallback(primaryCaptionModel, fallbackCaptionModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val root = JSONObject(jsonStr)
        val arr = root.getJSONArray("captions")
        val segments = mutableListOf<AiCaptionSegment>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val start = obj.getLong("startMs").coerceIn(0L, safeDuration - 300L)
            val end = obj.getLong("endMs").coerceIn(start + 300L, safeDuration)
            segments.add(
                AiCaptionSegment(
                    startMs = start,
                    endMs = end,
                    text = obj.getString("text"),
                    highlight = obj.optString("highlight", "")
                )
            )
        }
        return segments
    }

    suspend fun analyzeSceneFrames(
        frames: List<Bitmap>,
        projectTitle: String,
        totalDurationMs: Long
    ): AiSceneSuggestion {
        val prompt = content {
            frames.take(4).forEach { image(it) }
            text(
                "Analiza estos fotogramas del proyecto '$projectTitle' (${totalDurationMs / 1000}s). " +
                    "Recomienda un titulo viral, un hook de texto para los primeros 3 segundos, " +
                    "el mejor filtro, efecto, ritmo de velocidad, estilo musical y 3 consejos concretos de edicion."
            )
        }

        val jsonStr = runWithFallback(primaryAnalysisModel, fallbackAnalysisModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val obj = JSONObject(jsonStr)
        val tipsArr = obj.getJSONArray("editingTips")
        val tips = (0 until tipsArr.length()).map { tipsArr.getString(it) }

        return AiSceneSuggestion(
            viralTitle = obj.getString("viralTitle"),
            recommendedHook = obj.getString("recommendedHook"),
            suggestedFilter = obj.getString("suggestedFilter"),
            suggestedEffect = obj.getString("suggestedEffect"),
            suggestedPacing = obj.getString("suggestedPacing"),
            musicMood = obj.getString("musicMood"),
            editingTips = tips
        )
    }

    suspend fun generateViralScript(topic: String, style: String): AiScriptResult {
        val prompt = "Crea un guion corto para video vertical ($style) sobre: $topic. " +
            "Incluye un hook potente, 3 a 5 frases cortas para el cuerpo y un llamado a la accion final."

        val jsonStr = runWithFallback(primaryScriptModel, fallbackScriptModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val obj = JSONObject(jsonStr)
        val linesArr = obj.getJSONArray("bodyLines")
        val lines = (0 until linesArr.length()).map { linesArr.getString(it) }

        return AiScriptResult(
            hook = obj.getString("hook"),
            bodyLines = lines,
            callToAction = obj.getString("callToAction"),
            estimatedSeconds = obj.optInt("estimatedSeconds", 15)
        )
    }

    suspend fun generateAiVisualAsset(
        context: Context,
        prompt: String,
        prefix: String = "ai_asset"
    ): Pair<Bitmap, Uri> {
        val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
            val response = imageModel.generateContent(prompt)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException("El modelo no devolvio ninguna imagen.")
        }

        val savedUri = withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "ai_assets").apply { mkdirs() }
            val file = File(dir, "${prefix}_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            Uri.fromFile(file)
        }
        return bitmap to savedUri
    }

    suspend fun streamCopilotReply(
        history: List<Content>,
        userMessage: String,
        onPartialText: (String) -> Unit
    ): String {
        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString()
        }
    }
}
