package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.GithubRepoItem
import com.example.data.ProjectRecord
import com.example.data.SanitizedEnvStatus
import com.example.data.filterGithubRepos
import com.example.ui.components.SelectOption
import com.example.ui.components.TugGoldButton
import com.example.ui.components.TugOutlineGoldButton
import com.example.ui.components.TugSectionCard
import com.example.ui.components.TugSelectField
import com.example.ui.components.TugTextField
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TugAmber
import com.example.ui.theme.TugBlack
import com.example.ui.theme.TugBorder
import com.example.ui.theme.TugEmerald
import com.example.ui.theme.TugGold
import com.example.ui.theme.TugGoldLight
import com.example.ui.theme.TugObsidian
import com.example.ui.theme.TugRose
import com.example.ui.theme.TugTextMuted
import com.example.ui.theme.TugTextPrimary
import com.example.ui.theme.TugTextSecondary

@Composable
fun ProjectStudioScreen(
    envStatus: SanitizedEnvStatus?,
    projects: List<ProjectRecord>,
    selectedProject: ProjectRecord?,
    ghRepos: List<GithubRepoItem>,
    ghLoading: Boolean,
    ghError: String?,
    cloningRepoFullName: String?,
    workspaceFiles: List<String>,
    activeFile: String?,
    fileContent: String,
    creatingProject: Boolean,
    createMessage: String?,
    aiRunning: Boolean,
    aiStatus: Pair<Boolean, String>?,
    onSelectProject: (String) -> Unit,
    onCreateProject: (name: String, desc: String, platform: String, packageId: String) -> Unit,
    onFetchGithubRepos: (user: String) -> Unit,
    onCloneRepo: (GithubRepoItem) -> Unit,
    onSelectFile: (String) -> Unit,
    onRunAiScaffold: (projectId: String, instruction: String, provider: String, model: String) -> Unit,
    onQuickBuild: (projectId: String, target: String) -> Unit,
) {
    val context = LocalContext.current
    var studioMode by remember { mutableStateOf("scratch") }

    // Scratch creator inputs
    var appName by remember { mutableStateOf("") }
    var appDesc by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf("hybrid") }
    var packageId by remember { mutableStateOf("") }

    // GitHub filter inputs
    var ghUser by remember(envStatus?.GITHUB_DEFAULT_USER) {
        mutableStateOf(envStatus?.GITHUB_DEFAULT_USER?.ifBlank { "tairipascacio-design" } ?: "tairipascacio-design")
    }
    var ghQuery by remember { mutableStateOf("") }
    var ghLang by remember { mutableStateOf("ALL") }

    // AI Orchestrator inputs
    var aiProvider by remember { mutableStateOf("gemini") }
    var aiPrompt by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var voiceFeedback by remember { mutableStateOf<String?>(null) }

    val configuredGeminiModel = envStatus?.GEMINI_MODEL?.ifBlank { "gemini-2.5-flash" } ?: "gemini-2.5-flash"
    val configuredCustomModel = envStatus?.CUSTOM_AI_MODEL?.ifBlank { "warcore-local-v1" } ?: "warcore-local-v1"

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    voiceFeedback = "Escuchando dictado..."
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    isListening = false
                }

                override fun onError(error: Int) {
                    isListening = false
                    voiceFeedback = "Dictado detenido (código $error)."
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!spoken.isNullOrBlank()) {
                        aiPrompt = if (aiPrompt.isBlank()) spoken else "${aiPrompt.trim()} $spoken"
                        voiceFeedback = null
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            },
        )
        onDispose {
            speechRecognizer?.destroy()
        }
    }

    fun startSpeechDictation() {
        if (speechRecognizer == null) {
            voiceFeedback = "El dispositivo no cuenta con servicio de reconocimiento de voz."
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
        }
        speechRecognizer.startListening(intent)
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startSpeechDictation()
        } else {
            voiceFeedback = "Permiso de micrófono denegado."
        }
    }

    val availableLanguages = remember(ghRepos) {
        listOf("ALL") + ghRepos.map { it.language }.filter { it.isNotBlank() }.distinct()
    }
    val filteredRepos = remember(ghRepos, ghQuery, ghLang) {
        filterGithubRepos(ghRepos, ghQuery, ghLang)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Card 1: New Application / GitHub Importer
        TugSectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Nueva Aplicación",
                    style = MaterialTheme.typography.titleMedium,
                    color = TugGoldLight,
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TugBlack,
                    border = BorderStroke(1.dp, TugBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ModeChip(
                            text = "Desde cero",
                            selected = studioMode == "scratch",
                            onClick = { studioMode = "scratch" },
                            testTag = "mode_scratch_button",
                        )
                        ModeChip(
                            text = "GitHub",
                            selected = studioMode == "github",
                            onClick = {
                                studioMode = "github"
                                if (ghRepos.isEmpty()) onFetchGithubRepos(ghUser)
                            },
                            testTag = "mode_github_button",
                        )
                    }
                }
            }

            HorizontalDivider(color = TugBorder)

            if (studioMode == "scratch") {
                TugTextField(
                    label = "Nombre de la aplicación",
                    value = appName,
                    onValueChange = { appName = it },
                    placeholder = "Ej. Control Flota VIP",
                    testTag = "scratch_name_input",
                )

                TugSelectField(
                    label = "Objetivo",
                    selectedValue = platform,
                    options = listOf(
                        SelectOption("hybrid", "Web + Android (.APK / .AAB)"),
                        SelectOption("android", "Android Nativo / Capacitor"),
                        SelectOption("web", "Aplicación Web Autónoma"),
                    ),
                    onSelect = { platform = it },
                    testTag = "scratch_platform_select",
                )

                TugTextField(
                    label = "Package ID (opcional)",
                    value = packageId,
                    onValueChange = { packageId = it },
                    placeholder = "com.tug777.miapp",
                    mono = true,
                    testTag = "scratch_package_input",
                )

                TugTextField(
                    label = "Descripción / Especificación inicial",
                    value = appDesc,
                    onValueChange = { appDesc = it },
                    placeholder = "Describe funcionalidades, pantallas o arquitectura...",
                    singleLine = false,
                    minLines = 3,
                    testTag = "scratch_desc_input",
                )

                if (!createMessage.isNullOrBlank()) {
                    Text(
                        text = createMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = TugGoldLight,
                    )
                }

                TugGoldButton(
                    text = if (creatingProject) "Creando workspace..." else "Crear Proyecto en Workspace",
                    icon = Icons.Default.Add,
                    loading = creatingProject,
                    onClick = {
                        onCreateProject(appName, appDesc, platform, packageId)
                        if (appName.isNotBlank()) {
                            appName = ""
                            appDesc = ""
                            packageId = ""
                        }
                    },
                    testTag = "create_project_button",
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TugTextField(
                        label = "",
                        value = ghUser,
                        onValueChange = { ghUser = it },
                        placeholder = "tairipascacio-design",
                        modifier = Modifier.weight(1f),
                        testTag = "github_user_input",
                    )
                    TugOutlineGoldButton(
                        text = if (ghLoading) "Buscando..." else "Cargar Repos",
                        enabled = !ghLoading,
                        onClick = { onFetchGithubRepos(ghUser) },
                        testTag = "load_github_repos_button",
                    )
                }

                TugTextField(
                    label = "",
                    value = ghQuery,
                    onValueChange = { ghQuery = it },
                    placeholder = "Filtrar por nombre...",
                    testTag = "github_filter_input",
                )

                TugSelectField(
                    label = "Lenguaje",
                    selectedValue = ghLang,
                    options = availableLanguages.map { lang ->
                        SelectOption(lang, if (lang == "ALL") "Todos los lenguajes" else lang)
                    },
                    onSelect = { ghLang = it },
                    testTag = "github_lang_select",
                )

                if (!ghError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TugRose.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, TugRose.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = ghError,
                            style = MaterialTheme.typography.bodySmall,
                            color = TugRose,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                if (ghLoading) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(color = TugGold, modifier = Modifier.size(24.dp))
                        Text(
                            text = "Consultando GitHub API para $ghUser...",
                            style = MaterialTheme.typography.bodySmall,
                            color = TugTextSecondary,
                        )
                    }
                } else if (filteredRepos.isEmpty()) {
                    Text(
                        text = "No se encontraron repositorios con el filtro actual.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TugTextMuted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        filteredRepos.forEach { repo ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = TugBlack,
                                border = BorderStroke(1.dp, TugBorder),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = repo.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = TugTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${repo.language} · ${repo.defaultBranch} · ${repo.stars} ★",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TugTextSecondary,
                                        )
                                    }
                                    TugOutlineGoldButton(
                                        text = if (cloningRepoFullName == repo.fullName) "Clonando..." else "Clonar",
                                        enabled = cloningRepoFullName != repo.fullName,
                                        onClick = { onCloneRepo(repo) },
                                        testTag = "clone_repo_button_${repo.id}",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Card 2: Project Manager
        TugSectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Gestor de Proyectos",
                    style = MaterialTheme.typography.titleMedium,
                    color = TugGoldLight,
                )
                Text(
                    text = "${projects.size} en workspace",
                    style = MaterialTheme.typography.labelMedium,
                    color = TugTextSecondary,
                )
            }

            HorizontalDivider(color = TugBorder)

            if (projects.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = TugBlack,
                    border = BorderStroke(1.dp, TugBorder),
                ) {
                    Text(
                        text = "Aún no hay proyectos en el workspace. Crea uno desde cero o clona un repositorio desde GitHub.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TugTextMuted,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    projects.forEach { proj ->
                        val isSelected = selectedProject?.id == proj.id
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectProject(proj.id) }
                                .testTag("project_item_${proj.slug}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) TugObsidian else TugBlack,
                            border = BorderStroke(1.dp, if (isSelected) TugGold else TugBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = proj.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = TugTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "v${proj.version} · ${proj.platform.uppercase()} · ${if (proj.source == "github") "GitHub" else "Local"} · ${proj.status}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TugTextSecondary,
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmallActionChip(
                                        label = "Web",
                                        gold = false,
                                        onClick = { onQuickBuild(proj.id, "web") },
                                        testTag = "quick_web_${proj.slug}",
                                    )
                                    SmallActionChip(
                                        label = ".APK",
                                        gold = true,
                                        onClick = { onQuickBuild(proj.id, "apk") },
                                        testTag = "quick_apk_${proj.slug}",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Card 3: /v1/ai Code Orchestrator
        TugSectionCard {
            Text(
                text = "Orquestador de Código IA (/v1/ai)",
                style = MaterialTheme.typography.titleMedium,
                color = TugGoldLight,
            )
            Text(
                text = if (selectedProject != null) {
                    "Workspace activo: ${selectedProject.workspacePath}"
                } else {
                    "Selecciona o crea un proyecto para generar o modificar archivos"
                },
                style = MaterialTheme.typography.bodySmall,
                color = TugTextSecondary,
            )

            if (selectedProject != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TugOutlineGoldButton(
                        text = "Compilar .APK",
                        icon = Icons.Default.Build,
                        onClick = { onQuickBuild(selectedProject.id, "apk") },
                        testTag = "orchestrator_build_apk_button",
                    )
                    TugOutlineGoldButton(
                        text = ".AAB",
                        onClick = { onQuickBuild(selectedProject.id, "aab") },
                        testTag = "orchestrator_build_aab_button",
                    )
                }
            }

            HorizontalDivider(color = TugBorder)

            TugSelectField(
                label = "Modelo / Ruta:",
                selectedValue = aiProvider,
                options = listOf(
                    SelectOption("gemini", "Gemini ($configuredGeminiModel · .env)"),
                    SelectOption("custom", "Endpoint Propio ($configuredCustomModel)"),
                ),
                onSelect = { aiProvider = it },
                testTag = "ai_provider_select",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TugTextField(
                    label = "",
                    value = aiPrompt,
                    onValueChange = { aiPrompt = it },
                    enabled = selectedProject != null,
                    singleLine = false,
                    minLines = 3,
                    placeholder = if (selectedProject != null) {
                        "Ej. Construye una pantalla de inicio en negro y dorado y guarda en index.html..."
                    } else {
                        "Primero crea o clona un proyecto..."
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "ai_prompt_input",
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isListening) TugGold.copy(alpha = 0.2f) else TugBlack,
                    border = BorderStroke(1.dp, if (isListening) TugGold else TugBorder),
                ) {
                    IconButton(
                        onClick = {
                            if (isListening) {
                                speechRecognizer?.stopListening()
                                isListening = false
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    startSpeechDictation()
                                } else {
                                    audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("voice_dictation_button"),
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = "Dictado por voz",
                            tint = if (isListening) TugGold else TugTextSecondary,
                        )
                    }
                }
            }

            if (!voiceFeedback.isNullOrBlank()) {
                Text(
                    text = voiceFeedback!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = TugAmber,
                )
            }

            Text(
                text = "Cada cambio auto-inyecta la marca de agua tug777 obligatoria antes de compilar.",
                style = MaterialTheme.typography.bodySmall,
                color = TugTextMuted,
            )

            TugGoldButton(
                text = if (aiRunning) "Orquestando código..." else "Generar / Modificar en Workspace",
                icon = Icons.Default.AutoAwesome,
                enabled = selectedProject != null && aiPrompt.isNotBlank(),
                loading = aiRunning,
                onClick = {
                    selectedProject?.let { proj ->
                        val model = if (aiProvider == "gemini") configuredGeminiModel else configuredCustomModel
                        onRunAiScaffold(proj.id, aiPrompt, aiProvider, model)
                        aiPrompt = ""
                    }
                },
                testTag = "run_ai_scaffold_button",
            )

            aiStatus?.let { (ok, msg) ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (ok) TugEmerald.copy(alpha = 0.14f) else TugRose.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, (if (ok) TugEmerald else TugRose).copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ok) TugEmerald else TugRose,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        }

        // Card 4: Workspace Files Inspector
        TugSectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Code,
                        contentDescription = null,
                        tint = TugGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Archivos del Workspace",
                        style = MaterialTheme.typography.titleMedium,
                        color = TugGoldLight,
                    )
                }
                selectedProject?.let {
                    Text(
                        text = it.packageId,
                        style = MaterialTheme.typography.labelMedium,
                        color = TugTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            HorizontalDivider(color = TugBorder)

            if (selectedProject == null) {
                Text(
                    text = "Sin proyecto seleccionado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TugTextMuted,
                )
            } else {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    workspaceFiles.forEach { file ->
                        val active = activeFile == file
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clickable { onSelectFile(file) }
                                .testTag("workspace_file_${file.replace("/", "_")}"),
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) TugGold.copy(alpha = 0.18f) else TugBlack,
                            border = BorderStroke(1.dp, if (active) TugGold else TugBorder),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = file,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) TugGoldLight else TugTextSecondary,
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = TugBlack,
                    border = BorderStroke(1.dp, TugBorder),
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(TugObsidian)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = activeFile ?: "Selecciona un archivo",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = TugGold,
                            )
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                tint = TugTextMuted,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        HorizontalDivider(color = TugBorder)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 240.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                        ) {
                            Text(
                                text = fileContent.ifBlank {
                                    "// Selecciona un archivo del árbol para inspeccionar su contenido"
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = TugTextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) TugGold else TugBlack)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = if (selected) TugObsidian else TugTextSecondary,
        )
    }
}

@Composable
private fun SmallActionChip(
    label: String,
    gold: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(8.dp),
        color = TugBlack,
        border = BorderStroke(1.dp, if (gold) TugGold.copy(alpha = 0.6f) else TugBorder),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = if (gold) TugGold else TugTextPrimary,
            )
        }
    }
}
