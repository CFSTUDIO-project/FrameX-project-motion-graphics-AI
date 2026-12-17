package com.cfstudio.framex

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.io.IOException
import java.net.SocketTimeoutException

class GenerateMotionWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val store = FrameXStore(appContext)
    private val secureKeyStore = SecureKeyStore(appContext)
    private val events = mutableListOf<String>()

    override suspend fun doWork(): Result {
        val projectId = inputData.getString(KEY_PROJECT_ID)
            ?: return Result.failure(workDataOf("error" to "Missing project identifier."))
        val project = store.getProject(projectId)
            ?: return Result.failure(workDataOf("error" to "The local project could not be found."))
        val apiKey = secureKeyStore.read()
            ?: return fail(project, "Gemini API key is missing. Open Settings and save your key.")

        val startedAt = SystemClock.elapsedRealtime()
        var currentStage = "Preparing local project"
        return try {
            report(currentStage, 4)
            val spec = GeminiApi.generateMotionSpec(apiKey, project.model, project.prompt) { stage ->
                currentStage = stage
                report(stage, stageProgress(stage))
            }
            report("Scene plan validated", 88)
            val elapsed = SystemClock.elapsedRealtime() - startedAt
            val completed = project.copy(
                title = spec.projectTitle,
                rawSpecJson = spec.toJson(),
                status = "ready",
                updatedAt = System.currentTimeMillis(),
                elapsedMs = elapsed,
                error = null
            )
            store.saveProject(completed)
            report("Project saved to local history", 100)
            Result.success(workDataOf(KEY_PROJECT_ID to projectId))
        } catch (error: SocketTimeoutException) {
            if (runAttemptCount < 2) {
                report("Gemini response timed out; retrying automatically", 20)
                return Result.retry()
            }
            val elapsed = SystemClock.elapsedRealtime() - startedAt
            val message = "Gemini did not respond within 4 minutes while $currentStage. Check your connection or try a faster Gemini model."
            store.saveProject(
                project.copy(
                    status = "failed",
                    updatedAt = System.currentTimeMillis(),
                    elapsedMs = elapsed,
                    error = message
                )
            )
            Result.failure(workDataOf("error" to message, KEY_PROJECT_ID to projectId))
        } catch (error: Exception) {
            val elapsed = SystemClock.elapsedRealtime() - startedAt
            val message = error.message?.take(400)?.ifBlank { null } ?: "Generation failed unexpectedly."
            store.saveProject(
                project.copy(
                    status = "failed",
                    updatedAt = System.currentTimeMillis(),
                    elapsedMs = elapsed,
                    error = message
                )
            )
            Result.failure(workDataOf("error" to message, KEY_PROJECT_ID to projectId))
        }
    }

    private suspend fun report(stage: String, percent: Int) {
        events.add(stage)
        setProgress(
            workDataOf(
                "stage" to stage,
                "percent" to percent,
                "events" to events.joinToString("\n")
            )
        )
        setForeground(createForegroundInfo(stage, percent))
    }

    private fun stageProgress(stage: String): Int = when {
        stage.contains("Preparing") -> 8
        stage.contains("Sending") -> 18
        stage.contains("received", ignoreCase = true) -> 76
        stage.contains("Parsing") -> 80
        stage.contains("Validating") -> 86
        else -> 42
    }

    private suspend fun fail(project: FrameXProject, message: String): Result {
        store.saveProject(
            project.copy(
                status = "failed",
                updatedAt = System.currentTimeMillis(),
                error = message
            )
        )
        return Result.failure(workDataOf("error" to message))
    }

    private fun createForegroundInfo(stage: String, percent: Int): ForegroundInfo {
        ensureNotificationChannel()
        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(applicationContext, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(applicationContext)
        }
            .setSmallIcon(R.drawable.ic_stat_framex)
            .setContentTitle("FrameX is creating a motion plan")
            .setContentText(stage)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent.coerceIn(0, 100), false)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "FrameX generation",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "Shows the status of an active FrameX generation task."
                    }
                )
            }
        }
    }

    companion object {
        const val KEY_PROJECT_ID = "project_id"
        private const val CHANNEL_ID = "framex_generation"
        private const val NOTIFICATION_ID = 4107
    }
}
