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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

enum class ImageAspectOption(val label: String, val ratio: AspectRatio) {
    SQUARE("1:1", AspectRatio.SQUARE_1x1),
    LANDSCAPE("16:9", AspectRatio.LANDSCAPE_16x9),
    PORTRAIT("9:16", AspectRatio.PORTRAIT_9x16),
    CLASSIC("4:3", AspectRatio.LANDSCAPE_4x3)
}

class AiRepository(
    private val apiKeyStore: ApiKeyStore? = null
) {

    internal var restBaseUrl: String = DEFAULT_GEMINI_REST_BASE_URL
    internal var huggingFaceInferenceBaseUrl: String = Constants.HUGGING_FACE_INFERENCE_BASE_URL

    internal fun hasCustomApiKey(): Boolean =
        !apiKeyStore?.getGeminiApiKey()?.trim().isNullOrEmpty()

    internal fun hasHuggingFaceToken(): Boolean =
        !apiKeyStore?.getHuggingFaceToken()?.trim().isNullOrEmpty()

    internal fun buildRestEndpointUrl(modelName: String = REST_FLASH_MODEL): String =
        "$restBaseUrl/v1beta/models/$modelName:generateContent"

    internal fun buildHuggingFaceVideoEndpointUrl(
        modelId: String = Constants.HUGGING_FACE_VIDEO_MODEL
    ): String = "$huggingFaceInferenceBaseUrl/$modelId"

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
        val customApiKey = apiKeyStore?.getGeminiApiKey()?.trim().orEmpty()

        if (customApiKey.isNotBlank()) {
            val reply = withTimeout(45_000L) {
                requestWithCustomGeminiKey(
                    apiKey = customApiKey,
                    modelName = REST_FLASH_MODEL,
                    history = history,
                    finalPrompt = finalPrompt,
                    attachedBitmap = attachedBitmap
                )
            }
            emit(reply)
            return@flow
        }

        val model = if (useAdvancedModel) argonModel else flashModel
        val recentHistory: List<Content> = history
            .takeLast(14)
            .filter { (it.sender == "user" || it.sender == "model") && it.text.isNotBlank() }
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
        val customApiKey = apiKeyStore?.getGeminiApiKey()?.trim().orEmpty()
        if (customApiKey.isNotBlank()) {
            return withTimeout(45_000L) {
                requestWithCustomGeminiKey(
                    apiKey = customApiKey,
                    modelName = REST_FLASH_MODEL,
                    history = emptyList(),
                    finalPrompt = prompt,
                    attachedBitmap = null
                )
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

    private suspend fun requestWithCustomGeminiKey(
        apiKey: String,
        modelName: String,
        history: List<ChatMessage>,
        finalPrompt: String,
        attachedBitmap: Bitmap?
    ): String = withContext(Dispatchers.IO) {
        val payload = buildRestRequestBody(
            history = history,
            finalPrompt = finalPrompt,
            attachedBitmap = attachedBitmap
        )
        val url = URL(buildRestEndpointUrl(modelName))
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 40_000
            doInput = true
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        val completionHandle = coroutineContext[Job]?.invokeOnCompletion {
            runCatching { conn.disconnect() }
        }

        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val statusCode = conn.responseCode
            if (statusCode !in 200..299) {
                val errText = (conn.errorStream ?: runCatching { conn.inputStream }.getOrNull())
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    .orEmpty()
                throw IllegalStateException(parseGeminiApiError(statusCode, errText))
            }

            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            extractCandidateTextOrThrow(body)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            throw e
        } catch (e: Exception) {
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e::class.java.simpleName
            throw IllegalStateException("Gemini REST API error: $detail", e)
        } finally {
            completionHandle?.dispose()
            runCatching { conn.disconnect() }
        }
    }

    internal fun buildRestRequestBody(
        history: List<ChatMessage>,
        finalPrompt: String,
        attachedBitmap: Bitmap?
    ): JSONObject {
        val contentsArray = JSONArray()
        history.takeLast(14)
            .filter { (it.sender == "user" || it.sender == "model") && it.text.isNotBlank() }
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

    internal fun extractCandidateTextOrThrow(jsonString: String): String {
        val root = runCatching { JSONObject(jsonString) }.getOrNull()
            ?: throw IllegalStateException("Invalid JSON response from Gemini REST API.")

        if (root.has("error")) {
            throw IllegalStateException(parseGeminiApiError(0, jsonString))
        }

        val candidates = root.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
            if (blockReason.isNotBlank()) {
                throw IllegalStateException("Gemini blocked the prompt: $blockReason")
            }
            throw IllegalStateException("Gemini REST API returned no candidates.")
        }

        val firstCandidate = candidates.optJSONObject(0)
            ?: throw IllegalStateException("Gemini REST API returned an empty candidate.")
        val parts = firstCandidate.optJSONObject("content")?.optJSONArray("parts")
        val builder = StringBuilder()
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                val text = part.optString("text", "")
                if (text.isNotEmpty()) {
                    builder.append(text)
                }
            }
        }
        val result = builder.toString().trim()
        if (result.isBlank()) {
            val finishReason = firstCandidate.optString("finishReason").orEmpty()
            if (finishReason.isNotBlank() && finishReason != "STOP") {
                throw IllegalStateException("Gemini returned empty text (finishReason: $finishReason).")
            }
            throw IllegalStateException("Gemini REST API returned an empty response.")
        }
        return result
    }

    internal fun parseGeminiApiError(statusCode: Int, rawError: String): String {
        val errObj = runCatching { JSONObject(rawError).optJSONObject("error") }.getOrNull()
        val apiMessage = errObj?.optString("message").orEmpty()
        val apiStatus = errObj?.optString("status").orEmpty()
        val codePrefix = if (statusCode > 0) "HTTP $statusCode" else apiStatus.ifBlank { "Error" }
        return when {
            apiMessage.isNotBlank() && apiStatus.isNotBlank() && statusCode > 0 ->
                "Gemini API ($codePrefix / $apiStatus): $apiMessage"
            apiMessage.isNotBlank() ->
                "Gemini API ($codePrefix): $apiMessage"
            rawError.isNotBlank() ->
                "Gemini API ($codePrefix): ${rawError.take(240)}"
            else ->
                "Gemini API request failed ($codePrefix)."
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

    suspend fun generateHuggingFaceVideo(
        prompt: String,
        outputFile: File,
        onStatus: (String) -> Unit = {}
    ): File = withTimeout(180_000L) {
        val token = apiKeyStore?.getHuggingFaceToken()?.trim().orEmpty()
        if (token.isBlank()) {
            throw IllegalStateException("يرجى إدخال وحفظ مفتاح Hugging Face Token (يبدأ بـ hf_) في صفحة الحساب أولاً.")
        }
        if (!token.startsWith("hf_")) {
            throw IllegalStateException("مفتاح Hugging Face Token يجب أن يبدأ بـ hf_.")
        }

        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            throw IllegalStateException("يرجى إدخال وصف نصي للفيديو.")
        }

        withContext(Dispatchers.IO) {
            val endpoint = buildHuggingFaceVideoEndpointUrl()
            val payloadJson = JSONObject().apply {
                put("inputs", cleanPrompt)
            }.toString()

            val maxAttempts = 3
            var attempt = 0
            while (true) {
                attempt += 1
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20_000
                    readTimeout = 150_000
                    doInput = true
                    doOutput = true
                    instanceFollowRedirects = true
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "video/mp4, application/octet-stream, application/json")
                }
                val completionHandle = coroutineContext[Job]?.invokeOnCompletion {
                    runCatching { conn.disconnect() }
                }

                try {
                    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                        writer.write(payloadJson)
                        writer.flush()
                    }

                    val statusCode = conn.responseCode
                    if (statusCode == 503 && attempt < maxAttempts) {
                        val errText = (conn.errorStream ?: runCatching { conn.inputStream }.getOrNull())
                            ?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() }
                            .orEmpty()
                        val estimatedSecs = runCatching {
                            JSONObject(errText).optDouble("estimated_time", 10.0)
                        }.getOrDefault(10.0).coerceIn(3.0, 20.0)
                        onStatus("Wan-AI/Wan2.1-T2V-1.3B loading (${estimatedSecs.toInt()}s)...")
                        delay((estimatedSecs * 1000.0).toLong().coerceAtMost(12_000L))
                        continue
                    }

                    if (statusCode !in 200..299) {
                        val errText = (conn.errorStream ?: runCatching { conn.inputStream }.getOrNull())
                            ?.bufferedReader(Charsets.UTF_8)
                            ?.use { it.readText() }
                            .orEmpty()
                        throw IllegalStateException(parseHuggingFaceApiError(statusCode, errText))
                    }

                    val contentType = conn.contentType.orEmpty().lowercase()
                    outputFile.parentFile?.mkdirs()

                    if (contentType.contains("application/json")) {
                        val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        val json = runCatching { JSONObject(body) }.getOrNull()
                            ?: throw IllegalStateException("Invalid JSON response from Hugging Face.")
                        if (json.has("error")) {
                            throw IllegalStateException(parseHuggingFaceApiError(statusCode, body))
                        }
                        val videoUrl = json.optString("url")
                            .ifBlank { json.optJSONObject("video")?.optString("url").orEmpty() }
                        val base64Video = json.optString("video")
                        when {
                            videoUrl.startsWith("http://") || videoUrl.startsWith("https://") -> {
                                downloadBinaryFile(videoUrl, token, outputFile)
                            }
                            base64Video.isNotBlank() && !base64Video.startsWith("{") -> {
                                val cleanedB64 = base64Video.substringAfter("base64,", base64Video)
                                val decoded = Base64.decode(cleanedB64, Base64.DEFAULT)
                                outputFile.writeBytes(decoded)
                            }
                            else -> throw IllegalStateException("Hugging Face did not return an MP4 video stream.")
                        }
                    } else {
                        conn.inputStream.use { input ->
                            outputFile.outputStream().use { out ->
                                input.copyTo(out)
                            }
                        }
                    }

                    if (!outputFile.exists() || outputFile.length() == 0L) {
                        throw IllegalStateException("Received empty MP4 video from Hugging Face.")
                    }
                    return@withContext outputFile
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IllegalStateException) {
                    throw e
                } catch (e: Exception) {
                    val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e::class.java.simpleName
                    throw IllegalStateException("Hugging Face Video API error: $detail", e)
                } finally {
                    completionHandle?.dispose()
                    runCatching { conn.disconnect() }
                }
            }
            @Suppress("UNREACHABLE_CODE")
            outputFile
        }
    }

    private suspend fun downloadBinaryFile(
        fileUrl: String,
        bearerToken: String,
        outputFile: File
    ) {
        val conn = (URL(fileUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 120_000
            instanceFollowRedirects = true
            setRequestProperty("Authorization", "Bearer $bearerToken")
        }
        val completionHandle = coroutineContext[Job]?.invokeOnCompletion {
            runCatching { conn.disconnect() }
        }
        try {
            val statusCode = conn.responseCode
            if (statusCode !in 200..299) {
                throw IllegalStateException("Failed to download generated MP4 (HTTP $statusCode).")
            }
            conn.inputStream.use { input ->
                outputFile.outputStream().use { out ->
                    input.copyTo(out)
                }
            }
        } finally {
            completionHandle?.dispose()
            runCatching { conn.disconnect() }
        }
    }

    internal fun parseHuggingFaceApiError(statusCode: Int, rawError: String): String {
        val jsonObj = runCatching { JSONObject(rawError) }.getOrNull()
        val apiMessage = jsonObj?.optString("error").orEmpty()
            .ifBlank { jsonObj?.optString("message").orEmpty() }
        val estTime = jsonObj?.optDouble("estimated_time", -1.0) ?: -1.0
        return when {
            statusCode == 401 || statusCode == 403 ->
                "Hugging Face ($statusCode): رمز الدخول (Token) غير صالح أو لا يملك صلاحية Inference API."
            statusCode == 503 && estTime > 0 ->
                "Hugging Face (503): النموذج قيد التشغيل حالياً (الوقت المتوقع ${estTime.toInt()} ثانية). أعد المحاولة الآن."
            apiMessage.isNotBlank() ->
                "Hugging Face ($statusCode): $apiMessage"
            rawError.isNotBlank() ->
                "Hugging Face ($statusCode): ${rawError.take(240)}"
            else ->
                "Hugging Face request failed with HTTP $statusCode."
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
        private const val DEFAULT_GEMINI_REST_BASE_URL = "https://generativelanguage.googleapis.com"
        internal const val REST_FLASH_MODEL = "gemini-2.5-flash"
        private const val DEFAULT_FLASH_MODEL = "gemini-3.8-flash"
        private const val ADVANCED_ARGON_MODEL = "gemini-4-argon"
    }
}
