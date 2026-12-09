package com.example

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BuildRecord
import com.example.data.GithubRepoItem
import com.example.data.LogEntry
import com.example.data.ProjectRecord
import com.example.data.QrMetadataResult
import com.example.data.SanitizedEnvStatus
import com.example.data.TopologyStatus
import com.example.data.TugRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ActiveTab {
    PROJECTS,
    BUILD,
    DISTRIBUTION,
    INFRA,
}

data class MainUiState(
    val showSplash: Boolean = true,
    val authChecked: Boolean = false,
    val authenticated: Boolean = false,
    val authUser: String? = null,
    val needsSetup: Boolean = false,
    val authLoading: Boolean = false,
    val authError: String? = null,
    val apiBaseUrl: String = "",
    val activeTab: ActiveTab = ActiveTab.PROJECTS,
    val topology: TopologyStatus? = null,
    val topoLoading: Boolean = false,
    val envStatus: SanitizedEnvStatus? = null,
    val projects: List<ProjectRecord> = emptyList(),
    val selectedProjectId: String? = null,
    val builds: List<BuildRecord> = emptyList(),
    val selectedBuildId: String? = null,
    val logs: List<LogEntry> = emptyList(),
    val creatingProject: Boolean = false,
    val createMessage: String? = null,
    val ghRepos: List<GithubRepoItem> = emptyList(),
    val ghLoading: Boolean = false,
    val ghError: String? = null,
    val cloningRepoFullName: String? = null,
    val workspaceFiles: List<String> = emptyList(),
    val activeFile: String? = null,
    val fileContent: String = "",
    val aiRunning: Boolean = false,
    val aiStatus: Pair<Boolean, String>? = null,
    val hubSaving: Boolean = false,
    val hubFeedback: Pair<Boolean, String>? = null,
    val envSaving: Boolean = false,
    val generatingKeystore: Boolean = false,
    val envFeedback: Pair<Boolean, String>? = null,
) {
    val selectedProject: ProjectRecord?
        get() = projects.firstOrNull { it.id == selectedProjectId } ?: projects.firstOrNull()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = TugRepository(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var sseJob: Job? = null
    private var pollJob: Job? = null

    init {
        viewModelScope.launch {
            val base = repo.getConfiguredApiUrl()
            _uiState.update { it.copy(apiBaseUrl = base) }
            checkAuth()
        }
        viewModelScope.launch {
            repo.observeProjects().collect { list ->
                _uiState.update { state ->
                    val resolvedSelected = state.selectedProjectId
                        ?.takeIf { id -> list.any { it.id == id } }
                        ?: list.firstOrNull()?.id
                    state.copy(
                        projects = list,
                        selectedProjectId = resolvedSelected,
                    )
                }
            }
        }
        viewModelScope.launch {
            repo.observeBuilds().collect { list ->
                _uiState.update { state ->
                    val resolvedSelected = state.selectedBuildId
                        ?.takeIf { id -> list.any { it.id == id } }
                        ?: list.firstOrNull()?.id
                    state.copy(
                        builds = list,
                        selectedBuildId = resolvedSelected,
                    )
                }
            }
        }
    }

    fun dismissSplash() {
        _uiState.update { it.copy(showSplash = false) }
    }

    fun selectTab(tab: ActiveTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun checkAuth() {
        viewModelScope.launch {
            val status = repo.checkAuthStatus()
            _uiState.update {
                it.copy(
                    authChecked = true,
                    authenticated = status.authenticated,
                    authUser = status.user,
                    needsSetup = status.needsSetup,
                    authError = status.error,
                )
            }
            if (status.authenticated) {
                startAuthenticatedSync()
            }
        }
    }

    fun submitAuth(serverUrl: String, username: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authLoading = true, authError = null) }
            val result = repo.submitAuth(
                serverUrl = serverUrl,
                username = username,
                password = password,
                isSetup = _uiState.value.needsSetup,
            )
            val updatedUrl = repo.getConfiguredApiUrl()
            _uiState.update {
                it.copy(
                    authLoading = false,
                    authenticated = result.authenticated,
                    authUser = result.user,
                    needsSetup = result.needsSetup,
                    authError = if (result.ok) null else result.error,
                    apiBaseUrl = updatedUrl,
                )
            }
            if (result.authenticated) {
                startAuthenticatedSync()
            }
        }
    }

    fun enterLocalWorkspaceMode() {
        viewModelScope.launch {
            val result = repo.enterLocalWorkspaceMode()
            _uiState.update {
                it.copy(
                    authenticated = result.authenticated,
                    authUser = result.user,
                    needsSetup = false,
                    authError = null,
                    apiBaseUrl = "",
                )
            }
            startAuthenticatedSync()
        }
    }

    fun logout() {
        viewModelScope.launch {
            stopStreams()
            repo.logout()
            _uiState.update {
                it.copy(
                    authenticated = false,
                    authUser = null,
                    logs = emptyList(),
                )
            }
        }
    }

    private fun startAuthenticatedSync() {
        refreshTopology()
        syncWorkspace()
        startStreams()
    }

    fun refreshTopology() {
        viewModelScope.launch {
            _uiState.update { it.copy(topoLoading = true) }
            val (topo, env) = repo.fetchTopologyAndEnv()
            val url = repo.getConfiguredApiUrl()
            _uiState.update {
                it.copy(
                    topology = topo,
                    envStatus = env,
                    topoLoading = false,
                    apiBaseUrl = url,
                )
            }
        }
    }

    private fun syncWorkspace() {
        viewModelScope.launch {
            repo.syncWorkspaceData().onSuccess { (projects, builds) ->
                _uiState.update { state ->
                    val selectedProj = state.selectedProjectId
                        ?.takeIf { id -> projects.any { it.id == id } }
                        ?: projects.firstOrNull()?.id
                    val selectedBld = state.selectedBuildId
                        ?.takeIf { id -> builds.any { it.id == id } }
                        ?: builds.firstOrNull()?.id
                    state.copy(
                        projects = projects,
                        selectedProjectId = selectedProj,
                        builds = builds,
                        selectedBuildId = selectedBld,
                    )
                }
                _uiState.value.selectedProject?.let { loadProjectFiles(it) }
            }.onFailure { err ->
                if (err is SecurityException && err.message == "SESSION_EXPIRED") {
                    _uiState.update { it.copy(authenticated = false) }
                }
            }
        }
    }

    private fun startStreams() {
        stopStreams()
        sseJob = viewModelScope.launch {
            repo.streamLogs().collect { entries ->
                _uiState.update { it.copy(logs = entries) }
            }
        }
        pollJob = viewModelScope.launch {
            while (true) {
                delay(4500)
                if (_uiState.value.authenticated && _uiState.value.apiBaseUrl.isNotBlank()) {
                    repo.syncWorkspaceData().onSuccess { (projects, builds) ->
                        _uiState.update { state ->
                            state.copy(
                                projects = projects,
                                builds = builds,
                                selectedBuildId = state.selectedBuildId ?: builds.firstOrNull()?.id,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun stopStreams() {
        sseJob?.cancel()
        sseJob = null
        pollJob?.cancel()
        pollJob = null
    }

    fun selectProject(projectId: String) {
        _uiState.update { it.copy(selectedProjectId = projectId) }
        val proj = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        loadProjectFiles(proj)
    }

    private fun loadProjectFiles(project: ProjectRecord) {
        viewModelScope.launch {
            val files = repo.listProjectFiles(project)
            val defaultFile = files.firstOrNull { it == "index.html" } ?: files.firstOrNull()
            _uiState.update {
                it.copy(
                    workspaceFiles = files,
                    activeFile = defaultFile,
                    fileContent = "",
                )
            }
            if (defaultFile != null) {
                val content = repo.readProjectFile(project, defaultFile)
                _uiState.update { it.copy(fileContent = content) }
            }
        }
    }

    fun selectWorkspaceFile(relativePath: String) {
        val project = _uiState.value.selectedProject ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(activeFile = relativePath) }
            val content = repo.readProjectFile(project, relativePath)
            _uiState.update { it.copy(fileContent = content) }
        }
    }

    fun createProject(name: String, desc: String, platform: String, packageId: String) {
        if (name.isBlank()) {
            _uiState.update { it.copy(createMessage = "Escribe un nombre para la aplicación.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(creatingProject = true, createMessage = null) }
            repo.createProject(name, desc, platform, packageId.ifBlank { null })
                .onSuccess { project ->
                    _uiState.update { state ->
                        val updated = listOf(project) + state.projects.filterNot { it.id == project.id }
                        state.copy(
                            creatingProject = false,
                            projects = updated,
                            selectedProjectId = project.id,
                            createMessage = "Proyecto \"${project.name}\" creado en ${project.workspacePath}",
                        )
                    }
                    loadProjectFiles(project)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            creatingProject = false,
                            createMessage = err.message ?: "Error creando proyecto.",
                        )
                    }
                }
        }
    }

    fun fetchGithubRepos(user: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(ghLoading = true, ghError = null) }
            repo.fetchGithubRepos(user)
                .onSuccess { repos ->
                    _uiState.update { it.copy(ghLoading = false, ghRepos = repos) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            ghLoading = false,
                            ghRepos = emptyList(),
                            ghError = err.message ?: "Error consultando GitHub API.",
                        )
                    }
                }
        }
    }

    fun cloneRepo(ghRepo: GithubRepoItem) {
        viewModelScope.launch {
            _uiState.update { it.copy(cloningRepoFullName = ghRepo.fullName, ghError = null) }
            repo.cloneGithubRepo(ghRepo)
                .onSuccess { project ->
                    _uiState.update { state ->
                        val updated = listOf(project) + state.projects.filterNot { it.id == project.id }
                        state.copy(
                            cloningRepoFullName = null,
                            projects = updated,
                            selectedProjectId = project.id,
                        )
                    }
                    loadProjectFiles(project)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            cloningRepoFullName = null,
                            ghError = err.message ?: "Error clonando repositorio.",
                        )
                    }
                }
        }
    }

    fun runAiScaffold(projectId: String, instruction: String, provider: String, model: String) {
        if (instruction.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(aiRunning = true, aiStatus = null) }
            val result = repo.runAiScaffold(projectId, instruction, provider, model)
            _uiState.update {
                it.copy(
                    aiRunning = false,
                    aiStatus = if (result.ok) {
                        true to "${result.summary} (${result.writtenFiles.joinToString(", ")})"
                    } else {
                        false to (result.error ?: "Error en el router /v1/ai.")
                    },
                )
            }
            if (result.ok) {
                val proj = _uiState.value.projects.firstOrNull { it.id == projectId }
                if (proj != null) {
                    val files = repo.listProjectFiles(proj)
                    val targetFile = result.writtenFiles.firstOrNull() ?: files.firstOrNull()
                    _uiState.update {
                        it.copy(
                            workspaceFiles = files,
                            activeFile = targetFile,
                        )
                    }
                    if (targetFile != null) {
                        val content = repo.readProjectFile(proj, targetFile)
                        _uiState.update { it.copy(fileContent = content) }
                    }
                }
            }
        }
    }

    fun triggerBuild(projectId: String, target: String, version: String? = null) {
        val proj = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        val resolvedVersion = version?.ifBlank { proj.version } ?: proj.version
        _uiState.update { it.copy(activeTab = ActiveTab.BUILD) }

        viewModelScope.launch {
            repo.triggerBuild(
                project = proj,
                target = target,
                version = resolvedVersion,
                onLocalLog = { entry ->
                    _uiState.update { state ->
                        state.copy(logs = state.logs + entry)
                    }
                },
            ).onSuccess { build ->
                _uiState.update { state ->
                    val updated = listOf(build) + state.builds.filterNot { it.id == build.id }
                    state.copy(
                        builds = updated,
                        selectedBuildId = build.id,
                    )
                }
                if (repo.getConfiguredApiUrl().isNotBlank()) {
                    syncWorkspace()
                }
            }.onFailure { err ->
                val errEntry = LogEntry(
                    id = "err-${System.currentTimeMillis()}",
                    jobId = "client",
                    timestamp = java.time.Instant.now().toString(),
                    level = "error",
                    message = err.message ?: "Error iniciando compilación.",
                )
                _uiState.update { it.copy(logs = it.logs + errEntry) }
            }
        }
    }

    fun saveHubConfig(projectId: String, hubBaseUrl: String, hubAppId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(hubSaving = true, hubFeedback = null) }
            repo.saveHubConfig(projectId, hubBaseUrl, hubAppId)
                .onSuccess { updated ->
                    _uiState.update { state ->
                        val list = state.projects.map { if (it.id == updated.id) updated else it }
                        val msg = if (!updated.hubBaseUrl.isNullOrBlank() && !updated.hubAppId.isNullOrBlank()) {
                            "Conexión al Hub guardada. Se inyectará en la próxima compilación."
                        } else {
                            "Conexión al Hub desactivada para este proyecto."
                        }
                        state.copy(
                            hubSaving = false,
                            projects = list,
                            hubFeedback = true to msg,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            hubSaving = false,
                            hubFeedback = false to (err.message ?: "Error guardando Hub."),
                        )
                    }
                }
        }
    }

    fun inspectDelivery(buildId: String) {
        _uiState.update {
            it.copy(
                selectedBuildId = buildId,
                activeTab = ActiveTab.DISTRIBUTION,
            )
        }
    }

    fun selectBuild(buildId: String) {
        _uiState.update { it.copy(selectedBuildId = buildId) }
    }

    suspend fun fetchBuildQrMetadata(build: BuildRecord): QrMetadataResult =
        repo.fetchBuildQrMetadata(build)

    fun saveInfraEnv(apiUrlOverride: String, fields: Map<String, String>) {
        viewModelScope.launch {
            _uiState.update { it.copy(envSaving = true, envFeedback = null) }
            repo.saveInfraEnv(apiUrlOverride, fields)
                .onSuccess { (env, topo) ->
                    val newUrl = repo.getConfiguredApiUrl()
                    _uiState.update {
                        it.copy(
                            envSaving = false,
                            envStatus = env,
                            topology = topo,
                            apiBaseUrl = newUrl,
                            envFeedback = true to "Configuración guardada (.env ${env.envFilePermissions ?: "600"}).",
                        )
                    }
                    if (newUrl.isNotBlank()) {
                        startAuthenticatedSync()
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            envSaving = false,
                            envFeedback = false to (err.message ?: "Error guardando configuración."),
                        )
                    }
                }
        }
    }

    fun generateKeystore() {
        viewModelScope.launch {
            _uiState.update { it.copy(generatingKeystore = true, envFeedback = null) }
            repo.generateKeystore()
                .onSuccess { topo ->
                    _uiState.update {
                        it.copy(
                            generatingKeystore = false,
                            topology = topo,
                            envFeedback = true to "Keystore tug777 generado (chmod 400) y verificado en disco.",
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            generatingKeystore = false,
                            envFeedback = false to (err.message ?: "Error generando keystore."),
                        )
                    }
                }
        }
    }

    override fun onCleared() {
        stopStreams()
        super.onCleared()
    }
}
