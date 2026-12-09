package com.example.data

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLEncoder
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class AuthStatusResult(
    val ok: Boolean,
    val authenticated: Boolean,
    val user: String? = null,
    val needsSetup: Boolean = false,
    val localMode: Boolean = false,
    val error: String? = null,
)

data class AiScaffoldResult(
    val ok: Boolean,
    val summary: String = "",
    val writtenFiles: List<String> = emptyList(),
    val error: String? = null,
)

data class QrMetadataResult(
    val ok: Boolean,
    val qrAllowed: Boolean = false,
    val downloadUrl: String = "",
    val shareUrl: String = "",
)

@Serializable
private data class GithubApiRepoDto(
    val id: Long,
    val name: String,
    val full_name: String,
    val description: String? = null,
    val language: String? = null,
    val clone_url: String,
    val html_url: String = "",
    val updated_at: String = "",
    val default_branch: String = "main",
    val private: Boolean = false,
    val stargazers_count: Int = 0,
)

class TugRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val sseClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val dao = TugDatabase.getInstance(context).tugDao()
    val prefs = TugPreferences(context)
    private val mediaJson = "application/json; charset=utf-8".toMediaType()

    private val workspaceRoot: File
        get() = File(context.filesDir, "tug777_workspaces").apply { mkdirs() }

    private val artifactsRoot: File
        get() = File(context.filesDir, "tug777_artifacts").apply { mkdirs() }

    fun observeProjects(): Flow<List<ProjectRecord>> =
        dao.observeProjects().map { list -> list.map { it.toModel() } }

    fun observeBuilds(): Flow<List<BuildRecord>> =
        dao.observeBuilds().map { list -> list.map { it.toModel(json) } }

    suspend fun getConfiguredApiUrl(): String = prefs.getApiBaseUrl()

    suspend fun setConfiguredApiUrl(url: String) = prefs.setApiBaseUrl(url)

    suspend fun checkAuthStatus(): AuthStatusResult = withContext(Dispatchers.IO) {
        val baseUrl = prefs.getApiBaseUrl()
        if (baseUrl.isBlank()) {
            val (adminUser, adminHash) = prefs.getLocalAdminCredentials()
            val savedUser = prefs.getAuthUser()
            val savedToken = prefs.getSessionToken()
            return@withContext AuthStatusResult(
                ok = true,
                authenticated = !savedToken.isNullOrBlank() && !savedUser.isNullOrBlank(),
                user = savedUser,
                needsSetup = adminUser.isNullOrBlank() || adminHash.isNullOrBlank(),
                localMode = true,
            )
        }

        return@withContext runCatching {
            val req = buildRequest("$baseUrl/api/auth/status").get().build()
            httpClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                val obj = json.parseToJsonElement(bodyStr).jsonObject
                AuthStatusResult(
                    ok = obj["ok"]?.jsonPrimitive?.booleanOrNull == true,
                    authenticated = obj["authenticated"]?.jsonPrimitive?.booleanOrNull == true,
                    user = obj["user"]?.jsonPrimitive?.contentOrNull,
                    needsSetup = obj["needsSetup"]?.jsonPrimitive?.booleanOrNull == true,
                    localMode = false,
                )
            }
        }.getOrElse { err ->
            AuthStatusResult(
                ok = false,
                authenticated = false,
                needsSetup = false,
                localMode = false,
                error = err.message ?: "No se pudo conectar al servidor TUG777.",
            )
        }
    }

    suspend fun submitAuth(
        serverUrl: String,
        username: String,
        password: String,
        isSetup: Boolean,
    ): AuthStatusResult = withContext(Dispatchers.IO) {
        val cleanUrl = serverUrl.trim().trimEnd('/')
        prefs.setApiBaseUrl(cleanUrl)

        val cleanUser = username.trim()
        if (cleanUser.isBlank() || password.isBlank()) {
            return@withContext AuthStatusResult(
                ok = false,
                authenticated = false,
                error = "Usuario y contraseña requeridos.",
            )
        }

        if (cleanUrl.isBlank()) {
            // Standalone on-device mode (when server URL is empty)
            val passHash = sha256(password)
            if (isSetup) {
                if (password.length < 6) {
                    return@withContext AuthStatusResult(
                        ok = false,
                        authenticated = false,
                        needsSetup = true,
                        localMode = true,
                        error = "La contraseña debe tener al menos 6 caracteres.",
                    )
                }
                prefs.saveLocalAdminCredentials(cleanUser, passHash)
            } else {
                val (storedUser, storedHash) = prefs.getLocalAdminCredentials()
                if (storedUser != cleanUser || storedHash != passHash) {
                    return@withContext AuthStatusResult(
                        ok = false,
                        authenticated = false,
                        localMode = true,
                        error = "Credenciales locales incorrectas.",
                    )
                }
            }
            val token = "local-${UUID.randomUUID()}"
            prefs.setSessionToken(token)
            prefs.setAuthUser(cleanUser)
            return@withContext AuthStatusResult(
                ok = true,
                authenticated = true,
                user = cleanUser,
                localMode = true,
            )
        }

        val endpoint = if (isSetup) "/api/auth/setup" else "/api/auth/login"
        val payload = JsonObject(
            mapOf(
                "username" to JsonPrimitive(cleanUser),
                "password" to JsonPrimitive(password),
            ),
        ).toString()

        return@withContext runCatching {
            val req = buildRequest("$cleanUrl$endpoint")
                .post(payload.toRequestBody(mediaJson))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                val obj = json.parseToJsonElement(bodyStr).jsonObject
                val ok = obj["ok"]?.jsonPrimitive?.booleanOrNull == true
                if (!ok) {
                    AuthStatusResult(
                        ok = false,
                        authenticated = false,
                        error = obj["error"]?.jsonPrimitive?.contentOrNull
                            ?: "No se pudo iniciar sesión (HTTP ${resp.code}).",
                    )
                } else {
                    val token = obj["sessionToken"]?.jsonPrimitive?.contentOrNull
                    val authedUser = obj["user"]?.jsonPrimitive?.contentOrNull ?: cleanUser
                    if (!token.isNullOrBlank()) {
                        prefs.setSessionToken(token)
                    }
                    prefs.setAuthUser(authedUser)
                    AuthStatusResult(
                        ok = true,
                        authenticated = true,
                        user = authedUser,
                        localMode = false,
                    )
                }
            }
        }.getOrElse { err ->
            AuthStatusResult(
                ok = false,
                authenticated = false,
                error = err.message ?: "Error de red conectando a $cleanUrl",
            )
        }
    }

    suspend fun enterLocalWorkspaceMode(): AuthStatusResult = withContext(Dispatchers.IO) {
        val token = "local-${UUID.randomUUID()}"
        prefs.setApiBaseUrl("")
        prefs.setSessionToken(token)
        prefs.setAuthUser("local-studio")
        AuthStatusResult(
            ok = true,
            authenticated = true,
            user = "local-studio",
            localMode = true,
        )
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        val baseUrl = prefs.getApiBaseUrl()
        if (baseUrl.isNotBlank()) {
            runCatching {
                val req = buildRequest("$baseUrl/api/auth/logout")
                    .post("{}".toRequestBody(mediaJson))
                    .build()
                httpClient.newCall(req).execute().close()
            }
        }
        prefs.setSessionToken(null)
        prefs.setAuthUser(null)
    }

    suspend fun fetchTopologyAndEnv(): Pair<TopologyStatus, SanitizedEnvStatus> =
        withContext(Dispatchers.IO) {
            val baseUrl = prefs.getApiBaseUrl()
            if (baseUrl.isBlank()) {
                val env = loadLocalEnv()
                return@withContext buildLocalTopology(env) to env
            }

            return@withContext runCatching {
                val req = buildRequest("$baseUrl/api/infra/topology").get().build()
                httpClient.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    val obj = json.parseToJsonElement(bodyStr).jsonObject
                    if (obj["ok"]?.jsonPrimitive?.booleanOrNull == true) {
                        val topo = json.decodeFromJsonElement(
                            TopologyStatus.serializer(),
                            obj["topology"]!!,
                        )
                        val env = json.decodeFromJsonElement(
                            SanitizedEnvStatus.serializer(),
                            obj["env"]!!,
                        )
                        topo to env
                    } else {
                        val env = loadLocalEnv()
                        buildLocalTopology(env) to env
                    }
                }
            }.getOrElse {
                val env = loadLocalEnv()
                buildLocalTopology(env) to env
            }
        }

    suspend fun syncWorkspaceData(): Result<Pair<List<ProjectRecord>, List<BuildRecord>>> =
        withContext(Dispatchers.IO) {
            val baseUrl = prefs.getApiBaseUrl()
            if (baseUrl.isBlank()) {
                val projects = dao.getProjectsOnce().map { it.toModel() }
                val builds = dao.getBuildsOnce().map { it.toModel(json) }
                return@withContext Result.success(projects to builds)
            }

            return@withContext runCatching {
                val projReq = buildRequest("$baseUrl/api/projects").get().build()
                val projects = httpClient.newCall(projReq).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    val obj = json.parseToJsonElement(bodyStr).jsonObject
                    if (resp.code == 401) throw SecurityException("SESSION_EXPIRED")
                    obj["projects"]?.jsonArray?.map {
                        json.decodeFromJsonElement(ProjectRecord.serializer(), it)
                    } ?: emptyList()
                }

                val bldReq = buildRequest("$baseUrl/api/builds").get().build()
                val builds = httpClient.newCall(bldReq).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    val obj = json.parseToJsonElement(bodyStr).jsonObject
                    if (resp.code == 401) throw SecurityException("SESSION_EXPIRED")
                    obj["builds"]?.jsonArray?.map {
                        json.decodeFromJsonElement(BuildRecord.serializer(), it)
                    } ?: emptyList()
                }

                if (projects.isNotEmpty()) {
                    dao.upsertProjects(projects.map { ProjectEntity.fromModel(it) })
                }
                if (builds.isNotEmpty()) {
                    dao.upsertBuilds(builds.map { BuildEntity.fromModel(it, json) })
                }
                projects to builds
            }
        }

    suspend fun createProject(
        name: String,
        description: String,
        platform: String,
        packageId: String?,
    ): Result<ProjectRecord> = withContext(Dispatchers.IO) {
        val baseUrl = prefs.getApiBaseUrl()
        if (baseUrl.isNotBlank()) {
            return@withContext runCatching {
                val payload = JsonObject(
                    buildMap {
                        put("name", JsonPrimitive(name.trim()))
                        put("description", JsonPrimitive(description.trim()))
                        put("platform", JsonPrimitive(platform))
                        if (!packageId.isNullOrBlank()) {
                            put("packageId", JsonPrimitive(packageId.trim()))
                        }
                    },
                ).toString()

                val req = buildRequest("$baseUrl/api/projects")
                    .post(payload.toRequestBody(mediaJson))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    val obj = json.parseToJsonElement(bodyStr).jsonObject
                    if (obj["ok"]?.jsonPrimitive?.booleanOrNull == true && obj["project"] != null) {
                        val project = json.decodeFromJsonElement(
                            ProjectRecord.serializer(),
                            obj["project"]!!,
                        )
                        dao.upsertProject(ProjectEntity.fromModel(project))
                        project
                    } else {
                        throw IllegalStateException(
                            obj["error"]?.jsonPrimitive?.contentOrNull
                                ?: "Error creando proyecto en servidor.",
                        )
                    }
                }
            }
        }

        // Local workspace creation when server URL is not configured
        return@withContext runCatching {
            val cleanName = name.trim()
            val slug = cleanName.lowercase()
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .ifBlank { "app-${System.currentTimeMillis()}" }
            val resolvedPkg = packageId?.trim()?.takeIf { it.isNotBlank() }
                ?: "com.tug777.${slug.replace("-", "")}"
            val dir = File(workspaceRoot, slug).apply { mkdirs() }
            seedLocalProjectFiles(dir, cleanName, resolvedPkg, description.trim())

            val now = Instant.now().toString()
            val record = ProjectRecord(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                slug = slug,
                packageId = resolvedPkg,
                platform = platform,
                source = "scratch",
                description = description.trim(),
                workspacePath = dir.absolutePath,
                version = "1.0.0",
                androidVersionCode = 1,
                status = "ready",
                createdAt = now,
                updatedAt = now,
            )
            dao.upsertProject(ProjectEntity.fromModel(record))
            record
        }
    }

    suspend fun fetchGithubRepos(user: String): Result<List<GithubRepoItem>> =
        withContext(Dispatchers.IO) {
            val targetUser = user.trim().ifBlank { "tairipascacio-design" }
            val baseUrl = prefs.getApiBaseUrl()
            if (baseUrl.isNotBlank()) {
                return@withContext runCatching {
                    val encoded = URLEncoder.encode(targetUser, "UTF-8")
                    val req = buildRequest("$baseUrl/api/github/repos?user=$encoded").get().build()
                    httpClient.newCall(req).execute().use { resp ->
                        val bodyStr = resp.body?.string().orEmpty()
                        val obj = json.parseToJsonElement(bodyStr).jsonObject
                        if (obj["ok"]?.jsonPrimitive?.booleanOrNull == true) {
                            obj["repos"]?.jsonArray?.map {
                                json.decodeFromJsonElement(GithubRepoItem.serializer(), it)
                            } ?: emptyList()
                        } else {
                            throw IllegalStateException(
                                obj["error"]?.jsonPrimitive?.contentOrNull
                                    ?: "Error consultando GitHub API en servidor.",
                            )
                        }
                    }
                }
            }

            // Direct public GitHub API when offline from TUG777 server
            return@withContext runCatching {
                val encoded = URLEncoder.encode(targetUser, "UTF-8")
                val req = Request.Builder()
                    .url("https://api.github.com/users/$encoded/repos?sort=updated&per_page=40")
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "TUG777-Android-App")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("GitHub API respondió HTTP ${resp.code}")
                    }
                    val bodyStr = resp.body?.string().orEmpty()
                    val dtos = json.decodeFromString<List<GithubApiRepoDto>>(bodyStr)
                    dtos.map { dto ->
                        GithubRepoItem(
                            id = dto.id,
                            name = dto.name,
                            fullName = dto.full_name,
                            description = dto.description.orEmpty(),
                            language = dto.language ?: "Otro",
                            cloneUrl = dto.clone_url,
                            htmlUrl = dto.html_url,
                            updatedAt = dto.updated_at,
                            defaultBranch = dto.default_branch,
                            isPrivate = dto.private,
                            stars = dto.stargazers_count,
                        )
                    }
                }
            }
        }

    suspend fun cloneGithubRepo(repo: GithubRepoItem): Result<ProjectRecord> =
        withContext(Dispatchers.IO) {
            val baseUrl = prefs.getApiBaseUrl()
            if (baseUrl.isNotBlank()) {
                return@withContext runCatching {
                    val parts = repo.fullName.split("/")
                    val owner = parts.getOrElse(0) { "" }
                    val repoName = parts.getOrElse(1) { repo.name }
                    val payload = JsonObject(
                        mapOf(
                            "owner" to JsonPrimitive(owner),
                            "repo" to JsonPrimitive(repoName),
                            "cloneUrl" to JsonPrimitive(repo.cloneUrl),
                            "language" to JsonPrimitive(repo.language),
                            "description" to JsonPrimitive(repo.description),
                        ),
                    ).toString()
                    val req = buildRequest("$baseUrl/api/github/clone")
                        .post(payload.toRequestBody(mediaJson))
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        val bodyStr = resp.body?.string().orEmpty()
                        val obj = json.parseToJsonElement(bodyStr).jsonObject
                        if (obj["ok"]?.jsonPrimitive?.booleanOrNull == true && obj["project"] != null) {
                            val project = json.decodeFromJsonElement(
                                ProjectRecord.serializer(),
                                obj["project"]!!,
                            )
                            dao.upsertProject(ProjectEntity.fromModel(project))
                            project
                        } else {
                            throw IllegalStateException(
                                obj["error"]?.jsonPrimitive?.contentOrNull
                                    ?: "Error clonando repositorio.",
                            )
                        }
                    }
                }
            }

            // Local registration from GitHub metadata + README/HTML seed
            return@withContext runCatching {
                val slug = repo.name.lowercase()
                    .replace(Regex("[^a-z0-9]+"), "-")
                    .trim('-')
                    .ifBlank { "gh-${repo.id}" }
                val dir = File(workspaceRoot, slug).apply { mkdirs() }
                val pkg = "com.tug777.${slug.replace("-", "")}"
                seedLocalProjectFiles(
                    dir = dir,
                    name = repo.name,
                    packageId = pkg,
                    description = repo.description.ifBlank { "Importado desde ${repo.fullName}" },
                    repoUrl = repo.cloneUrl,
                )
                val now = Instant.now().toString()
                val record = ProjectRecord(
                    id = UUID.randomUUID().toString(),
                    name = repo.name,
                    slug = slug,
                    packageId = pkg,
                    platform = "hybrid",
                    source = "github",
                    repoUrl = repo.cloneUrl,
                    language = repo.language,
                    description = repo.description,
                    workspacePath = dir.absolutePath,
                    version = "1.0.0",
                    androidVersionCode = 1,
                    status = "ready",
                    createdAt = now,
                    updatedAt = now,
                )
                dao.upsertProject(ProjectEntity.fromModel(record))
                record
            }
        }

    suspend fun listProjectFiles(project: ProjectRecord): List<String> =
        withContext(Dispatchers.IO) {
            val baseUrl = prefs.getApiBaseUrl()
            if (baseUrl.isNotBlank()) {
                return@withContext runCatching {
                    val encodedId = URLEncoder.encode(project.id, "UTF-8")
                    val req = buildRequest("$baseUrl/api/projects/$encodedId/files").get().build()
                    httpClient.newCall(req).execute().use { resp ->
                        val bodyStr = resp.body?.string().orEmpty()
                        val obj = json.parseToJsonElement(bodyStr).jsonObject
                        if (obj["ok"]?.jsonPrimitive?.booleanOrNull == true) {
                            obj["files"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }
                                ?: emptyList()
                        } else {
                            emptyList()
                        }
                    }
                }.getOrDefault(emptyList())
            }

            val dir = File(project.workspacePath)
            if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
            dir.walkTopDown()
                .filter { it.isFile }
                .map { it.relativeTo(dir).path.replace("\\", "/") }
                .sorted()
                .toList()
        }

    suspend fun readProjectFile(project: ProjectRecord, relativePath: String): String =
        withContext(Dispatchers.IO) {
            val baseUrl = prefs.getApiBaseUrl()
            if (baseUrl.isNotBlank()) {
                return@withContext runCatching {
                    val encodedId = URLEncoder.encode(project.id, "UTF-8")
                    val encodedPath = URLEncoder.encode(relativePath, "UTF-8")
                    val req = buildRequest("$baseUrl/api/projects/$encodedId/file?path=$encodedPath")
                        .get()
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        val bodyStr = resp.body?.string().orEmpty()
                        val obj = json.parseToJsonElement(bodyStr).jsonObject
                        obj["content"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    }
                }.getOrDefault("")
            }

            val target = File(project.workspacePath, relativePath)
            if (!target.exists() || !target.isFile) return@withContext ""
            runCatching { target.readText() }.getOrDefault("")
        }

    suspend fun runAiScaffold(
        projectId: String,
        instruction: String,
        provider: String,
        model: String,
    ): AiScaffoldResult = withContext(Dispatchers.IO) {
        val baseUrl = prefs.getApiBaseUrl()
        if (baseUrl.isBlank()) {
            return@withContext AiScaffoldResult(
                ok = false,
                error = "Conecta EXPO_PUBLIC_API_URL a tu servidor TUG777 para ejecutar el router IA (/v1/ai).",
            )
        }

        return@withContext runCatching {
            val payload = JsonObject(
                mapOf(
                    "projectId" to JsonPrimitive(projectId),
                    "instruction" to JsonPrimitive(instruction.trim()),
                    "provider" to JsonPrimitive(provider),
                    "model" to JsonPrimitive(model),
                ),
            ).toString()
            val req = buildRequest("$baseUrl/v1/ai/scaffold")
                .post(payload.toRequestBody(mediaJson))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                val obj = json.parseToJsonElement(bodyStr).jsonObject
                val ok = resp.isSuccessful && obj["ok"]?.jsonPrimitive?.booleanOrNull == true
                if (!ok) {
                    val code = obj["code"]?.jsonPrimitive?.contentOrNull
                    val errText = obj["error"]?.jsonPrimitive?.contentOrNull ?: "Error en /v1/ai"
                    AiScaffoldResult(
                        ok = false,
                        error = "[HTTP ${resp.code}${if (code != null) " · $code" else ""}] $errText",
                    )
                } else {
                    val written = obj["writtenFiles"]?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                        ?: emptyList()
                    AiScaffoldResult(
                        ok = true,
                        summary = obj["summary"]?.jsonPrimitive?.contentOrNull ?: "Código actualizado",
                        writtenFiles = written,
                    )
                }
            }
        }.getOrElse { err ->
            AiScaffoldResult(ok = false, error = err.message ?: "Error llamando a /v1/ai")
        }
    }

    suspend fun saveHubConfig(
        projectId: String,
        hubBaseUrl: String,
        hubAppId: String,
    ): Result<ProjectRecord> = withContext(Dispatchers.IO) {
        val baseUrl = prefs.getApiBaseUrl()
        if (baseUrl.isNotBlank()) {
            return@withContext runCatching {
                val encodedId = URLEncoder.encode(projectId, "UTF-8")
                val payload = JsonObject(
                    mapOf(
                        "hubBaseUrl" to JsonPrimitive(hubBaseUrl.trim()),
                        "hubAppId" to JsonPrimitive(hubAppId.trim()),
                    ),
                ).toString()
                val req = buildRequest("$baseUrl/api/projects/$encodedId/hub")
                    .post(payload.toRequestBody(mediaJson))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    val obj = json.parseToJsonElement(bodyStr).jsonObject
                    if (obj["ok"]?.jsonPrimitive?.booleanOrNull == true && obj["project"] != null) {
                        val updated = json.decodeFromJsonElement(
                            ProjectRecord.serializer(),
                            obj["project"]!!,
                        )
                        dao.upsertProject(ProjectEntity.fromModel(updated))
                        updated
                    } else {
                        throw IllegalStateException(
                            obj["error"]?.jsonPrimitive?.contentOrNull
                                ?: "Error guardando configuración del Hub.",
                        )
                    }
                }
            }
        }

        val existing = dao.getProjectById(projectId)
            ?: return@withContext Result.failure(IllegalArgumentException("Proyecto no encontrado"))
        val updated = existing.toModel().copy(
            hubBaseUrl = hubBaseUrl.trim().ifBlank { null },
            hubAppId = hubAppId.trim().ifBlank { null },
            updatedAt = Instant.now().toString(),
        )
        dao.upsertProject(ProjectEntity.fromModel(updated))
        Result.success(updated)
    }

    suspend fun triggerBuild(
        project: ProjectRecord,
        target: String,
        version: String,
        onLocalLog: (LogEntry) -> Unit,
    ): Result<BuildRecord> = withContext(Dispatchers.IO) {
        val baseUrl = prefs.getApiBaseUrl()
        if (baseUrl.isNotBlank()) {
            return@withContext runCatching {
                val payload = JsonObject(
                    mapOf(
                        "projectId" to JsonPrimitive(project.id),
                        "target" to JsonPrimitive(target),
                        "version" to JsonPrimitive(version),
                    ),
                ).toString()
                val req = buildRequest("$baseUrl/api/builds")
                    .post(payload.toRequestBody(mediaJson))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    val obj = json.parseToJsonElement(bodyStr).jsonObject
                    if (obj["ok"]?.jsonPrimitive?.booleanOrNull == true && obj["build"] != null) {
                        val build = json.decodeFromJsonElement(
                            BuildRecord.serializer(),
                            obj["build"]!!,
                        )
                        dao.upsertBuild(BuildEntity.fromModel(build, json))
                        build
                    } else {
                        throw IllegalStateException(
                            obj["error"]?.jsonPrimitive?.contentOrNull
                                ?: "Error al iniciar compilación.",
                        )
                    }
                }
            }
        }

        // Offline local Web bundle packaging (transparent about APK/AAB requiring remote Ubuntu SDK)
        return@withContext runCatching {
            val buildId = "bld-${System.currentTimeMillis()}"
            val now = Instant.now().toString()
            val logs = mutableListOf<String>()

            fun emit(level: String, msg: String) {
                logs.add(msg)
                onLocalLog(
                    LogEntry(
                        id = UUID.randomUUID().toString(),
                        jobId = buildId,
                        timestamp = Instant.now().toString(),
                        level = level,
                        message = msg,
                    ),
                )
            }

            emit("cmd", "[tug777] Iniciando compilación local para ${project.name} ($target v$version)")
            val dir = File(project.workspacePath)
            if (!dir.exists()) {
                dir.mkdirs()
                seedLocalProjectFiles(dir, project.name, project.packageId, project.description)
            }

            if (target == "web") {
                val artifactName = "${project.slug}-v$version-web.zip"
                val zipFile = File(artifactsRoot, artifactName)
                zipDirectory(dir, zipFile)
                val digest = sha256File(zipFile)
                emit("success", "[tug777] Bundle Web empaquetado (${zipFile.length()} bytes) · SHA-256: $digest")
                val build = BuildRecord(
                    id = buildId,
                    projectId = project.id,
                    projectName = project.name,
                    slug = project.slug,
                    packageId = project.packageId,
                    version = version,
                    versionCode = (project.androidVersionCode ?: 0) + 1,
                    target = target,
                    status = "completed",
                    signed = true,
                    signatureLabel = "Empaquetado local TUG777 (SHA-256)",
                    artifactName = artifactName,
                    artifactPath = zipFile.absolutePath,
                    downloadUrl = "file://${zipFile.absolutePath}",
                    shareUrl = "tug777://descarga/$buildId",
                    sha256 = digest,
                    fileSizeBytes = zipFile.length(),
                    logs = logs,
                    createdAt = now,
                    finishedAt = Instant.now().toString(),
                )
                dao.upsertBuild(BuildEntity.fromModel(build, json))
                build
            } else {
                val bundleName = "${project.slug}-v$version-${target}-sdk-bundle.zip"
                val zipFile = File(artifactsRoot, bundleName)
                zipDirectory(dir, zipFile)
                val digest = sha256File(zipFile)
                emit(
                    "warn",
                    "La compilación binaria .$target firmada requiere conectar EXPO_PUBLIC_API_URL al servidor Ubuntu con JDK + Android SDK.",
                )
                val build = BuildRecord(
                    id = buildId,
                    projectId = project.id,
                    projectName = project.name,
                    slug = project.slug,
                    packageId = project.packageId,
                    version = version,
                    versionCode = (project.androidVersionCode ?: 0) + 1,
                    target = target,
                    status = "requires_sdk",
                    signed = false,
                    signatureLabel = "Bundle fuente (conecta servidor Ubuntu para firma $target)",
                    artifactName = bundleName,
                    artifactPath = zipFile.absolutePath,
                    downloadUrl = "file://${zipFile.absolutePath}",
                    shareUrl = "tug777://descarga/$buildId",
                    sha256 = digest,
                    fileSizeBytes = zipFile.length(),
                    logs = logs,
                    createdAt = now,
                    finishedAt = Instant.now().toString(),
                )
                dao.upsertBuild(BuildEntity.fromModel(build, json))
                build
            }
        }
    }

    suspend fun fetchBuildQrMetadata(build: BuildRecord): QrMetadataResult =
        withContext(Dispatchers.IO) {
            val baseUrl = prefs.getApiBaseUrl()
            if (baseUrl.isBlank()) {
                val dl = build.downloadUrl.orEmpty()
                return@withContext QrMetadataResult(
                    ok = true,
                    qrAllowed = build.target == "apk" && dl.isNotBlank(),
                    downloadUrl = dl,
                    shareUrl = build.shareUrl ?: dl,
                )
            }

            return@withContext runCatching {
                val encodedId = URLEncoder.encode(build.id, "UTF-8")
                val req = buildRequest("$baseUrl/api/builds/$encodedId/qr").get().build()
                httpClient.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    val obj = json.parseToJsonElement(bodyStr).jsonObject
                    QrMetadataResult(
                        ok = obj["ok"]?.jsonPrimitive?.booleanOrNull == true,
                        qrAllowed = obj["qrAllowed"]?.jsonPrimitive?.booleanOrNull == true,
                        downloadUrl = obj["downloadUrl"]?.jsonPrimitive?.contentOrNull
                            ?: build.downloadUrl.orEmpty(),
                        shareUrl = obj["shareUrl"]?.jsonPrimitive?.contentOrNull
                            ?: "$baseUrl/descarga/${build.id}",
                    )
                }
            }.getOrElse {
                val dl = build.downloadUrl.orEmpty().let { raw ->
                    if (raw.startsWith("http")) raw else "$baseUrl$raw"
                }
                QrMetadataResult(
                    ok = true,
                    qrAllowed = build.target == "apk",
                    downloadUrl = dl,
                    shareUrl = "$baseUrl/descarga/${build.id}",
                )
            }
        }

    suspend fun saveInfraEnv(
        apiUrlOverride: String,
        envFields: Map<String, String>,
    ): Result<Pair<SanitizedEnvStatus, TopologyStatus>> = withContext(Dispatchers.IO) {
        val cleanUrl = apiUrlOverride.trim().trimEnd('/')
        prefs.setApiBaseUrl(cleanUrl)

        if (cleanUrl.isNotBlank()) {
            return@withContext runCatching {
                val payload = JsonObject(
                    envFields.mapValues { JsonPrimitive(it.value) },
                ).toString()
                val req = buildRequest("$cleanUrl/api/infra/env")
                    .post(payload.toRequestBody(mediaJson))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    val obj = json.parseToJsonElement(bodyStr).jsonObject
                    if (obj["ok"]?.jsonPrimitive?.booleanOrNull == true &&
                        obj["env"] != null &&
                        obj["topology"] != null
                    ) {
                        val env = json.decodeFromJsonElement(
                            SanitizedEnvStatus.serializer(),
                            obj["env"]!!,
                        )
                        val topo = json.decodeFromJsonElement(
                            TopologyStatus.serializer(),
                            obj["topology"]!!,
                        )
                        env to topo
                    } else {
                        throw IllegalStateException(
                            obj["error"]?.jsonPrimitive?.contentOrNull
                                ?: "Error guardando .env en servidor.",
                        )
                    }
                }
            }
        }

        val current = loadLocalEnv()
        val updated = current.copy(
            EXEC_MODE = envFields["EXEC_MODE"] ?: current.EXEC_MODE,
            SSH_HOST = envFields["SSH_HOST"] ?: current.SSH_HOST,
            SSH_PORT = envFields["SSH_PORT"] ?: current.SSH_PORT,
            SSH_USER = envFields["SSH_USER"] ?: current.SSH_USER,
            SSH_KEY_PATH = envFields["SSH_KEY_PATH"] ?: current.SSH_KEY_PATH,
            PB_HOST = envFields["PB_HOST"] ?: current.PB_HOST,
            PB_PORT = envFields["PB_PORT"] ?: current.PB_PORT,
            PB_URL = envFields["PB_URL"] ?: current.PB_URL,
            GEMINI_MODEL = envFields["GEMINI_MODEL"] ?: current.GEMINI_MODEL,
            CUSTOM_AI_ENDPOINT = envFields["CUSTOM_AI_ENDPOINT"] ?: current.CUSTOM_AI_ENDPOINT,
            CUSTOM_AI_MODEL = envFields["CUSTOM_AI_MODEL"] ?: current.CUSTOM_AI_MODEL,
            GITHUB_DEFAULT_USER = envFields["GITHUB_DEFAULT_USER"] ?: current.GITHUB_DEFAULT_USER,
            KEYSTORE_PATH = envFields["KEYSTORE_PATH"] ?: current.KEYSTORE_PATH,
            KEYSTORE_ALIAS = envFields["KEYSTORE_ALIAS"] ?: current.KEYSTORE_ALIAS,
            WORKSPACE_DIR = envFields["WORKSPACE_DIR"] ?: current.WORKSPACE_DIR,
            PUBLIC_DOMAIN = envFields["PUBLIC_DOMAIN"] ?: current.PUBLIC_DOMAIN,
            ADMIN_USER = envFields["ADMIN_USER"] ?: current.ADMIN_USER,
        )
        prefs.saveEnvJson(json.encodeToString(updated))
        Result.success(updated to buildLocalTopology(updated))
    }

    suspend fun generateKeystore(): Result<TopologyStatus> = withContext(Dispatchers.IO) {
        val baseUrl = prefs.getApiBaseUrl()
        if (baseUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Conecta EXPO_PUBLIC_API_URL para generar el keystore en el servidor Ubuntu."),
            )
        }

        return@withContext runCatching {
            val req = buildRequest("$baseUrl/api/infra/keystore/generate")
                .post("{}".toRequestBody(mediaJson))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                val obj = json.parseToJsonElement(bodyStr).jsonObject
                if (obj["ok"]?.jsonPrimitive?.booleanOrNull == true && obj["topology"] != null) {
                    json.decodeFromJsonElement(TopologyStatus.serializer(), obj["topology"]!!)
                } else {
                    throw IllegalStateException(
                        obj["error"]?.jsonPrimitive?.contentOrNull
                            ?: "No se pudo generar el keystore.",
                    )
                }
            }
        }
    }

    fun streamLogs(): Flow<List<LogEntry>> = callbackFlow {
        var active = true
        val accumulated = mutableListOf<LogEntry>()

        while (active) {
            val baseUrl = prefs.getApiBaseUrl()
            if (baseUrl.isBlank()) {
                delay(3000)
                continue
            }
            val token = prefs.getSessionToken()
            val streamUrl = if (!token.isNullOrBlank()) {
                "$baseUrl/api/logs/stream?token=${URLEncoder.encode(token, "UTF-8")}"
            } else {
                "$baseUrl/api/logs/stream"
            }

            try {
                val req = buildRequest(streamUrl)
                    .header("Accept", "text/event-stream")
                    .get()
                    .build()
                sseClient.newCall(req).execute().use { resp ->
                    val source = resp.body?.source()
                    if (source != null) {
                        while (active && !source.exhausted()) {
                            val line = source.readUtf8Line() ?: break
                            if (!line.startsWith("data:")) continue
                            val payload = line.removePrefix("data:").trim()
                            if (payload.isEmpty()) continue
                            runCatching {
                                val obj = json.parseToJsonElement(payload).jsonObject
                                when (obj["type"]?.jsonPrimitive?.contentOrNull) {
                                    "history" -> {
                                        val entries = obj["entries"]?.jsonArray?.map {
                                            json.decodeFromJsonElement(LogEntry.serializer(), it)
                                        } ?: emptyList()
                                        accumulated.clear()
                                        accumulated.addAll(entries)
                                        trySend(accumulated.toList())
                                    }
                                    "log" -> {
                                        obj["entry"]?.let { elem ->
                                            val entry = json.decodeFromJsonElement(
                                                LogEntry.serializer(),
                                                elem,
                                            )
                                            accumulated.add(entry)
                                            if (accumulated.size > 400) {
                                                accumulated.removeAt(0)
                                            }
                                            trySend(accumulated.toList())
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Reconnect smoothly
            }
            if (active) delay(4000)
        }

        awaitClose { active = false }
    }

    private suspend fun buildRequest(url: String): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("X-Requested-With", "TUG777-Panel")
        val token = prefs.getSessionToken()
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        return builder
    }

    private suspend fun loadLocalEnv(): SanitizedEnvStatus {
        val saved = prefs.getEnvJson()
        if (!saved.isNullOrBlank()) {
            runCatching {
                return json.decodeFromString(SanitizedEnvStatus.serializer(), saved)
            }
        }
        return SanitizedEnvStatus(
            RESOLVED_WORKSPACE_DIR = workspaceRoot.absolutePath,
        )
    }

    private fun buildLocalTopology(env: SanitizedEnvStatus): TopologyStatus {
        val baseConfigured = BuildConfig.EXPO_PUBLIC_API_URL.isNotBlank()
        return TopologyStatus(
            checkedAt = Instant.now().toString(),
            ubuntuHost = UbuntuHostStatus(
                status = if (baseConfigured) "degraded" else "online",
                mode = "android-local",
                detail = if (baseConfigured) "Reconectando..." else "Modo dispositivo local",
                platform = "Android ${Build.VERSION.RELEASE}",
                workspaceDir = workspaceRoot.absolutePath,
            ),
            pocketbase = PocketBaseStatus(
                status = "offline",
                url = env.PB_URL,
                port = env.PB_PORT,
            ),
            aiRouter = AiRouterStatus(
                status = "offline",
                geminiReady = false,
                geminiModel = env.GEMINI_MODEL,
                customEndpoint = env.CUSTOM_AI_ENDPOINT,
                customModel = env.CUSTOM_AI_MODEL,
            ),
            androidEngine = AndroidEngineStatus(
                status = "web_only",
                detail = "Conecta servidor Ubuntu para firma APK/AAB",
            ),
            keystore = KeystoreStatus(
                status = "pending",
                path = env.KEYSTORE_PATH,
                alias = env.KEYSTORE_ALIAS,
            ),
        )
    }

    private fun seedLocalProjectFiles(
        dir: File,
        name: String,
        packageId: String,
        description: String,
        repoUrl: String? = null,
    ) {
        val indexHtml = File(dir, "index.html")
        if (!indexHtml.exists()) {
            indexHtml.writeText(
                """
                <!DOCTYPE html>
                <html lang="es">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>$name — TUG777</title>
                  <style>
                    body { background:#050505; color:#f5f5f5; font-family:system-ui,sans-serif; margin:0; padding:24px; }
                    .card { border:1px solid #d4af37; border-radius:12px; padding:20px; background:#0a0a0a; }
                    h1 { color:#d4af37; margin-top:0; }
                    .wm { position:fixed; right:16px; bottom:14px; color:rgba(229,193,88,0.45); font-style:italic; font-weight:900; }
                  </style>
                </head>
                <body>
                  <div class="card">
                    <h1>$name</h1>
                    <p>${description.ifBlank { "Workspace inicializado en TUG777 Platform Apps." }}</p>
                    <small>Package ID: $packageId</small>
                  </div>
                  <div class="wm">tug777</div>
                </body>
                </html>
                """.trimIndent(),
            )
        }
        val manifestJson = File(dir, "tug777.manifest.json")
        if (!manifestJson.exists()) {
            manifestJson.writeText(
                JsonObject(
                    buildMap {
                        put("name", JsonPrimitive(name))
                        put("packageId", JsonPrimitive(packageId))
                        put("description", JsonPrimitive(description))
                        if (repoUrl != null) put("repoUrl", JsonPrimitive(repoUrl))
                    },
                ).toString(),
            )
        }
    }

    private fun zipDirectory(sourceDir: File, outputZip: File) {
        ZipOutputStream(FileOutputStream(outputZip)).use { zos ->
            sourceDir.walkTopDown().filter { it.isFile }.forEach { file ->
                val relPath = file.relativeTo(sourceDir).path.replace("\\", "/")
                zos.putNextEntry(ZipEntry(relPath))
                BufferedInputStream(FileInputStream(file)).use { bis ->
                    bis.copyTo(zos)
                }
                zos.closeEntry()
            }
        }
    }

    private fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun sha256File(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(8192)
            var read: Int
            while (fis.read(buf).also { read = it } != -1) {
                md.update(buf, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
