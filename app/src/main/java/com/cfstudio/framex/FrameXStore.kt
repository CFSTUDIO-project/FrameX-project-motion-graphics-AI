package com.cfstudio.framex

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class FrameXStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("framex_local", Context.MODE_PRIVATE)

    @Synchronized
    fun projects(): List<FrameXProject> {
        val source = prefs.getString("projects", "[]") ?: "[]"
        val array = runCatching { JSONArray(source) }.getOrElse { JSONArray() }
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                add(
                    FrameXProject(
                        id = item.optString("id"),
                        title = item.optString("title", "Untitled motion"),
                        prompt = item.optString("prompt"),
                        model = item.optString("model"),
                        createdAt = item.optLong("createdAt"),
                        updatedAt = item.optLong("updatedAt"),
                        rawSpecJson = item.optString("rawSpecJson").takeIf { it.isNotBlank() && it != "null" },
                        status = item.optString("status", "queued"),
                        elapsedMs = item.optLong("elapsedMs"),
                        error = item.optString("error").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }.sortedByDescending { it.updatedAt }
    }

    @Synchronized
    fun getProject(id: String): FrameXProject? = projects().firstOrNull { it.id == id }

    @Synchronized
    fun saveProject(project: FrameXProject) {
        val all = projects().filterNot { it.id == project.id }.toMutableList()
        all.add(project)
        val array = JSONArray()
        all.sortedByDescending { it.updatedAt }.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("prompt", item.prompt)
                put("model", item.model)
                put("createdAt", item.createdAt)
                put("updatedAt", item.updatedAt)
                put("rawSpecJson", item.rawSpecJson)
                put("status", item.status)
                put("elapsedMs", item.elapsedMs)
                put("error", item.error)
            })
        }
        prefs.edit().putString("projects", array.toString()).commit()
    }

    @Synchronized
    fun deleteProject(id: String) {
        val array = JSONArray()
        projects().filterNot { it.id == id }.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("prompt", item.prompt)
                put("model", item.model)
                put("createdAt", item.createdAt)
                put("updatedAt", item.updatedAt)
                put("rawSpecJson", item.rawSpecJson)
                put("status", item.status)
                put("elapsedMs", item.elapsedMs)
                put("error", item.error)
            })
        }
        prefs.edit().putString("projects", array.toString()).commit()
    }

    @Synchronized
    fun skills(): List<FrameXSkill> {
        val source = prefs.getString("skills", null)
        if (source == null) {
            val initial = listOf(
                FrameXSkill("skill-clean-brand", "Clean brand film", "Use restrained typography, deliberate spacing, a small color palette, precise timing, and elegant transitions.", true),
                FrameXSkill("skill-cinematic", "Cinematic title sequence", "Build a cinematic title sequence with clear visual hierarchy, controlled camera-like movement, layered depth, and purposeful sound cues.", true),
                FrameXSkill("skill-product", "Product launch", "Create a premium product-launch motion system with crisp typography, precise reveals, strong contrast, and a polished final lockup.", true)
            )
            saveSkills(initial)
            return initial
        }
        val array = runCatching { JSONArray(source) }.getOrElse { JSONArray() }
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                add(FrameXSkill(item.optString("id"), item.optString("name"), item.optString("instruction"), item.optBoolean("builtIn")))
            }
        }
    }

    @Synchronized
    fun saveSkills(skills: List<FrameXSkill>) {
        val array = JSONArray()
        skills.forEach { skill ->
            array.put(JSONObject().apply {
                put("id", skill.id)
                put("name", skill.name)
                put("instruction", skill.instruction)
                put("builtIn", skill.builtIn)
            })
        }
        prefs.edit().putString("skills", array.toString()).commit()
    }

    fun selectedModel(): String = prefs.getString("model", "") ?: ""
    fun saveSelectedModel(model: String) { prefs.edit().putString("model", model).apply() }

    fun saveActiveWork(workId: String, projectId: String) {
        prefs.edit()
            .putString("active_work_id", workId)
            .putString("active_project_id", projectId)
            .commit()
    }

    fun activeWorkId(): String? = prefs.getString("active_work_id", null)
    fun activeWorkProjectId(): String? = prefs.getString("active_project_id", null)

    fun clearActiveWork() {
        prefs.edit().remove("active_work_id").remove("active_project_id").commit()
    }

    fun notificationPrompted(): Boolean = prefs.getBoolean("notification_prompted", false)
    fun setNotificationPrompted() { prefs.edit().putBoolean("notification_prompted", true).apply() }

    companion object {
        fun newProjectId(): String = UUID.randomUUID().toString()
    }
}
