package com.cfstudio.framex

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val CanvasBg = Color(0xFF090C12)
private val SurfaceA = Color(0xFF141A24)
private val SurfaceB = Color(0xFF1A2230)
private val Accent = Color(0xFF8AB7FF)
private val Gold = Color(0xFFE2BD78)
private val MainText = Color(0xFFEAF0F9)
private val MutedText = Color(0xFF98A5B8)

private enum class AppScreen(val label: String) {
    CREATE("Create"), HISTORY("History"), EDITOR("Editor"), SKILLS("Skills"), SETTINGS("Settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent { FrameXApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FrameXApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { FrameXStore(context) }
    val secureKeyStore = remember { SecureKeyStore(context) }

    var booting by remember { mutableStateOf(true) }
    var screen by remember { mutableStateOf(AppScreen.CREATE) }
    val projects = remember { mutableStateListOf<FrameXProject>() }
    val skills = remember { mutableStateListOf<FrameXSkill>() }

    var prompt by remember { mutableStateOf("") }
    var apiKeyDraft by remember { mutableStateOf(secureKeyStore.read().orEmpty()) }
    var apiKeySaved by remember { mutableStateOf(secureKeyStore.hasKey()) }
    var showApiKey by remember { mutableStateOf(false) }
    var selectedModel by remember { mutableStateOf(store.selectedModel()) }
    val availableModels = remember { mutableStateListOf<GeminiModel>() }
    var loadingModels by remember { mutableStateOf(false) }
    var showModelSheet by remember { mutableStateOf(false) }
    var settingsMessage by remember { mutableStateOf("") }
    var settingsError by remember { mutableStateOf("") }

    var activeSkillId by remember { mutableStateOf("") }
    var activeProject by remember { mutableStateOf<FrameXProject?>(null) }
    var jobId by remember { mutableStateOf<String?>(null) }
    var jobProjectId by remember { mutableStateOf<String?>(null) }
    var jobStage by remember { mutableStateOf("Queued") }
    var jobEvents by remember { mutableStateOf(emptyList<String>()) }
    var runStartedAt by remember { mutableLongStateOf(0L) }
    var runningElapsed by remember { mutableLongStateOf(0L) }
    var pendingDelete by remember { mutableStateOf<FrameXProject?>(null) }
    var showSkillDialog by remember { mutableStateOf(false) }
    var newSkillName by remember { mutableStateOf("") }
    var newSkillInstruction by remember { mutableStateOf("") }
    var skillError by remember { mutableStateOf("") }

    fun refreshProjects() {
        projects.clear()
        projects.addAll(store.projects())
    }

    fun refreshSkills() {
        skills.clear()
        skills.addAll(store.skills())
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        refreshProjects()
        refreshSkills()
        activeProject = projects.firstOrNull { it.status == "ready" } ?: projects.firstOrNull()
        apiKeySaved = secureKeyStore.hasKey()

        val restoredWorkId = store.activeWorkId()
        val restoredProjectId = store.activeWorkProjectId()
        if (!restoredWorkId.isNullOrBlank() && !restoredProjectId.isNullOrBlank()) {
            jobId = restoredWorkId
            jobProjectId = restoredProjectId
            val restoredProject = store.getProject(restoredProjectId)
            if (restoredProject != null) {
                activeProject = restoredProject
                val age = (System.currentTimeMillis() - restoredProject.updatedAt).coerceAtLeast(0L)
                runStartedAt = SystemClock.elapsedRealtime() - age
            }
        }
        booting = false
    }

    LaunchedEffect(booting) {
        if (!booting && Build.VERSION.SDK_INT >= 33 && !store.notificationPrompted()) {
            store.setNotificationPrompted()
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                delay(450)
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val workInfo by produceState<WorkInfo?>(initialValue = null, jobId) {
        val currentId = jobId
        if (currentId == null) {
            value = null
        } else {
            runCatching {
                WorkManager.getInstance(context)
                    .getWorkInfoByIdFlow(UUID.fromString(currentId))
                    .collect { value = it }
            }
        }
    }

    LaunchedEffect(workInfo?.state, workInfo?.progress) {
        val info = workInfo ?: return@LaunchedEffect
        jobStage = info.progress.getString("stage") ?: when (info.state) {
            WorkInfo.State.ENQUEUED -> "Waiting for a network connection"
            WorkInfo.State.BLOCKED -> "Waiting for another task"
            WorkInfo.State.RUNNING -> "Starting generation"
            else -> jobStage
        }
        jobEvents = info.progress.getString("events")
            ?.lines()
            ?.filter { it.isNotBlank() }
            .orEmpty()

        if (info.state == WorkInfo.State.SUCCEEDED || info.state == WorkInfo.State.FAILED || info.state == WorkInfo.State.CANCELLED) {
            val updated = jobProjectId?.let { store.getProject(it) }
            if (updated != null) {
                activeProject = updated
                refreshProjects()
            }
            store.clearActiveWork()
            jobId = null
            jobProjectId = null
        }
    }

    LaunchedEffect(jobId) {
        while (jobId != null) {
            runningElapsed = SystemClock.elapsedRealtime() - runStartedAt
            delay(250)
        }
        runningElapsed = 0L
    }

    val isGenerating = jobId != null && (workInfo == null ||
        workInfo?.state == WorkInfo.State.ENQUEUED ||
        workInfo?.state == WorkInfo.State.BLOCKED ||
        workInfo?.state == WorkInfo.State.RUNNING)

    fun startGeneration() {
        val brief = prompt.trim()
        if (brief.isBlank()) return
        val apiKey = secureKeyStore.read()
        if (apiKey.isNullOrBlank()) {
            settingsError = "Save your Gemini API key in Settings before creating a motion plan."
            screen = AppScreen.SETTINGS
            return
        }
        if (selectedModel.isBlank()) {
            settingsError = "Load the models available to your key and select one in Settings."
            screen = AppScreen.SETTINGS
            return
        }

        val selectedSkill = skills.firstOrNull { it.id == activeSkillId }
        val fullBrief = if (selectedSkill == null) brief else
            "Apply this FrameX creative skill: ${selectedSkill.name}.\n${selectedSkill.instruction}\n\nUser brief:\n$brief"

        val now = System.currentTimeMillis()
        val project = FrameXProject(
            id = FrameXStore.newProjectId(),
            title = "New motion project",
            prompt = fullBrief,
            model = selectedModel,
            createdAt = now,
            updatedAt = now,
            status = "queued"
        )
        store.saveProject(project)
        refreshProjects()
        activeProject = project
        runStartedAt = SystemClock.elapsedRealtime()
        runningElapsed = 0L
        jobStage = "Queued"
        jobEvents = emptyList()
        jobProjectId = project.id

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<GenerateMotionWorker>()
            .setInputData(workDataOf(GenerateMotionWorker.KEY_PROJECT_ID to project.id))
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "framex-${project.id}",
            ExistingWorkPolicy.KEEP,
            request
        )
        store.saveActiveWork(request.id.toString(), project.id)
        jobId = request.id.toString()
        prompt = ""
        screen = AppScreen.CREATE
        settingsError = ""
    }

    fun updateProjectSpec(project: FrameXProject, spec: MotionSpec) {
        val updated = project.copy(
            title = spec.projectTitle,
            rawSpecJson = spec.toJson(),
            updatedAt = System.currentTimeMillis()
        )
        store.saveProject(updated)
        activeProject = updated
        refreshProjects()
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            secondary = Gold,
            background = CanvasBg,
            surface = SurfaceA,
            onPrimary = Color(0xFF0B1422),
            onBackground = MainText,
            onSurface = MainText
        )
    ) {
        if (booting) {
            FrameXSplash()
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF101722), CanvasBg, Color(0xFF080A0F))))
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    FrameXHeader(
                        onNew = {
                            screen = AppScreen.CREATE
                            activeProject = null
                            prompt = ""
                        }
                    )
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AnimatedContent(
                            targetState = screen,
                            transitionSpec = {
                                (fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 24 }) togetherWith
                                    (fadeOut(tween(120)) + slideOutVertically(tween(160)) { -it / 30 })
                            },
                            label = "framex-screen"
                        ) { destination ->
                            when (destination) {
                                AppScreen.CREATE -> CreateScreen(
                                    prompt = prompt,
                                    onPromptChange = { prompt = it },
                                    skills = skills,
                                    activeSkillId = activeSkillId,
                                    onSkillSelected = { activeSkillId = it },
                                    isGenerating = isGenerating,
                                    jobStage = jobStage,
                                    jobEvents = jobEvents,
                                    runningElapsed = runningElapsed,
                                    project = activeProject,
                                    onGenerate = { startGeneration() },
                                    onOpenEditor = { screen = AppScreen.EDITOR },
                                    onOpenSettings = { screen = AppScreen.SETTINGS },
                                    onOpenHistory = { screen = AppScreen.HISTORY }
                                )
                                AppScreen.HISTORY -> HistoryScreen(
                                    projects = projects,
                                    onOpen = { activeProject = it; screen = AppScreen.EDITOR },
                                    onDelete = { pendingDelete = it }
                                )
                                AppScreen.EDITOR -> EditorScreen(
                                    project = activeProject,
                                    onProjectChange = { activeProject = it },
                                    onSpecChange = { project, spec -> updateProjectSpec(project, spec) },
                                    onBackToCreate = { screen = AppScreen.CREATE }
                                )
                                AppScreen.SKILLS -> SkillsScreen(
                                    skills = skills,
                                    onCreate = { showSkillDialog = true },
                                    onDelete = { skill ->
                                        store.saveSkills(skills.filterNot { it.id == skill.id })
                                        refreshSkills()
                                        if (activeSkillId == skill.id) activeSkillId = ""
                                    }
                                )
                                AppScreen.SETTINGS -> SettingsScreen(
                                    apiKey = apiKeyDraft,
                                    apiKeySaved = apiKeySaved,
                                    showApiKey = showApiKey,
                                    onApiKeyChange = { apiKeyDraft = it; settingsError = ""; settingsMessage = "" },
                                    onToggleApiKey = { showApiKey = !showApiKey },
                                    onSaveKey = {
                                        runCatching { secureKeyStore.save(apiKeyDraft) }
                                            .onSuccess {
                                                apiKeySaved = true
                                                settingsMessage = "API key encrypted and saved on this device."
                                                settingsError = ""
                                            }
                                            .onFailure { settingsError = it.message ?: "Could not save the API key." }
                                    },
                                    onClearKey = {
                                        secureKeyStore.clear()
                                        apiKeyDraft = ""
                                        apiKeySaved = false
                                        settingsMessage = "Saved API key removed from this device."
                                    },
                                    selectedModel = selectedModel,
                                    onSelectModel = { showModelSheet = true },
                                    onLoadModels = {
                                        val key = secureKeyStore.read()
                                        if (key.isNullOrBlank()) {
                                            settingsError = "Save your API key first."
                                        } else {
                                            scope.launch {
                                                loadingModels = true
                                                settingsError = ""
                                                settingsMessage = ""
                                                try {
                                                    val found = GeminiApi.fetchModels(key)
                                                    availableModels.clear()
                                                    availableModels.addAll(found)
                                                    if (selectedModel.isBlank() && found.isNotEmpty()) {
                                                        selectedModel = found.first().id
                                                        store.saveSelectedModel(selectedModel)
                                                    }
                                                    showModelSheet = true
                                                    settingsMessage = "${found.size} models support generateContent for this key."
                                                } catch (error: Exception) {
                                                    settingsError = error.message ?: "Model discovery failed."
                                                } finally {
                                                    loadingModels = false
                                                }
                                            }
                                        }
                                    },
                                    loadingModels = loadingModels,
                                    message = settingsMessage,
                                    error = settingsError
                                )
                            }
                        }
                    }
                    FrameXNavigation(
                        selected = screen,
                        onSelect = { screen = it }
                    )
                }
            }
        }
    }

    if (showModelSheet) {
        ModalBottomSheet(
            onDismissRequest = { showModelSheet = false },
            containerColor = Color(0xFF151C27),
            contentColor = MainText,
            dragHandle = { Box(Modifier.padding(12.dp).width(38.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f))) }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Gemini model", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Text("Live results from the Models API. Only models supporting generateContent are listed.", color = MutedText, fontSize = 12.sp)
                if (availableModels.isEmpty()) {
                    Text("No compatible models returned for this API key.", color = MutedText)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(availableModels, key = { it.id }) { model ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    selectedModel = model.id
                                    store.saveSelectedModel(model.id)
                                    showModelSheet = false
                                    screen = AppScreen.SETTINGS
                                },
                                accent = if (selectedModel == model.id) Accent else Color.White.copy(alpha = 0.08f)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(model.displayName, fontWeight = FontWeight.SemiBold)
                                        Text(model.id, color = Accent, fontSize = 11.sp)
                                        if (model.description.isNotBlank()) {
                                            Text(model.description, color = MutedText, fontSize = 12.sp)
                                        }
                                    }
                                    if (selectedModel == model.id) {
                                        Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = Accent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingDelete != null) {
        val target = pendingDelete!!
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = Color(0xFF1A202B),
            title = { Text("Do you really want to delete this?") },
            text = { Text("${target.title}\n\nThis will be lost forever.") },
            confirmButton = {
                TextButton(onClick = {
                    store.deleteProject(target.id)
                    if (activeProject?.id == target.id) activeProject = null
                    refreshProjects()
                    pendingDelete = null
                }) { Text("Agree", color = Color(0xFFFF8D8D)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel", color = MainText) }
            }
        )
    }

    if (showSkillDialog) {
        AlertDialog(
            onDismissRequest = { showSkillDialog = false },
            containerColor = Color(0xFF1A202B),
            title = { Text("Create a skill") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newSkillName,
                        onValueChange = { newSkillName = it; skillError = "" },
                        label = { Text("Skill name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newSkillInstruction,
                        onValueChange = { newSkillInstruction = it; skillError = "" },
                        label = { Text("Creative instructions") },
                        minLines = 3
                    )
                    if (skillError.isNotBlank()) Text(skillError, color = Color(0xFFFF8D8D), fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newSkillName.isBlank() || newSkillInstruction.isBlank()) {
                        skillError = "Complete both fields."
                    } else {
                        val created = FrameXSkill(
                            id = FrameXStore.newProjectId(),
                            name = newSkillName.trim().take(48),
                            instruction = newSkillInstruction.trim().take(1200)
                        )
                        store.saveSkills(skills + created)
                        refreshSkills()
                        newSkillName = ""
                        newSkillInstruction = ""
                        showSkillDialog = false
                    }
                }) { Text("Create", color = Accent) }
            },
            dismissButton = { TextButton(onClick = { showSkillDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun FrameXSplash() {
    val transition = rememberInfiniteTransition(label = "splash")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "splash-spin"
    )
    Box(
        modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF111A28), CanvasBg))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(88.dp)) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Accent.copy(alpha = 0.12f), radius = size.minDimension * 0.48f)
                    drawArc(
                        color = Accent,
                        startAngle = spin,
                        sweepAngle = 112f,
                        useCenter = false,
                        style = Stroke(width = 3.5.dp.toPx())
                    )
                }
                Icon(Icons.Outlined.Movie, contentDescription = null, tint = MainText, modifier = Modifier.size(38.dp))
            }
            Text("FrameX", color = MainText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("MOTION GRAPHICS STUDIO", color = MutedText, fontSize = 10.sp, letterSpacing = 2.sp)
            DotThinking()
        }
    }
}

