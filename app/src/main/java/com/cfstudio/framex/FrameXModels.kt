package com.cfstudio.framex

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class MotionScene(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val subtitle: String,
    val background: String,
    val accent: String,
    val startMs: Long,
    val durationMs: Long,
    val motion: String
)

data class MotionSpec(
    val projectTitle: String,
    val totalDurationMs: Long,
    val fps: Int,
    val scenes: List<MotionScene>
) {
    fun toJson(): String {
        val sceneArray = JSONArray()
        scenes.forEach { scene ->
            sceneArray.put(JSONObject().apply {
                put("id", scene.id)
                put("title", scene.title)
                put("subtitle", scene.subtitle)
                put("background", scene.background)
                put("accent", scene.accent)
                put("startMs", scene.startMs)
                put("durationMs", scene.durationMs)
                put("motion", scene.motion)
            })
        }
        return JSONObject().apply {
            put("projectTitle", projectTitle)
            put("totalDurationMs", totalDurationMs)
            put("fps", fps)
            put("scenes", sceneArray)
        }.toString()
    }

    companion object {
        private val allowedMotions = setOf("fade_up", "scale_in", "slide_left", "orbit", "reveal", "none")

        fun fromJson(raw: String): MotionSpec {
            val root = JSONObject(raw)
            val array = root.optJSONArray("scenes")
                ?: throw IllegalArgumentException("Gemini returned no scenes array.")
            if (array.length() !in 1..32) {
                throw IllegalArgumentException("The scene count must be between 1 and 32.")
            }

            var cursor = 0L
            val scenes = buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index)
                        ?: throw IllegalArgumentException("Scene ${index + 1} is not a JSON object.")
                    val duration = item.optLong("durationMs", 4000L).coerceIn(1000L, 120000L)
                    val start = item.optLong("startMs", cursor).coerceAtLeast(0L)
                    val motionCandidate = item.optString("motion", "fade_up").lowercase()
                    add(
                        MotionScene(
                            id = item.optString("id").ifBlank { UUID.randomUUID().toString() },
                            title = item.optString("title", "Scene ${index + 1}").take(120),
                            subtitle = item.optString("subtitle", "").take(220),
                            background = safeColor(item.optString("background", "#0B1020"), "#0B1020"),
                            accent = safeColor(item.optString("accent", "#8AB7FF"), "#8AB7FF"),
                            startMs = start,
                            durationMs = duration,
                            motion = motionCandidate.takeIf { it in allowedMotions } ?: "fade_up"
                        )
                    )
                    cursor = start + duration
                }
            }.sortedBy { it.startMs }

            val computedEnd = scenes.maxOfOrNull { it.startMs + it.durationMs } ?: 0L
            val requestedTotal = root.optLong("totalDurationMs", computedEnd)
            val total = maxOf(requestedTotal, computedEnd)
            if (total !in 1000L..600000L) {
                throw IllegalArgumentException("Motion plans must be between 1 second and 10 minutes.")
            }

            return MotionSpec(
                projectTitle = root.optString("projectTitle", "Untitled motion").take(80).ifBlank { "Untitled motion" },
                totalDurationMs = total,
                fps = root.optInt("fps", 30).coerceIn(24, 60),
                scenes = scenes
            )
        }

        private fun safeColor(value: String, fallback: String): String =
            value.takeIf { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) } ?: fallback
    }
}

data class FrameXProject(
    val id: String,
    val title: String,
    val prompt: String,
    val model: String,
    val createdAt: Long,
    val updatedAt: Long,
    val rawSpecJson: String? = null,
    val status: String = "queued",
    val elapsedMs: Long = 0L,
    val error: String? = null
)

data class FrameXSkill(
    val id: String,
    val name: String,
    val instruction: String,
    val builtIn: Boolean = false
)

data class GeminiModel(
    val id: String,
    val displayName: String,
    val description: String
)

fun formatDuration(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, seconds)
}
