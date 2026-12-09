package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GoldParticlesCanvas
import com.example.ui.components.TugBanner
import com.example.ui.components.TugGoldButton
import com.example.ui.components.TugOutlineGoldButton
import com.example.ui.components.TugTextField
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.TugBlack
import com.example.ui.theme.TugBorder
import com.example.ui.theme.TugCard
import com.example.ui.theme.TugGold
import com.example.ui.theme.TugGoldLight
import com.example.ui.theme.TugRose
import com.example.ui.theme.TugTextMuted
import com.example.ui.theme.TugTextPrimary
import com.example.ui.theme.TugTextSecondary

@Composable
fun LoginScreen(
    initialServerUrl: String,
    needsSetup: Boolean,
    loading: Boolean,
    errorMessage: String?,
    onSubmit: (serverUrl: String, username: String, password: String) -> Unit,
    onUseLocalWorkspace: () -> Unit,
) {
    var serverUrl by remember(initialServerUrl) { mutableStateOf(initialServerUrl) }
    var username by remember { mutableStateOf("admin") }
    var password by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TugBlack)
            .systemBarsPadding(),
    ) {
        GoldParticlesCanvas(density = 28)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = TugCard,
                border = BorderStroke(1.dp, TugGold.copy(alpha = 0.4f)),
            ) {
                Column {
                    TugBanner(height = 144.dp, rounded = false)

                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "TUG777",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Black,
                                fontStyle = FontStyle.Italic,
                                fontSize = 30.sp,
                                letterSpacing = 4.sp,
                                color = TugGold,
                            )
                            Text(
                                text = "PLATFORM APPS · ACCESO PROTEGIDO",
                                style = MaterialTheme.typography.labelMedium,
                                letterSpacing = 1.8.sp,
                                color = TugGold.copy(alpha = 0.85f),
                            )
                        }

                        if (needsSetup) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = TugBlack.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, TugGold.copy(alpha = 0.4f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = TugGold,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Primer acceso detectado sin ADMIN_PASSWORD. Define tus credenciales iniciales para proteger el panel.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TugGoldLight,
                                    )
                                }
                            }
                        }

                        TugTextField(
                            label = "Servidor API (EXPO_PUBLIC_API_URL)",
                            value = serverUrl,
                            onValueChange = { serverUrl = it },
                            placeholder = "https://tu-servidor-tug777.com",
                            mono = true,
                            testTag = "login_server_url_input",
                        )

                        TugTextField(
                            label = "Usuario administrador",
                            value = username,
                            onValueChange = { username = it },
                            placeholder = "admin",
                            testTag = "login_username_input",
                        )

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Contraseña",
                                style = MaterialTheme.typography.bodySmall,
                                color = TugTextSecondary,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                placeholder = {
                                    Text(
                                        text = if (needsSetup) "Mínimo 6 caracteres" else "••••••••",
                                        color = TugTextMuted,
                                    )
                                },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = TugTextPrimary),
                                shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = TugBlack,
                                    unfocusedContainerColor = TugBlack,
                                    focusedBorderColor = TugGold,
                                    unfocusedBorderColor = TugBorder,
                                    cursorColor = TugGold,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_password_input"),
                            )
                        }

                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = TugRose.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, TugRose.copy(alpha = 0.45f)),
                            ) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TugRose,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(2.dp))

                        TugGoldButton(
                            text = if (needsSetup) {
                                if (loading) "Guardando acceso..." else "Configurar Acceso y Entrar"
                            } else {
                                if (loading) "Verificando..." else "Entrar al Panel TUG777"
                            },
                            icon = if (needsSetup) Icons.Default.Lock else Icons.AutoMirrored.Filled.Login,
                            loading = loading,
                            onClick = { onSubmit(serverUrl, username, password) },
                            testTag = "login_submit_button",
                        )

                        if (serverUrl.isBlank()) {
                            TugOutlineGoldButton(
                                text = "Modo Workspace Local (sin servidor)",
                                icon = Icons.Default.Smartphone,
                                onClick = onUseLocalWorkspace,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "login_local_mode_button",
                            )
                        }
                    }
                }
            }
        }
    }
}
