package com.cfstudio.framex

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object GeminiApi {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"

    suspend fun fetchModels(apiKey: String): List<GeminiModel> = withContext(Dispatchers.IO) {
        val connection = openConnection("$BASE_URL/models?pageSize=1000", apiKey, "GET")
        try {
            val payload = readResponse(connection)
            val array = payload.optJSONArray("models") ?: JSONArray()
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val methods = item.optJSONArray("supportedGenerationMethods") ?: JSONArray()
                    val canGenerate = (0 until methods.length()).any { methods.optString(it) == "generateContent" }
                    if (!canGenerate) continue

                    val fullName = item.optString("name")
                    val id = fullName.removePrefix("models/").trim()
                    if (id.isBlank()) continue

                    add(
                        GeminiModel(
                            id = id,
                            displayName = item.optString("displayName", id).ifBlank { id },
                            description = item.optString("description", "").take(180)
                        )
                    )
                }
            }.distinctBy { it.id }.sortedBy { it.displayName.lowercase() }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun generateMotionSpec(
        apiKey: String,
        model: String,
        creativeBrief: String,
        onStage: suspend (String) -> Unit
    ): MotionSpec = withContext(Dispatchers.IO) {
        onStage("Preparing a structured motion request")
        val systemInstruction = """
            You are FrameX, a professional motion-graphics art director and scene planner.
            Convert the user's creative brief into a production-ready, editable scene plan.
            Avoid generic AI aesthetics: no random gradients, random glow, decorative clutter,
            emoji, awkward typography, or meaningless motion. Prioritize composition, hierarchy,
            rhythm, readable text, consistent spacing, and purposeful transitions.
            Return ONLY valid JSON. Do not use Markdown fences or commentary.
            Required JSON shape:
            {
              "projectTitle": "Short project name",
              "totalDurationMs": 12000,
              "fps": 30,
              "scenes": [
                {
                  "title": "Main on-screen title",
                  "subtitle": "Optional supporting line",
                  "background": "#0B1020",
                  "accent": "#8AB7FF",
                  "startMs": 0,
                  "durationMs": 4000,
                  "motion": "fade_up"
                }
              ]
            }
            Use 1 to 32 scenes. Each scene duration must be at least 1000 ms.
            Keep the complete plan at or below 600000 ms. Start times are milliseconds.
            Valid motion values: fade_up, scale_in, slide_left, orbit, reveal, none.
            Use only six-digit hexadecimal colors. If the user asks for a long video,
            allocate a longer total duration and enough distinct scenes; do not compress it
            into a short intro. Keep all on-screen copy concise and typo-free.
        """.trimIndent()

        val body = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemInstruction))
                )
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put("text", creativeBrief)
                            )
                        )
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.7)
                    put("maxOutputTokens", 4096)
                }
            )
        }

        onStage("Sending request to $model")
        val url = "$BASE_URL/models/${Uri.encode(model)}:generateContent"
        val connection = openConnection(url, apiKey, "POST")
        try {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val response = readResponse(connection)
            onStage("Gemini response received")
            val candidates = response.optJSONArray("candidates")
                ?: throw IOException("Gemini returned no candidates. Check model availability and safety feedback.")
            val first = candidates.optJSONObject(0)
                ?: throw IOException("Gemini returned an empty candidate.")
            val parts = first.optJSONObject("content")?.optJSONArray("parts")
                ?: throw IOException("Gemini response did not contain text output.")

            val responseText = buildString {
                for (index in 0 until parts.length()) {
                    val text = parts.optJSONObject(index)?.optString("text").orEmpty()
                    if (text.isNotBlank()) append(text)
                }
            }
            if (responseText.isBlank()) throw IOException("Gemini returned an empty motion plan.")

            onStage("Parsing the returned scene data")
            val jsonStart = responseText.indexOf('{')
            val jsonEnd = responseText.lastIndexOf('}')
            if (jsonStart < 0 || jsonEnd <= jsonStart) {
                throw IOException("The selected model did not return the required JSON scene plan.")
            }
            val jsonText = responseText.substring(jsonStart, jsonEnd + 1)
            onStage("Validating scene count, timing, colors, and motion types")
            MotionSpec.fromJson(jsonText)
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(url: String, apiKey: String, method: String): HttpURLConnection {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 25_000
            readTimeout = 240_000
            setRequestProperty("x-goog-api-key", apiKey)
            setRequestProperty("Accept", "application/json")
            if (method == "POST") doInput = true
        }
        return connection
    }

    private fun readResponse(connection: HttpURLConnection): JSONObject {
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (status !in 200..299) {
            val message = runCatching {
                JSONObject(text).optJSONObject("error")?.optString("message")
            }.getOrNull().orEmpty().ifBlank { "Gemini API request failed (HTTP $status)." }
            throw IOException(message.take(500))
        }
        return runCatching { JSONObject(text) }
            .getOrElse { throw IOException("Gemini returned an unreadable response.") }
    }
}
