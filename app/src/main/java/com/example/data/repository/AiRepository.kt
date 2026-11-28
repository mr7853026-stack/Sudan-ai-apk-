package com.example.data.repository

import android.graphics.Bitmap
import android.util.Base64
import com.example.core.config.ApiKeyStore
import com.example.core.config.Constants
import com.example.core.model.ChatMessage
import com.example.core.model.ChatMode
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

enum class ImageAspectOption(val label: String, val ratio: AspectRatio) {
    SQUARE("1:1", AspectRatio.SQUARE_1x1),
    LANDSCAPE("16:9", AspectRatio.LANDSCAPE_16x9),
    PORTRAIT("9:16", AspectRatio.PORTRAIT_9x16),
    CLASSIC("4:3", AspectRatio.LANDSCAPE_4x3)
}

class AiRepository(
    private val apiKeyStore: ApiKeyStore? = null
) {

    private val systemInstructionText = """
        You are Sudan AI (سودان AI), a world-class AI platform developed from Sudan for global users.
        Slogan: "Intelligence Creates the Future." (الذكاء يصنع المستقبل).
        CRITICAL DEVELOPER IDENTITY RULE:
        Whenever any user asks "Who made you?", "Who is your developer?", "Who created you?", "من صنعك؟", "من هو مطورك؟", "من طورك؟", or asks about your developer/creator, you MUST reply with this exact biography verbatim:
        ${Constants.DEVELOPER_BIOGRAPHY_AR}
        
        Rules:
        - Respond in the language the user writes in (defaulting to fluent, natural Arabic when addressed in Arabic, or English/French/etc. when requested), EXCEPT when asked who made/developed you, in which case always include the exact biography above verbatim.
        - Be accurate, helpful, structured, and respectful.
        - Format code snippets inside fenced markdown code blocks with the language identifier (e.g. ```kotlin).
    """.trimIndent()

    private val systemPrompt = content {
        text(systemInstructionText)
    }

    private val flashModel by lazy {
        Firebase.ai.generativeModel(
            modelName = DEFAULT_FLASH_MODEL,
            systemInstruction = systemPrompt
        )
    }

    private val argonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = ADVANCED_ARGON_MODEL,
            systemInstruction = systemPrompt
        )
    }

    fun streamChatReply(
        history: List<ChatMessage>,
        userPrompt: String,
        mode: ChatMode,
        attachedBitmap: Bitmap? = null,
        attachedFileName: String? = null,
        attachedFileText: String? = null,
        useAdvancedModel: Boolean = false
    ): Flow<String> = flow {
        val modePrefix = when (mode) {
            ChatMode.CHAT -> ""
            ChatMode.CODE -> "[Mode: Programming & Software Architecture Assistant]\n"
            ChatMode.REASONING -> "[Mode: Deep Step-by-Step Analytical Reasoning]\n"
            ChatMode.TRANSLATE -> "[Mode: High-Precision Multilingual Translator — preserve tone, formatting, and nuance]\n"
        }

        val fileSection = if (!attachedFileName.isNullOrBlank() && !attachedFileText.isNullOrBlank()) {
            "\n\n[Attached File: $attachedFileName]\n```\n${attachedFileText.take(16_000)}\n```"
        } else {
            ""
        }

        val finalPrompt = "$modePrefix$userPrompt$fileSection".trim()
        val customApiKey = apiKeyStore?.getGeminiApiKey().orEmpty()

        if (customApiKey.isNotBlank()) {
            val modelName = if (useAdvancedModel) ADVANCED_ARGON_MODEL else DEFAULT_FLASH_MODEL
            val accumulated = StringBuilder()
            withTimeout(60_000L) {
                streamWithCustomGeminiKey(
                    apiKey = customApiKey,
                    modelName = modelName,
                    history = history,
                    finalPrompt = finalPrompt,
                    attachedBitmap = attachedBitmap
                ) { chunk ->
                    accumulated.append(chunk)
                    emit(accumulated.toString())
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Model returned an empty response.")
            }
            return@flow
        }

        val model = if (useAdvancedModel) argonModel else flashModel
        val recentHistory: List<Content> = history
            .takeLast(14)
            .filter { it.text.isNotBlank() }
            .map { msg ->
                val role = if (msg.sender == "user") "user" else "model"
                content(role) { text(msg.text) }
            }

        val chat = model.startChat(history = recentHistory)
        val outgoingContent = content("user") {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            text(finalPrompt)
        }

        val accumulated = StringBuilder()
        withTimeout(60_000L) {
            chat.sendMessageStream(outgoingContent).collect { chunk ->
                val piece = chunk.text.orEmpty()
                if (piece.isNotEmpty()) {
                    accumulated.append(piece)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("Model returned an empty response.")
        }
    }.flowOn(Dispatchers.IO)

    suspend fun generateSingleReply(
        prompt: String,
        useAdvancedModel: Boolean = false
    ): String {
        val customApiKey = apiKeyStore?.getGeminiApiKey().orEmpty()
        if (customApiKey.isNotBlank()) {
            val modelName = if (useAdvancedModel) ADVANCED_ARGON_MODEL else DEFAULT_FLASH_MODEL
            return withTimeout(60_000L) {
                withContext(Dispatchers.IO) {
                    generateUnaryWithCustomGeminiKey(
                        apiKey = customApiKey,
                        modelName = modelName,
                        prompt = prompt
                    )
                }
            }
        }

        val model = if (useAdvancedModel) argonModel else flashModel
        return withTimeout(60_000L) {
            val response = model.generateContent(prompt)
            val text = response.text?.trim()
            if (text.isNullOrBlank()) {
                throw IllegalStateException("Model returned an empty response.")
            }
            text
        }
    }

    private suspend fun streamWithCustomGeminiKey(
        apiKey: String,
        modelName: String,
        history: List<ChatMessage>,
        finalPrompt: String,
        attachedBitmap: Bitmap?,
        onChunk: suspend (String) -> Unit
    ) {
        val payload = buildRestRequestBody(
            history = history,
            finalPrompt = finalPrompt,
            attachedBitmap = attachedBitmap
        )
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$modelName:streamGenerateContent?alt=sse")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 55_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }

        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val statusCode = conn.responseCode
            if (statusCode !in 200..299) {
                val errText = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                throw IllegalStateException(parseGeminiApiError(statusCode, errText))
            }

            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                val dataBuffer = StringBuilder()
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.startsWith("data:")) {
                        val jsonPart = line.removePrefix("data:").trim()
                        if (jsonPart.isNotEmpty() && jsonPart != "[DONE]") {
                            dataBuffer.append(jsonPart)
                        }
                    } else if (line.isBlank() && dataBuffer.isNotEmpty()) {
                        val chunkText = extractCandidateText(dataBuffer.toString())
                        dataBuffer.clear()
                        if (chunkText.isNotEmpty()) {
                            onChunk(chunkText)
                        }
                    }
                }
                if (dataBuffer.isNotEmpty()) {
                    val chunkText = extractCandidateText(dataBuffer.toString())
                    if (chunkText.isNotEmpty()) {
                        onChunk(chunkText)
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun generateUnaryWithCustomGeminiKey(
        apiKey: String,
        modelName: String,
        prompt: String
    ): String {
        val payload = buildRestRequestBody(
            history = emptyList(),
            finalPrompt = prompt,
            attachedBitmap = null
        )
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 55_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }

        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }
            val statusCode = conn.responseCode
            if (statusCode !in 200..299) {
                val errText = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                throw IllegalStateException(parseGeminiApiError(statusCode, errText))
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val text = extractCandidateText(body).trim()
            if (text.isBlank()) {
                throw IllegalStateException("Model returned an empty response.")
            }
            text
        } finally {
            conn.disconnect()
        }
    }

    private fun buildRestRequestBody(
        history: List<ChatMessage>,
        finalPrompt: String,
        attachedBitmap: Bitmap?
    ): JSONObject {
        val contentsArray = JSONArray()
        history.takeLast(14)
            .filter { it.text.isNotBlank() }
            .forEach { msg ->
                val role = if (msg.sender == "user") "user" else "model"
                contentsArray.put(
                    JSONObject().apply {
                        put("role", role)
                        put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", msg.text))
                        )
                    }
                )
            }

        val currentParts = JSONArray()
        if (attachedBitmap != null) {
            val stream = ByteArrayOutputStream()
            attachedBitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
            val base64Image = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            currentParts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().apply {
                        put("mime_type", "image/jpeg")
                        put("data", base64Image)
                    }
                )
            )
        }
        currentParts.put(JSONObject().put("text", finalPrompt))
        contentsArray.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", currentParts)
            }
        )

        return JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemInstructionText))
                )
            )
            put("contents", contentsArray)
        }
    }

    private fun extractCandidateText(jsonString: String): String {
        val root = runCatching { JSONObject(jsonString) }.getOrNull() ?: return ""
        val candidates = root.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val firstCandidate = candidates.optJSONObject(0) ?: return ""
        val contentObj = firstCandidate.optJSONObject("content") ?: return ""
        val parts = contentObj.optJSONArray("parts") ?: return ""
        val builder = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val text = part.optString("text", "")
            if (text.isNotEmpty()) {
                builder.append(text)
            }
        }
        return builder.toString()
    }

    private fun parseGeminiApiError(statusCode: Int, rawError: String): String {
        val apiMessage = runCatching {
            JSONObject(rawError).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        return if (apiMessage.isNotBlank()) {
            "Gemini API ($statusCode): $apiMessage"
        } else {
            "Gemini API request failed with HTTP $statusCode."
        }
    }

    suspend fun generateOrEditImage(
        prompt: String,
        style: String,
        aspectOption: ImageAspectOption,
        referenceBitmap: Bitmap? = null
    ): Bitmap {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(aspectOption.ratio)
                .setImageSize(ImageSize.SIZE_1K)
                .build()
        }
        val imageModel = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config
        )

        val styledPrompt = if (style.isNotBlank()) {
            "$prompt\nArtistic style: $style"
        } else {
            prompt
        }

        return withTimeout(60_000L) {
            val response = if (referenceBitmap != null) {
                imageModel.generateContent(
                    content {
                        image(referenceBitmap)
                        text(styledPrompt)
                    }
                )
            } else {
                imageModel.generateContent(styledPrompt)
            }

            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()

            imagePart?.image
                ?: throw IllegalStateException("No image was returned by the model.")
        }
    }

    suspend fun generateVideoStoryboard(
        prompt: String,
        mode: String,
        referenceBitmap: Bitmap? = null,
        languageCode: String
    ): String {
        val langInstruction = if (languageCode == "ar") "Write the response in Arabic with English technical camera/rendering prompt tags where helpful." else "Write the response in English."
        val instruction = """
            $langInstruction
            Act as an AI Video Director for Sudan AI Video Studio ($mode).
            Create:
            1. A concise 3-shot cinematic storyboard (Shot 1, Shot 2, Shot 3 with timing 0-5s, 5-10s, 10-15s).
            2. A ready-to-use high-precision Video Generation Prompt (camera angle, lighting, motion, lens, color grade).
            User idea: $prompt
        """.trimIndent()

        return withTimeout(60_000L) {
            val response = if (referenceBitmap != null) {
                flashModel.generateContent(
                    content {
                        image(referenceBitmap)
                        text(instruction)
                    }
                )
            } else {
                flashModel.generateContent(instruction)
            }
            response.text?.trim()?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Model returned an empty storyboard.")
        }
    }

    suspend fun generateMusicLyricsAndPrompt(
        prompt: String,
        style: String,
        languageCode: String
    ): String {
        val langInstruction = if (languageCode == "ar") {
            "Write song lyrics in the language matching the user's request (Arabic or English), and provide a structured English production prompt at the end for external AI music engines (Suno/Udio)."
        } else {
            "Write full song lyrics and a structured production prompt (BPM, Key, Instrumentation, Vocal style) ready for external AI music engines."
        }
        val fullPrompt = """
            $langInstruction
            Selected Music Style: $style
            User Concept: $prompt
            Include sections: [Title], [Lyrics: Verse 1, Chorus, Verse 2, Bridge, Outro], and [Music Production Prompt].
        """.trimIndent()

        return try {
            generateSingleReply(fullPrompt)
        } catch (e: CancellationException) {
            throw e
        }
    }

    companion object {
        private const val DEFAULT_FLASH_MODEL = "gemini-3.8-flash"
        private const val ADVANCED_ARGON_MODEL = "gemini-4-argon"
    }
}
