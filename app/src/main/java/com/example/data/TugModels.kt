package com.example.data

import kotlinx.serialization.Serializable

@Serializable
data class UbuntuHostStatus(
    val status: String = "online",
    val mode: String = "local",
    val detail: String = "",
    val platform: String = "",
    val nodeVersion: String = "",
    val workspaceDir: String = "",
)

@Serializable
data class PocketBaseStatus(
    val status: String = "offline",
    val url: String = "",
    val port: String = "8091",
    val detail: String = "",
)

@Serializable
data class AiRouterStatus(
    val status: String = "offline",
    val geminiReady: Boolean = false,
    val geminiModel: String = "gemini-2.5-flash",
    val customEndpoint: String = "",
    val customModel: String = "warcore-local-v1",
    val customReachable: Boolean = false,
    val detail: String = "",
)

@Serializable
data class AndroidEngineStatus(
    val status: String = "web_only",
    val javaPath: String? = null,
    val gradlePath: String? = null,
    val zipalignPath: String? = null,
    val apksignerPath: String? = null,
    val keytoolPath: String? = null,
    val androidHome: String? = null,
    val detail: String = "",
)

@Serializable
data class KeystoreStatus(
    val status: String = "pending",
    val path: String = "",
    val alias: String = "tug777",
    val existsOnDisk: Boolean = false,
    val hasPassword: Boolean = false,
    val detail: String = "",
)

@Serializable
data class TopologyStatus(
    val checkedAt: String = "",
    val ubuntuHost: UbuntuHostStatus = UbuntuHostStatus(),
    val pocketbase: PocketBaseStatus = PocketBaseStatus(),
    val aiRouter: AiRouterStatus = AiRouterStatus(),
    val androidEngine: AndroidEngineStatus = AndroidEngineStatus(),
    val keystore: KeystoreStatus = KeystoreStatus(),
)

@Serializable
data class SanitizedEnvStatus(
    val PORT: String = "3000",
    val EXEC_MODE: String = "local",
    val SSH_HOST: String = "",
    val SSH_PORT: String = "22",
    val SSH_USER: String = "ubuntu",
    val SSH_KEY_PATH: String = "",
    val PB_HOST: String = "127.0.0.1",
    val PB_PORT: String = "8091",
    val PB_URL: String = "http://127.0.0.1:8091",
    val GEMINI_MODEL: String = "gemini-2.5-flash",
    val CUSTOM_AI_ENDPOINT: String = "",
    val CUSTOM_AI_MODEL: String = "warcore-local-v1",
    val GITHUB_DEFAULT_USER: String = "tairipascacio-design",
    val KEYSTORE_PATH: String = "/opt/tug777-standalone/keys/tug777.keystore",
    val KEYSTORE_ALIAS: String = "tug777",
    val WORKSPACE_DIR: String = "/opt/tug777-standalone/projects",
    val RESOLVED_WORKSPACE_DIR: String = "",
    val PUBLIC_DOMAIN: String = "",
    val ADMIN_USER: String = "admin",
    val maskedGithubToken: String = "",
    val maskedKeystorePass: String = "",
    val maskedKeyPass: String = "",
    val maskedAdminPassword: String = "",
    val maskedSessionSecret: String = "",
    val hasGeminiKey: Boolean = false,
    val hasGithubToken: Boolean = false,
    val hasKeystorePass: Boolean = false,
    val hasKeyPass: Boolean = false,
    val hasAdminPassword: Boolean = false,
    val hasSessionSecret: Boolean = false,
    val envFileExists: Boolean = false,
    val envFilePermissions: String? = null,
)

@Serializable
data class ProjectRecord(
    val id: String,
    val name: String,
    val slug: String,
    val packageId: String,
    val platform: String = "hybrid",
    val source: String = "scratch",
    val repoUrl: String? = null,
    val language: String? = null,
    val description: String = "",
    val workspacePath: String = "",
    val version: String = "1.0.0",
    val androidVersionCode: Int? = null,
    val hubBaseUrl: String? = null,
    val hubAppId: String? = null,
    val status: String = "ready",
    val lastBuildId: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class BuildRecord(
    val id: String,
    val projectId: String,
    val projectName: String,
    val slug: String,
    val packageId: String,
    val version: String,
    val versionCode: Int? = null,
    val target: String = "web",
    val status: String = "completed",
    val signed: Boolean = false,
    val signatureLabel: String = "",
    val artifactName: String? = null,
    val artifactPath: String? = null,
    val downloadUrl: String? = null,
    val shareUrl: String? = null,
    val sha256: String? = null,
    val fileSizeBytes: Long? = null,
    val logs: List<String> = emptyList(),
    val createdAt: String = "",
    val finishedAt: String? = null,
)

@Serializable
data class GithubRepoItem(
    val id: Long,
    val name: String,
    val fullName: String,
    val description: String = "",
    val language: String = "Otro",
    val cloneUrl: String,
    val htmlUrl: String = "",
    val updatedAt: String = "",
    val defaultBranch: String = "main",
    val isPrivate: Boolean = false,
    val stars: Int = 0,
)

@Serializable
data class LogEntry(
    val id: String,
    val jobId: String,
    val timestamp: String,
    val level: String = "info",
    val message: String,
)

fun formatBytes(bytes: Long?): String {
    if (bytes == null || bytes <= 0L) return "0 B"
    val units = listOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var idx = 0
    while (value >= 1024.0 && idx < units.lastIndex) {
        value /= 1024.0
        idx++
    }
    return if (idx == 0) "${value.toLong()} B" else String.format("%.2f %s", value, units[idx])
}

fun filterGithubRepos(
    repos: List<GithubRepoItem>,
    query: String,
    language: String,
): List<GithubRepoItem> {
    val q = query.trim().lowercase()
    return repos.filter { repo ->
        val matchesText = q.isEmpty() ||
            repo.name.lowercase().contains(q) ||
            repo.description.lowercase().contains(q)
        val matchesLang = language.isEmpty() ||
            language == "ALL" ||
            repo.language.equals(language, ignoreCase = true)
        matchesText && matchesLang
    }
}
