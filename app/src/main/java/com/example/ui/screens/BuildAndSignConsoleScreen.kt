package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.BuildRecord
import com.example.data.LogEntry
import com.example.data.ProjectRecord
import com.example.data.formatBytes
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
import com.example.ui.theme.TugTextMuted
import com.example.ui.theme.TugTextPrimary
import com.example.ui.theme.TugTextSecondary

@Composable
fun BuildAndSignConsoleScreen(
    projects: List<ProjectRecord>,
    selectedProjectId: String?,
    builds: List<BuildRecord>,
    logs: List<LogEntry>,
    hubSaving: Boolean,
    hubFeedback: Pair<Boolean, String>?,
    onTriggerBuild: (projectId: String, target: String, version: String) -> Unit,
    onSaveHub: (projectId: String, hubBaseUrl: String, hubAppId: String) -> Unit,
    onInspectDelivery: (buildId: String) -> Unit,
) {
    var projectId by remember(selectedProjectId, projects) {
        mutableStateOf(selectedProjectId ?: projects.firstOrNull()?.id ?: "")
    }
    var target by remember { mutableStateOf("web") }
    var version by remember { mutableStateOf("1.0.0") }

    var hubBaseUrl by remember { mutableStateOf("") }
    var hubAppId by remember { mutableStateOf("") }

    LaunchedEffect(projectId, projects) {
        val activeProj = projects.firstOrNull { it.id == projectId }
        if (activeProj != null) {
            version = activeProj.version.ifBlank { "1.0.0" }
            hubBaseUrl = activeProj.hubBaseUrl.orEmpty()
            hubAppId = activeProj.hubAppId.orEmpty()
        }
    }

    val hasActiveBuild = builds.any { it.status == "running" || it.status == "queued" }
    val queuedCount = builds.count { it.status == "queued" }

    val consoleScrollState = rememberScrollState()
    LaunchedEffect(logs.size) {
        consoleScrollState.animateScrollTo(consoleScrollState.maxValue)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Compiler Controls
        TugSectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Motor de Compilación, Sello y Firma",
                    style = MaterialTheme.typography.titleMedium,
                    color = TugGoldLight,
                    modifier = Modifier.weight(1f),
                )
                if (hasActiveBuild) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = TugBlack,
                        border = BorderStroke(1.dp, TugGold.copy(alpha = 0.4f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                color = TugGold,
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = "Cola: 1 activa" + if (queuedCount > 0) " · $queuedCount en espera" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = TugGold,
                            )
                        }
                    }
                }
            }

            Text(
                text = "Inyecta metadatos TUG777, marca de agua tug777 y firma zipalign + apksigner v2/v3 (.APK) o jarsigner (.AAB).",
                style = MaterialTheme.typography.bodySmall,
                color = TugTextSecondary,
            )

            HorizontalDivider(color = TugBorder)

            TugSelectField(
                label = "Proyecto objetivo",
                selectedValue = projectId,
                options = projects.map { SelectOption(it.id, "${it.name} (${it.packageId})") },
                onSelect = { projectId = it },
                placeholder = "Sin proyectos disponibles",
                testTag = "build_project_select",
            )

            TugSelectField(
                label = "Formato de salida",
                selectedValue = target,
                options = listOf(
                    SelectOption("web", "Bundle Web (.ZIP)"),
                    SelectOption("apk", "Android Instalable (.APK)"),
                    SelectOption("aab", "Google Play Bundle (.AAB)"),
                ),
                onSelect = { target = it },
                testTag = "build_target_select",
            )

            TugTextField(
                label = "Versión (versionCode auto-incrementa)",
                value = version,
                onValueChange = { version = it },
                placeholder = "1.0.0",
                mono = true,
                testTag = "build_version_input",
            )

            TugGoldButton(
                text = if (hasActiveBuild) "Encolar Compilación TUG777" else "Iniciar Compilación TUG777",
                icon = Icons.Default.Build,
                enabled = projectId.isNotBlank(),
                onClick = { onTriggerBuild(projectId, target, version.ifBlank { "1.0.0" }) },
                testTag = "trigger_build_button",
            )
        }

        // Hub Connection
        TugSectionCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Link,
                    contentDescription = null,
                    tint = TugGold,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Conexión Opcional al Hub Centralizado",
                    style = MaterialTheme.typography.titleMedium,
                    color = TugTextPrimary,
                )
            }
            Text(
                text = "Si ambos campos están definidos, el pipeline inyecta /api/public/verificar-licencia sin bloquear la app.",
                style = MaterialTheme.typography.bodySmall,
                color = TugTextSecondary,
            )

            HorizontalDivider(color = TugBorder)

            TugTextField(
                label = "HUB_BASE_URL",
                value = hubBaseUrl,
                onValueChange = { hubBaseUrl = it },
                placeholder = "https://hub.tudominio.com",
                mono = true,
                testTag = "hub_base_url_input",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                TugTextField(
                    label = "HUB_APP_ID",
                    value = hubAppId,
                    onValueChange = { hubAppId = it },
                    placeholder = "app_tug777_001",
                    mono = true,
                    modifier = Modifier.weight(1f),
                    testTag = "hub_app_id_input",
                )
                TugOutlineGoldButton(
                    text = if (hubSaving) "Guardando..." else "Guardar Hub",
                    enabled = projectId.isNotBlank() && !hubSaving,
                    onClick = { onSaveHub(projectId, hubBaseUrl, hubAppId) },
                    testTag = "save_hub_button",
                )
            }

            hubFeedback?.let { (ok, msg) ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (ok) TugGoldLight else TugRose,
                )
            }
        }

        // Live Streaming Console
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
                        imageVector = Icons.Default.Terminal,
                        contentDescription = null,
                        tint = TugGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Consola de Streaming en Tiempo Real",
                        style = MaterialTheme.typography.titleMedium,
                        color = TugTextPrimary,
                    )
                }
                Text(
                    text = "${logs.size} líneas",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = TugTextSecondary,
                )
            }

            HorizontalDivider(color = TugBorder)

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TugBlack,
                border = BorderStroke(1.dp, TugBorder),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .verticalScroll(consoleScrollState)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (logs.isEmpty()) {
                        Text(
                            text = "Esperando comandos de clonación, orquestación IA, compilación o firma...",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = TugTextMuted,
                        )
                    } else {
                        logs.forEach { entry ->
                            val msgColor = when (entry.level) {
                                "error" -> TugRose
                                "warn" -> TugAmber
                                "success" -> TugEmerald
                                "cmd" -> TugGoldLight
                                else -> TugTextSecondary
                            }
                            val timeShort = entry.timestamp.substringAfter("T").take(8)
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = TugTextMuted)) {
                                        append("$timeShort ")
                                    }
                                    withStyle(SpanStyle(color = msgColor)) {
                                        append(entry.message)
                                    }
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }

        // Build History
        TugSectionCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Historial de Compilaciones",
                    style = MaterialTheme.typography.titleMedium,
                    color = TugTextPrimary,
                )
                Text(
                    text = "${builds.size} registros",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = TugTextSecondary,
                )
            }

            HorizontalDivider(color = TugBorder)

            if (builds.isEmpty()) {
                Text(
                    text = "Todavía no se ha ejecutado ninguna compilación.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TugTextMuted,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    builds.forEach { b ->
                        val statusLabel = when {
                            b.status == "queued" -> "En cola"
                            b.status == "running" -> "Compilando..."
                            b.signed -> "Firmado"
                            b.status == "requires_sdk" -> "Bundle SDK"
                            b.status == "failed" -> "Error"
                            else -> "Completado"
                        }
                        val statusColor = when {
                            b.signed || b.status == "completed" -> TugEmerald
                            b.status == "failed" -> TugRose
                            else -> TugAmber
                        }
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
                                        text = b.projectName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = TugTextPrimary,
                                    )
                                    Text(
                                        text = "${b.target.uppercase()} · v${b.version}" +
                                            (b.versionCode?.let { " (code $it)" } ?: "") +
                                            " · ${formatBytes(b.fileSizeBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TugTextSecondary,
                                    )
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor,
                                    )
                                }

                                if (!b.downloadUrl.isNullOrBlank()) {
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clickable { onInspectDelivery(b.id) }
                                            .testTag("inspect_build_${b.id}"),
                                        shape = RoundedCornerShape(8.dp),
                                        color = TugBlack,
                                        border = BorderStroke(1.dp, TugGold.copy(alpha = 0.45f)),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = if (b.target == "apk") "Tarjeta / QR" else "Ver entrega",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                color = TugGold,
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = null,
                                                tint = TugGold,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
