package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BuildRecord
import com.example.data.QrMetadataResult
import com.example.data.formatBytes
import com.example.ui.components.TugBanner
import com.example.ui.components.TugGoldButton
import com.example.ui.components.TugOutlineGoldButton
import com.example.ui.components.TugSectionCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TugAmber
import com.example.ui.theme.TugBlack
import com.example.ui.theme.TugBorder
import com.example.ui.theme.TugCard
import com.example.ui.theme.TugEmerald
import com.example.ui.theme.TugGold
import com.example.ui.theme.TugObsidian
import com.example.ui.theme.TugTextMuted
import com.example.ui.theme.TugTextPrimary
import com.example.ui.theme.TugTextSecondary
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

@Composable
fun DistributionScreen(
    builds: List<BuildRecord>,
    selectedBuildId: String?,
    onSelectBuild: (String) -> Unit,
    onFetchQrMetadata: suspend (BuildRecord) -> QrMetadataResult,
) {
    val deliverableBuilds = remember(builds) {
        builds.filter { !it.downloadUrl.isNullOrBlank() }
    }
    val activeBuild = remember(deliverableBuilds, selectedBuildId) {
        deliverableBuilds.firstOrNull { it.id == selectedBuildId } ?: deliverableBuilds.firstOrNull()
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (deliverableBuilds.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Entregas disponibles:",
                    style = MaterialTheme.typography.bodySmall,
                    color = TugTextSecondary,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    deliverableBuilds.forEach { b ->
                        val active = activeBuild?.id == b.id
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { onSelectBuild(b.id) }
                                .testTag("delivery_chip_${b.id}"),
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) TugGold else TugBlack,
                            border = BorderStroke(1.dp, if (active) TugGold else TugBorder),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${b.projectName} · ${b.target.uppercase()} v${b.version}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) TugObsidian else TugTextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeBuild != null) {
            DeliveryCard(
                build = activeBuild,
                onFetchQrMetadata = onFetchQrMetadata,
            )
        } else {
            TugSectionCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "No hay artefactos compilados todavía.",
                        style = MaterialTheme.typography.titleMedium,
                        color = TugTextPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Compila cualquier proyecto en Web, .APK o .AAB para publicar su tarjeta de entrega aquí.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TugTextMuted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun DeliveryCard(
    build: BuildRecord,
    onFetchQrMetadata: suspend (BuildRecord) -> QrMetadataResult,
) {
    val context = LocalContext.current
    var qrMeta by remember(build.id) { mutableStateOf<QrMetadataResult?>(null) }
    var copied by remember(build.id) { mutableStateOf(false) }

    val isDirectApk = build.target == "apk" && (build.artifactName?.endsWith(".apk") == true)
    val isPlayBundle = build.target == "aab"

    LaunchedEffect(build.id, build.downloadUrl) {
        qrMeta = onFetchQrMetadata(build)
    }

    val resolvedDownloadUrl = qrMeta?.downloadUrl?.ifBlank { build.downloadUrl.orEmpty() }
        ?: build.downloadUrl.orEmpty()
    val resolvedShareUrl = qrMeta?.shareUrl?.ifBlank { resolvedDownloadUrl }
        ?: build.shareUrl.orEmpty().ifBlank { resolvedDownloadUrl }

    val qrBitmap = remember(qrMeta?.qrAllowed, resolvedDownloadUrl) {
        if (isDirectApk && (qrMeta?.qrAllowed == true || resolvedDownloadUrl.isNotBlank())) {
            generateQrBitmap(
                content = resolvedDownloadUrl,
                sizePx = 420,
                fgColor = TugGold.toArgb(),
                bgColor = TugObsidian.toArgb(),
            )
        } else {
            null
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = TugCard,
        border = BorderStroke(1.dp, TugGold.copy(alpha = 0.45f)),
    ) {
        Column {
            TugBanner(height = 170.dp, rounded = false)

            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "${build.target.uppercase()} · v${build.version}" +
                        (build.versionCode?.let { " (code $it)" } ?: "") +
                        " · ${formatBytes(build.fileSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TugGold,
                    fontWeight = FontWeight.Bold,
                )

                Text(
                    text = build.projectName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TugTextPrimary,
                )
                Text(
                    text = build.packageId,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelMedium,
                    color = TugTextSecondary,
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
                            imageVector = if (build.signed) Icons.Default.VerifiedUser else Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = if (build.signed) TugEmerald else TugAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = build.signatureLabel.ifBlank { build.status },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = TugTextPrimary,
                            )
                            if (!build.sha256.isNullOrBlank()) {
                                Text(
                                    text = "SHA-256: ${build.sha256}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TugTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                if (isPlayBundle) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TugBlack,
                        border = BorderStroke(1.dp, TugGold.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = null,
                                tint = TugGold,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Los archivos .AAB están optimizados para Google Play Console y no se instalan directamente mediante QR en Android.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TugTextSecondary,
                            )
                        }
                    }
                }

                if (resolvedDownloadUrl.isNotBlank()) {
                    TugGoldButton(
                        text = if (isPlayBundle) {
                            "Paquete para Google Play Console"
                        } else {
                            "Descargar ${build.artifactName ?: "Artefacto"}"
                        },
                        icon = Icons.Default.Download,
                        onClick = {
                            if (resolvedDownloadUrl.startsWith("http")) {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(resolvedDownloadUrl))
                                    context.startActivity(intent)
                                }
                            } else {
                                copyToClipboard(context, resolvedDownloadUrl)
                                copied = true
                            }
                        },
                        testTag = "download_artifact_button",
                    )
                }

                TugOutlineGoldButton(
                    text = if (copied) "Enlace copiado" else "Copiar enlace público",
                    icon = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                    onClick = {
                        copyToClipboard(context, resolvedShareUrl)
                        copied = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "copy_share_link_button",
                )

                if (isDirectApk) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = TugBlack,
                        border = BorderStroke(1.dp, TugGold.copy(alpha = 0.35f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (qrBitmap != null) {
                                Box(
                                    modifier = Modifier
                                        .background(TugObsidian, RoundedCornerShape(10.dp))
                                        .padding(8.dp),
                                ) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = "Código QR para descargar APK",
                                        modifier = Modifier.size(176.dp),
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Default.QrCode2,
                                    contentDescription = "Generando QR",
                                    tint = TugGold,
                                    modifier = Modifier.size(48.dp),
                                )
                            }
                            Text(
                                text = "Escanea para instalar .APK en móvil",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = TugGold,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, value: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("TUG777", value))
}

private fun generateQrBitmap(
    content: String,
    sizePx: Int,
    fgColor: Int,
    bgColor: Int,
): Bitmap? {
    if (content.isBlank()) return null
    return runCatching {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix.get(x, y)) fgColor else bgColor
            }
        }
        Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }.getOrElse {
        null
    }
}
