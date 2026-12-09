package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.TopologyStatus
import com.example.ui.theme.TugAmber
import com.example.ui.theme.TugBlack
import com.example.ui.theme.TugBorder
import com.example.ui.theme.TugEmerald
import com.example.ui.theme.TugGold
import com.example.ui.theme.TugObsidian
import com.example.ui.theme.TugRose
import com.example.ui.theme.TugTextSecondary

private data class InfraNodeUi(
    val label: String,
    val value: String,
    val ok: Boolean,
    val warn: Boolean,
    val icon: ImageVector,
)

@Composable
fun InfraTopologyStrip(
    topology: TopologyStatus?,
    loading: Boolean,
    onRefresh: () -> Unit,
) {
    val nodes = listOf(
        InfraNodeUi(
            label = "Servidor Ubuntu",
            value = topology?.let {
                val st = when (it.ubuntuHost.status) {
                    "online" -> "Activo"
                    "degraded" -> "Parcial"
                    else -> "Sin conexión"
                }
                "${it.ubuntuHost.mode.uppercase()} · $st"
            } ?: "Sondeando...",
            ok = topology?.ubuntuHost?.status == "online",
            warn = topology?.ubuntuHost?.status == "degraded",
            icon = Icons.Default.Dns,
        ),
        InfraNodeUi(
            label = "PocketBase",
            value = topology?.let {
                val st = if (it.pocketbase.status == "online") "Conectado" else "Local / Inactivo"
                "$st · :${it.pocketbase.port}"
            } ?: "Sondeando...",
            ok = topology?.pocketbase?.status == "online",
            warn = topology?.pocketbase?.status == "offline",
            icon = Icons.Default.Layers,
        ),
        InfraNodeUi(
            label = "Router IA (/v1/ai)",
            value = topology?.let {
                when (it.aiRouter.status) {
                    "online" -> "Operativo"
                    "degraded" -> "Parcial"
                    else -> "Sin configurar"
                }
            } ?: "Sondeando...",
            ok = topology?.aiRouter?.status == "online",
            warn = topology?.aiRouter?.status == "degraded",
            icon = Icons.Default.Memory,
        ),
        InfraNodeUi(
            label = "Motor Android",
            value = topology?.let {
                if (it.androidEngine.status == "ready") "JDK + Gradle listos" else "Solo Web / Bundle"
            } ?: "Sondeando...",
            ok = topology?.androidEngine?.status == "ready",
            warn = topology?.androidEngine?.status != "ready",
            icon = Icons.Default.Build,
        ),
        InfraNodeUi(
            label = "Keystore (${topology?.keystore?.alias ?: "tug777"})",
            value = topology?.let {
                if (it.keystore.status == "verified") "Firmado listo" else "Pendiente"
            } ?: "Sondeando...",
            ok = topology?.keystore?.status == "verified",
            warn = topology?.keystore?.status != "verified",
            icon = Icons.Default.Key,
        ),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(TugObsidian)
            .padding(vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            nodes.forEach { node ->
                val color = when {
                    node.ok -> TugEmerald
                    node.warn -> TugAmber
                    else -> TugRose
                }
                Surface(
                    modifier = Modifier.widthIn(min = 160.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = TugBlack,
                    border = BorderStroke(1.dp, TugBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = node.icon,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(16.dp),
                        )
                        Column {
                            Text(
                                text = node.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = TugTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = node.value,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = color,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(enabled = !loading, onClick = onRefresh)
                    .testTag("probe_infra_button"),
                shape = RoundedCornerShape(10.dp),
                color = TugObsidian,
                border = BorderStroke(1.dp, TugGold.copy(alpha = 0.4f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = TugGold,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = TugGold,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = "Sondear Infra",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = TugGold,
                    )
                }
            }
        }
    }
}