@Composable
private fun FrameXHeader(onNew: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF28466D), Color(0xFF101824))))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Movie, contentDescription = "FrameX", tint = Color(0xFFD5E5FF), modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("FrameX", color = MainText, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("MOTION DESIGN STUDIO", color = MutedText, fontSize = 8.sp, letterSpacing = 1.7.sp)
        }
        IconButton(onClick = onNew) {
            Icon(Icons.Outlined.Add, contentDescription = "New project", tint = MainText)
        }
    }
}

@Composable
private fun FrameXNavigation(selected: AppScreen, onSelect: (AppScreen) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Color(0xFF111722).copy(alpha = 0.96f))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.06f)))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 5.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val items = listOf(
            AppScreen.CREATE to Icons.Outlined.Movie,
            AppScreen.HISTORY to Icons.Outlined.History,
            AppScreen.EDITOR to Icons.Outlined.Edit,
            AppScreen.SKILLS to Icons.Outlined.Psychology,
            AppScreen.SETTINGS to Icons.Outlined.Settings
        )
        items.forEach { (screen, icon) ->
            val active = selected == screen
            Column(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .clickable { onSelect(screen) }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(icon, contentDescription = screen.label, tint = if (active) Accent else MutedText, modifier = Modifier.size(20.dp))
                Text(screen.label, color = if (active) MainText else MutedText, fontSize = 9.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun CreateScreen(
    prompt: String,
    onPromptChange: (String) -> Unit,
    skills: List<FrameXSkill>,
    activeSkillId: String,
    onSkillSelected: (String) -> Unit,
    isGenerating: Boolean,
    jobStage: String,
    jobEvents: List<String>,
    runningElapsed: Long,
    project: FrameXProject?,
    onGenerate: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Make motion mean something.", color = MainText, fontSize = 25.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp)
            Text("Describe the idea. FrameX turns it into an editable scene plan.", color = MutedText, fontSize = 13.sp)
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Tune, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Creative direction", color = MainText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.weight(1f))
                Text("OPTIONAL SKILL", color = MutedText, fontSize = 8.sp, letterSpacing = 1.sp)
            }
            if (skills.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    FilterChip(
                        selected = activeSkillId.isBlank(),
                        onClick = { onSkillSelected("") },
                        label = { Text("None", fontSize = 11.sp) }
                    )
                    skills.forEach { skill ->
                        FilterChip(
                            selected = activeSkillId == skill.id,
                            onClick = { onSkillSelected(skill.id) },
                            label = { Text(skill.name, fontSize = 11.sp) }
                        )
                    }
                }
            }
            OutlinedTextField(
                value = prompt,
                onValueChange = onPromptChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Create a 45-second cinematic product reveal. Start with a quiet macro detail, build into three title beats, then finish on a clean logo lockup...", color = MutedText) },
                minLines = 5,
                maxLines = 9,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent.copy(alpha = 0.65f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
                    focusedTextColor = MainText,
                    unfocusedTextColor = MainText,
                    cursorColor = Accent
                ),
                shape = RoundedCornerShape(17.dp)
            )
            Button(
                onClick = onGenerate,
                enabled = prompt.isNotBlank() && !isGenerating,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF0A1321), disabledContainerColor = Color(0xFF293342), disabledContentColor = MutedText)
            ) {
                Icon(Icons.Outlined.Movie, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isGenerating) "Creating motion plan..." else "Create motion plan", fontWeight = FontWeight.Bold)
            }
            Text("Gemini plans scenes. FrameX validates and previews the returned data.", color = MutedText, fontSize = 10.sp)
        }

        AnimatedVisibility(visible = isGenerating) {
            GlassCard(modifier = Modifier.fillMaxWidth(), accent = Gold.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DotThinking()
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Working on your motion plan", color = MainText, fontWeight = FontWeight.SemiBold)
                        Text(jobStage, color = Gold, fontSize = 12.sp)
                    }
                    Text(formatDuration(runningElapsed), color = MainText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
                if (jobEvents.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        jobEvents.takeLast(5).forEachIndexed { index, event ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(5.dp).clip(CircleShape).background(if (index == jobEvents.lastIndex) Gold else MutedText.copy(alpha = 0.65f)))
                                Spacer(Modifier.width(9.dp))
                                Text(event, color = if (index == jobEvents.lastIndex) Gold else MutedText, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        if (project?.status == "ready" && project.rawSpecJson != null) {
            GlassCard(modifier = Modifier.fillMaxWidth(), accent = Accent.copy(alpha = 0.4f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = Color(0xFF8ED6B0), modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Motion plan ready", color = MainText, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text(formatDuration(project.elapsedMs), color = MutedText, fontSize = 11.sp)
                }
                MotionPreview(project.rawSpecJson)
                Text(project.title, color = MainText, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text("${runCatching { MotionSpec.fromJson(project.rawSpecJson).scenes.size }.getOrDefault(0)} scenes · ${runCatching { formatDuration(MotionSpec.fromJson(project.rawSpecJson).totalDurationMs) }.getOrDefault("--:--:--")} total duration", color = MutedText, fontSize = 11.sp)
                Text("Selesai dalam waktu ${formatDuration(project.elapsedMs)}", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Button(onClick = onOpenEditor, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF0A1321))) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open editor")
                    }
                    TextButton(onClick = onOpenHistory, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = MainText, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("History", color = MainText)
                    }
                }
            }
        } else if (project?.status == "failed") {
            GlassCard(modifier = Modifier.fillMaxWidth(), accent = Color(0xFFFF8585).copy(alpha = 0.5f)) {
                Text("Generation failed", color = Color(0xFFFFA0A0), fontWeight = FontWeight.SemiBold)
                Text(project.error ?: "An unexpected error occurred.", color = MainText, fontSize = 12.sp)
                Text("Check the API key, model access, and network connection in Settings.", color = MutedText, fontSize = 11.sp)
                TextButton(onClick = onOpenSettings) { Text("Open Settings", color = Accent) }
            }
        }

        if (!isGenerating && project == null) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("A more deliberate way to make motion.", color = MainText, fontWeight = FontWeight.SemiBold)
                Text("No template footage. No fake activity feed. Your brief becomes real scene data that can be inspected, revised, and saved.", color = MutedText, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
    }
}

@Composable
private fun HistoryScreen(
    projects: List<FrameXProject>,
    onOpen: (FrameXProject) -> Unit,
    onDelete: (FrameXProject) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 12.dp)) {
        Text("Your projects", color = MainText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("Saved privately on this device.", color = MutedText, fontSize = 12.sp)
        Spacer(Modifier.height(16.dp))
        if (projects.isEmpty()) {
            EmptyPanel("No saved motion plans yet", "Create a scene plan and it will appear here.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 22.dp)) {
                items(projects, key = { it.id }) { project ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(project.title, color = MainText, fontWeight = FontWeight.SemiBold)
                                Text("${project.status.uppercase()} · ${formatDuration(project.elapsedMs)}", color = MutedText, fontSize = 10.sp)
                            }
                            IconButton(onClick = { onDelete(project) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete project", tint = Color(0xFFFF9696))
                            }
                        }
                        if (project.rawSpecJson != null) {
                            MotionPreview(project.rawSpecJson, modifier = Modifier.fillMaxWidth())
                            TextButton(onClick = { onOpen(project) }) {
                                Text("Open project", color = Accent)
                            }
                        } else {
                            Text(project.error ?: project.prompt.take(110), color = MutedText, fontSize = 11.sp, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorScreen(
    project: FrameXProject?,
    onProjectChange: (FrameXProject?) -> Unit,
    onSpecChange: (FrameXProject, MotionSpec) -> Unit,
    onBackToCreate: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Text("Motion editor", color = MainText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        if (project?.rawSpecJson == null) {
            EmptyPanel("Choose a generated project", "Create a motion plan first, or open one from History.")
            TextButton(onClick = onBackToCreate) { Text("Go to Create", color = Accent) }
        } else {
            val spec = remember(project.rawSpecJson) {
                runCatching { MotionSpec.fromJson(project.rawSpecJson) }.getOrNull()
            }
            if (spec == null) {
                EmptyPanel("Scene data could not be opened", "This project contains invalid scene data.")
            } else {
                Text(project.title, color = MutedText, fontSize = 12.sp)
                MotionPreview(project.rawSpecJson, modifier = Modifier.fillMaxWidth())
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Timeline", color = MainText, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text("${spec.scenes.size} scenes · ${formatDuration(spec.totalDurationMs)} · ${spec.fps} FPS", color = MutedText, fontSize = 11.sp)
                    spec.scenes.forEachIndexed { index, scene ->
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.035f)).padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("SCENE ${(index + 1).toString().padStart(2, '0')}", color = Accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Spacer(Modifier.weight(1f))
                                Text("${formatDuration(scene.startMs)} → ${formatDuration(scene.startMs + scene.durationMs)}", color = MutedText, fontSize = 9.sp)
                            }
                            Text(scene.title, color = MainText, fontWeight = FontWeight.Medium)
                            Text(scene.subtitle, color = MutedText, fontSize = 11.sp)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Duration", color = MutedText, fontSize = 10.sp)
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = {
                                    val revised = reflowScenes(spec.scenes.mapIndexed { i, item ->
                                        if (i == index) item.copy(durationMs = (item.durationMs - 500L).coerceAtLeast(1000L)) else item
                                    })
                                    onSpecChange(project, spec.copy(scenes = revised, totalDurationMs = revised.sumOf { it.durationMs }))
                                }) { Text("− 0.5s", color = MainText) }
                                Text(formatDuration(scene.durationMs), color = Accent, fontSize = 11.sp)
                                TextButton(onClick = {
                                    val revised = reflowScenes(spec.scenes.mapIndexed { i, item ->
                                        if (i == index) item.copy(durationMs = (item.durationMs + 500L).coerceAtMost(120000L)) else item
                                    })
                                    onSpecChange(project, spec.copy(scenes = revised, totalDurationMs = revised.sumOf { it.durationMs }))
                                }) { Text("+ 0.5s", color = MainText) }
                            }
                        }
                    }
                }
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Editor scope", color = MainText, fontWeight = FontWeight.SemiBold)
                    Text("Scene order, timing, and the motion preview are editable in this foundation. Multi-track audio/video layers, keyframe handles, transitions between media clips, and MP4 export are part of the next render-engine phase and are not presented as working controls yet.", color = MutedText, fontSize = 11.sp, lineHeight = 17.sp)
                }
            }
        }
    }
}

