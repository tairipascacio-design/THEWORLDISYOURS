package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GoldParticlesCanvas
import com.example.ui.components.TugBanner
import com.example.ui.components.TugGoldButton
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.TugBlack
import com.example.ui.theme.TugCard
import com.example.ui.theme.TugGold
import com.example.ui.theme.TugTextSecondary

@Composable
fun SplashScreen(
    onEnter: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TugBlack)
            .systemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        GoldParticlesCanvas(density = 40)

        Surface(
            modifier = Modifier
                .padding(20.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = TugCard,
            border = BorderStroke(1.dp, TugGold.copy(alpha = 0.45f)),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TugBanner(height = 190.dp, rounded = false)

                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "TUG777",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        fontSize = 36.sp,
                        letterSpacing = 5.sp,
                        color = TugGold,
                    )
                    Text(
                        text = "PLATFORM APPS",
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 3.sp,
                        color = TugGold.copy(alpha = 0.85f),
                    )
                    Text(
                        text = "Creación, orquestación IA (/v1/ai), compilación firmada Web, .APK y .AAB con distribución directa.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TugTextSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    TugGoldButton(
                        text = "Iniciar Plataforma TUG777",
                        icon = Icons.Default.Bolt,
                        onClick = onEnter,
                        testTag = "splash_enter_button",
                        modifier = Modifier.testTag("splash_enter_button"),
                    )
                }
            }
        }
    }
}
