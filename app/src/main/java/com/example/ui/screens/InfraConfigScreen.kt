package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.SanitizedEnvStatus
import com.example.data.TopologyStatus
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
import com.example.ui.theme.TugRose
import com.example.ui.theme.TugTextPrimary
import com.example.ui.theme.TugTextSecondary

@Composable
fun InfraConfigScreen(
    apiBaseUrl: String,
    env: SanitizedEnvStatus?,
    topology: TopologyStatus?,
    saving: Boolean,
    generatingKs: Boolean,
    feedback: Pair<Boolean, String>?,
    onSave: (apiUrlOverride: String, fields: Map<String, String>) -> Unit,
    onGenerateKeystore: () -> Unit,
) {
    var apiUrlOverride by remember(apiBaseUrl) { mutableStateOf(apiBaseUrl) }
    var execMode by remember(env?.EXEC_MODE) { mutableStateOf(env?.EXEC_MODE ?: "local") }
    var sshHost by remember(env?.SSH_HOST) { mutableStateOf(env?.SSH_HOST ?: "") }
    var sshPort by remember(env?.SSH_PORT) { mutableStateOf(env?.SSH_PORT ?: "22") }
    var sshUser by remember(env?.SSH_USER) { mutableStateOf(env?.SSH_USER ?: "ubuntu") }
    var sshKeyPath by remember(env?.SSH_KEY_PATH) { mutableStateOf(env?.SSH_KEY_PATH ?: "") }
    var pbHost by remember(env?.PB_HOST) { mutableStateOf(env?.PB_HOST ?: "127.0.0.1") }
    var pbPort by remember(env?.PB_PORT) { mutableStateOf(env?.PB_PORT ?: "8091") }
    var pbUrl by remember(env?.PB_URL) { mutableStateOf(env?.PB_URL ?: "http://127.0.0.1:8091") }
    var geminiModel by remember(env?.GEMINI_MODEL) { mutableStateOf(env?.GEMINI_MODEL ?: "gemini-2.5-flash") }
    var customAiEndpoint by remember(env?.CUSTOM_AI_ENDPOINT) { mutableStateOf(env?.CUSTOM_AI_ENDPOINT ?: "") }
    var customAiModel by remember(env?.CUSTOM_AI_MODEL) { mutableStateOf(env?.CUSTOM_AI_MODEL ?: "warcore-local-v1") }
    var githubUser by remember(env?.GITHUB_DEFAULT_USER) {
        mutableStateOf(env?.GITHUB_DEFAULT_USER ?: "tairipascacio-design")
    }
    var githubToken by remember(env?.maskedGithubToken) { mutableStateOf(env?.maskedGithubToken ?: "") }
    var keystorePath by remember(env?.KEYSTORE_PATH) {
        mutableStateOf(env?.KEYSTORE_PATH ?: "/opt/tug777-standalone/keys/tug777.keystore")
    }
    var keystoreAlias by remember(env?.KEYSTORE_ALIAS) { mutableStateOf(env?.KEYSTORE_ALIAS ?: "tug777") }
    var keystorePass by remember(env?.maskedKeystorePass) { mutableStateOf(env?.maskedKeystorePass ?: "") }
    var keyPass by remember(env?.maskedKeyPass) { mutableStateOf(env?.maskedKeyPass ?: "") }
    var workspaceDir by remember(env?.WORKSPACE_DIR) {
        mutableStateOf(env?.WORKSPACE_DIR ?: "/opt/tug777-standalone/projects")
    }
    var publicDomain by remember(env?.PUBLIC_DOMAIN) { mutableStateOf(env?.PUBLIC_DOMAIN ?: "") }
    var adminUser by remember(env?.ADMIN_USER) { mutableStateOf(env?.ADMIN_USER ?: "admin") }
    var adminPass by remember(env?.maskedAdminPassword) { mutableStateOf(env?.maskedAdminPassword ?: "") }
    var sessionSecret by remember(env?.maskedSessionSecret) { mutableStateOf(env?.maskedSessionSecret ?: "") }

    TugSectionCard {
        Text(
            text = "Persistencia de Infraestructura y Credenciales (.env · 600)",
            style = MaterialTheme.typography.titleMedium,
            color = TugGoldLight,
        )
        Text(
            text = "Los secretos se muestran enmascarados (****xxxx) y solo se sobrescriben si ingresas un valor nuevo.",
            style = MaterialTheme.typography.bodySmall,
            color = TugTextSecondary,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = TugGold,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = if (env?.envFileExists == true) {
                    ".env activo (chmod ${env.envFilePermissions ?: "600"})"
                } else {
                    "Se creará .env al guardar"
                },
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                color = TugTextSecondary,
            )
        }

        HorizontalDivider(color = TugBorder)

        TugTextField(
            label = "EXPO_PUBLIC_API_URL (Endpoint móvil)",
            value = apiUrlOverride,
            onValueChange = { apiUrlOverride = it },
            placeholder = "https://apps.tudominio.com",
            mono = true,
            testTag = "infra_api_url_input",
        )

        TugSelectField(
            label = "EXEC_MODE (Servidor Ubuntu)",
            selectedValue = execMode,
            options = listOf(
                SelectOption("local", "local (Ubuntu directo)"),
                SelectOption("ssh", "ssh (Ubuntu remoto)"),
            ),
            onSelect = { execMode = it },
            testTag = "infra_exec_mode_select",
        )

        TugTextField(
            label = "WORKSPACE_DIR",
            value = workspaceDir,
            onValueChange = { workspaceDir = it },
            mono = true,
            testTag = "infra_workspace_dir_input",
        )
        TugTextField(
            label = "PUBLIC_DOMAIN (QR y enlaces)",
            value = publicDomain,
            onValueChange = { publicDomain = it },
            placeholder = "https://apps.tudominio.com",
            mono = true,
            testTag = "infra_public_domain_input",
        )
        TugTextField(
            label = "PB_HOST (Solo localhost)",
            value = pbHost,
            onValueChange = { pbHost = it },
            mono = true,
            testTag = "infra_pb_host_input",
        )
        TugTextField(
            label = "PB_PORT (PocketBase)",
            value = pbPort,
            onValueChange = { pbPort = it },
            mono = true,
            testTag = "infra_pb_port_input",
        )
        TugTextField(
            label = "PB_URL",
            value = pbUrl,
            onValueChange = { pbUrl = it },
            mono = true,
            testTag = "infra_pb_url_input",
        )
        TugTextField(
            label = "GEMINI_MODEL (Router /v1/ai)",
            value = geminiModel,
            onValueChange = { geminiModel = it },
            placeholder = "gemini-2.5-flash",
            mono = true,
            testTag = "infra_gemini_model_input",
        )
        TugTextField(
            label = "CUSTOM_AI_ENDPOINT (ej. warcore-local-v1)",
            value = customAiEndpoint,
            onValueChange = { customAiEndpoint = it },
            placeholder = "http://127.0.0.1:11434/v1/chat/completions",
            mono = true,
            testTag = "infra_custom_ai_endpoint_input",
        )
        TugTextField(
            label = "CUSTOM_AI_MODEL",
            value = customAiModel,
            onValueChange = { customAiModel = it },
            mono = true,
            testTag = "infra_custom_ai_model_input",
        )
        TugTextField(
            label = "GITHUB_DEFAULT_USER",
            value = githubUser,
            onValueChange = { githubUser = it },
            mono = true,
            testTag = "infra_github_user_input",
        )
        TugTextField(
            label = "GITHUB_TOKEN (repos privados / cuota)",
            value = githubToken,
            onValueChange = { githubToken = it },
            placeholder = env?.maskedGithubToken?.ifBlank { "ghp_..." } ?: "ghp_...",
            mono = true,
            testTag = "infra_github_token_input",
        )

        HorizontalDivider(color = TugBorder)

        TugTextField(
            label = "ADMIN_USER",
            value = adminUser,
            onValueChange = { adminUser = it },
            mono = true,
            testTag = "infra_admin_user_input",
        )
        TugTextField(
            label = "ADMIN_PASSWORD",
            value = adminPass,
            onValueChange = { adminPass = it },
            placeholder = "Nueva contraseña admin",
            mono = true,
            testTag = "infra_admin_pass_input",
        )
        TugTextField(
            label = "SESSION_SECRET",
            value = sessionSecret,
            onValueChange = { sessionSecret = it },
            placeholder = "Secreto HMAC de sesión",
            mono = true,
            testTag = "infra_session_secret_input",
        )

        if (execMode == "ssh") {
            HorizontalDivider(color = TugBorder)
            TugTextField(
                label = "SSH_HOST",
                value = sshHost,
                onValueChange = { sshHost = it },
                placeholder = "192.168.1.50",
                mono = true,
                testTag = "infra_ssh_host_input",
            )
            TugTextField(
                label = "SSH_PORT",
                value = sshPort,
                onValueChange = { sshPort = it },
                mono = true,
                testTag = "infra_ssh_port_input",
            )
            TugTextField(
                label = "SSH_USER",
                value = sshUser,
                onValueChange = { sshUser = it },
                mono = true,
                testTag = "infra_ssh_user_input",
            )
            TugTextField(
                label = "SSH_KEY_PATH",
                value = sshKeyPath,
                onValueChange = { sshKeyPath = it },
                placeholder = "/root/.ssh/id_ed25519",
                mono = true,
                testTag = "infra_ssh_key_input",
            )
        }

        HorizontalDivider(color = TugBorder)

        TugTextField(
            label = "KEYSTORE_PATH",
            value = keystorePath,
            onValueChange = { keystorePath = it },
            mono = true,
            testTag = "infra_keystore_path_input",
        )
        TugTextField(
            label = "KEYSTORE_ALIAS",
            value = keystoreAlias,
            onValueChange = { keystoreAlias = it },
            mono = true,
            testTag = "infra_keystore_alias_input",
        )
        TugTextField(
            label = "KEYSTORE_PASS",
            value = keystorePass,
            onValueChange = { keystorePass = it },
            placeholder = "Contraseña keystore",
            mono = true,
            testTag = "infra_keystore_pass_input",
        )
        TugTextField(
            label = "KEY_PASS",
            value = keyPass,
            onValueChange = { keyPass = it },
            placeholder = "Contraseña alias",
            mono = true,
            testTag = "infra_key_pass_input",
        )

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = TugBlack,
            border = BorderStroke(1.dp, TugBorder),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = if (env?.hasGeminiKey == true) TugEmerald else TugAmber,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gemini API (servidor): " + if (env?.hasGeminiKey == true) {
                            "Configurada · Modelo ${env.GEMINI_MODEL}"
                        } else {
                            "Pendiente en entorno del servidor"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = TugTextPrimary,
                    )
                    Text(
                        text = "Workspace efectivo: ${env?.RESOLVED_WORKSPACE_DIR?.ifBlank { "—" } ?: "—"}",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = TugTextSecondary,
                    )
                }
            }
        }

        feedback?.let { (ok, msg) ->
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

        TugOutlineGoldButton(
            text = when {
                generatingKs -> "Generando Keystore..."
                topology?.keystore?.existsOnDisk == true -> "Regenerar Keystore tug777"
                else -> "Generar Keystore tug777 en Disco"
            },
            icon = Icons.Default.Key,
            enabled = !generatingKs,
            onClick = onGenerateKeystore,
            modifier = Modifier.fillMaxWidth(),
            testTag = "generate_keystore_button",
        )

        TugGoldButton(
            text = if (saving) "Guardando..." else "Guardar en .env (600)",
            icon = Icons.Default.Save,
            loading = saving,
            onClick = {
                onSave(
                    apiUrlOverride,
                    mapOf(
                        "EXEC_MODE" to execMode,
                        "SSH_HOST" to sshHost,
                        "SSH_PORT" to sshPort,
                        "SSH_USER" to sshUser,
                        "SSH_KEY_PATH" to sshKeyPath,
                        "PB_HOST" to pbHost,
                        "PB_PORT" to pbPort,
                        "PB_URL" to pbUrl,
                        "GEMINI_MODEL" to geminiModel,
                        "CUSTOM_AI_ENDPOINT" to customAiEndpoint,
                        "CUSTOM_AI_MODEL" to customAiModel,
                        "GITHUB_DEFAULT_USER" to githubUser,
                        "GITHUB_TOKEN" to githubToken,
                        "KEYSTORE_PATH" to keystorePath,
                        "KEYSTORE_ALIAS" to keystoreAlias,
                        "KEYSTORE_PASS" to keystorePass,
                        "KEY_PASS" to keyPass,
                        "WORKSPACE_DIR" to workspaceDir,
                        "PUBLIC_DOMAIN" to publicDomain,
                        "ADMIN_USER" to adminUser,
                        "ADMIN_PASSWORD" to adminPass,
                        "SESSION_SECRET" to sessionSecret,
                    ),
                )
            },
            testTag = "save_env_button",
        )
    }
}