private fun reflowScenes(scenes: List<MotionScene>): List<MotionScene> {
    var cursor = 0L
    return scenes.map { scene ->
        scene.copy(startMs = cursor).also { cursor += it.durationMs }
    }
}

@Composable
private fun SkillsScreen(
    skills: List<FrameXSkill>,
    onCreate: () -> Unit,
    onDelete: (FrameXSkill) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 12.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Creative skills", color = MainText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Reusable art direction for your next brief.", color = MutedText, fontSize = 12.sp)
            }
            Button(onClick = onCreate, shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF0A1321))) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("New")
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 18.dp)) {
            items(skills, key = { it.id }) { skill ->
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(skill.name, color = MainText, fontWeight = FontWeight.SemiBold)
                            Text(if (skill.builtIn) "FRAME X LIBRARY" else "YOUR SKILL", color = Accent, fontSize = 8.sp, letterSpacing = 1.sp)
                        }
                        if (!skill.builtIn) {
                            IconButton(onClick = { onDelete(skill) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete skill", tint = Color(0xFFFF9696))
                            }
                        }
                    }
                    Text(skill.instruction, color = MutedText, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    apiKey: String,
    apiKeySaved: Boolean,
    showApiKey: Boolean,
    onApiKeyChange: (String) -> Unit,
    onToggleApiKey: () -> Unit,
    onSaveKey: () -> Unit,
    onClearKey: () -> Unit,
    selectedModel: String,
    onSelectModel: () -> Unit,
    onLoadModels: () -> Unit,
    loadingModels: Boolean,
    message: String,
    error: String
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings", color = MainText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("Connect the model and configure FrameX.", color = MutedText, fontSize = 12.sp)
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Key, contentDescription = null, tint = Accent)
                Spacer(Modifier.width(8.dp))
                Text("Gemini API key", color = MainText, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(if (apiKeySaved) "SAVED LOCALLY" else "NOT CONNECTED", color = if (apiKeySaved) Color(0xFF8ED6B0) else MutedText, fontSize = 8.sp, letterSpacing = 0.8.sp)
            }
            OutlinedTextField(
                value = apiKey,
                onValueChange = onApiKeyChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Paste Gemini API key") },
                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = onToggleApiKey) {
                        Icon(if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = "Toggle API key visibility", tint = MutedText)
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent.copy(alpha = 0.65f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
                    focusedTextColor = MainText,
                    unfocusedTextColor = MainText,
                    cursorColor = Accent
                ),
                shape = RoundedCornerShape(14.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSaveKey, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF0A1321))) {
                    Text("Save key")
                }
                TextButton(onClick = onClearKey, enabled = apiKeySaved) { Text("Remove", color = Color(0xFFFF9A9A)) }
            }
            Text("The key is encrypted at rest with Android Keystore. It is never committed to GitHub. A key used by a mobile app is still exposed to the app's runtime and should be treated as a personal credential.", color = MutedText, fontSize = 10.sp, lineHeight = 15.sp)
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("AI model", color = MainText, fontWeight = FontWeight.SemiBold)
            Text(if (selectedModel.isBlank()) "No model selected" else selectedModel, color = Accent, fontSize = 12.sp)
            Button(
                onClick = onLoadModels,
                enabled = !loadingModels,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SurfaceB, contentColor = MainText)
            ) {
                if (loadingModels) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = Accent, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Loading models")
                } else {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("Load available models")
                }
            }
            TextButton(onClick = onSelectModel, enabled = selectedModel.isNotBlank()) {
                Text("Open custom model selector", color = Accent)
            }
            Text("The selector is populated from your Gemini API account. FrameX does not invent or mask model names.", color = MutedText, fontSize = 10.sp)
        }

        if (message.isNotBlank()) {
            GlassCard(modifier = Modifier.fillMaxWidth(), accent = Color(0xFF8ED6B0).copy(alpha = 0.35f)) {
                Text(message, color = Color(0xFF9CE3BD), fontSize = 12.sp)
            }
        }
        if (error.isNotBlank()) {
            GlassCard(modifier = Modifier.fillMaxWidth(), accent = Color(0xFFFF8585).copy(alpha = 0.4f)) {
                Text(error, color = Color(0xFFFFA0A0), fontSize = 12.sp)
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("Device & privacy", color = MainText, fontWeight = FontWeight.SemiBold)
            Text("Projects and skills stay in this app's local storage. Notification permission is requested for generation updates. Android may limit background execution under power-saving policies; WorkManager persists and schedules eligible work but cannot promise that the OS will never stop a task.", color = MutedText, fontSize = 11.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun MotionPreview(rawJson: String, modifier: Modifier = Modifier) {
    val spec = remember(rawJson) { runCatching { MotionSpec.fromJson(rawJson) }.getOrNull() }
    if (spec == null) {
        EmptyPanel("Preview unavailable", "The motion scene data could not be parsed.")
        return
    }
    var elapsed by remember(rawJson) { mutableLongStateOf(0L) }
    LaunchedEffect(rawJson, spec.totalDurationMs) {
        val started = SystemClock.elapsedRealtime()
        while (true) {
            elapsed = (SystemClock.elapsedRealtime() - started) % spec.totalDurationMs.coerceAtLeast(1L)
            delay(16)
        }
    }
    val sceneIndex = spec.scenes.indexOfLast { elapsed >= it.startMs }.coerceAtLeast(0)
    val scene = spec.scenes[sceneIndex]
    val progress = ((elapsed - scene.startMs).toFloat() / scene.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val entry = (progress / 0.22f).coerceIn(0f, 1f)
    val bg = parseHexColor(scene.background)
    val accent = parseHexColor(scene.accent)

    Box(
        modifier = modifier.aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp)).background(bg)
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(bg)
            val horizontal = when (scene.motion) {
                "slide_left" -> 1.2f - 0.45f * entry
                "orbit" -> 0.73f + 0.08f * cos(progress * 2f * PI.toFloat())
                else -> 0.78f
            }
            val vertical = when (scene.motion) {
                "fade_up" -> 0.30f + 0.09f * (1f - entry)
                "orbit" -> 0.26f + 0.08f * sin(progress * 2f * PI.toFloat())
                else -> 0.28f
            }
            drawCircle(accent.copy(alpha = 0.10f), radius = size.minDimension * 0.40f, center = Offset(size.width * horizontal, size.height * vertical))
            drawCircle(accent.copy(alpha = 0.28f), radius = size.minDimension * (0.12f + 0.025f * sin(progress * PI.toFloat())), center = Offset(size.width * horizontal, size.height * vertical))
            drawCircle(accent.copy(alpha = 0.72f), radius = size.minDimension * 0.014f, center = Offset(size.width * (0.16f + progress * 0.10f), size.height * 0.78f))
            drawLine(accent.copy(alpha = 0.38f), Offset(size.width * 0.08f, size.height * 0.83f), Offset(size.width * (0.28f + progress * 0.15f), size.height * 0.83f), strokeWidth = 1.2.dp.toPx())
        }
        Column(
            modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth(0.76f).padding(start = 20.dp, end = 8.dp)
                .graphicsLayer { alpha = entry; translationY = (1f - entry) * 22.dp.toPx() },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(scene.title, color = MainText, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp, maxLines = 3)
            if (scene.subtitle.isNotBlank()) {
                Text(scene.subtitle, color = MainText.copy(alpha = 0.76f), fontSize = 10.sp, lineHeight = 15.sp, maxLines = 3)
            }
        }
        Text(
            text = "SCENE ${(sceneIndex + 1).toString().padStart(2, '0')} / ${spec.scenes.size.toString().padStart(2, '0')}",
            color = MainText.copy(alpha = 0.58f),
            fontSize = 8.sp,
            letterSpacing = 1.1.sp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
        )
    }
}

private fun parseHexColor(value: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(value)) }.getOrDefault(Color(0xFF0B1020))

@Composable
private fun DotThinking() {
    val transition = rememberInfiniteTransition(label = "framex-thinking")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1250, easing = LinearEasing), RepeatMode.Restart),
        label = "dots-phase"
    )
    Canvas(Modifier.width(74.dp).height(25.dp)) {
        val count = 7
        for (index in 0 until count) {
            val offset = index * 0.72f
            val wave = (sin(phase + offset) + 1f) / 2f
            val radius = 2.2.dp.toPx() + wave * 1.6.dp.toPx()
            val x = (index + 0.6f) * size.width / (count + 0.2f)
            val y = size.height / 2f - wave * 5.dp.toPx()
            drawCircle(
                color = Accent.copy(alpha = 0.38f + wave * 0.62f),
                radius = radius,
                center = Offset(x, y)
            )
        }
    }
}

@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    accent: Color = Color.White.copy(alpha = 0.10f),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1B2431).copy(alpha = 0.91f), Color(0xFF111720).copy(alpha = 0.94f))))
            .border(BorderStroke(1.dp, accent), RoundedCornerShape(22.dp))
            .padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
        content = content
    )
}

@Composable
private fun EmptyPanel(title: String, description: String) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(title, color = MainText, fontWeight = FontWeight.SemiBold)
        Text(description, color = MutedText, fontSize = 12.sp, lineHeight = 18.sp)
    }
}
