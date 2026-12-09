package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.TugBlack
import com.example.ui.theme.TugBorder
import com.example.ui.theme.TugCard
import com.example.ui.theme.TugGold
import com.example.ui.theme.TugGoldDark
import com.example.ui.theme.TugGoldLight
import com.example.ui.theme.TugObsidian
import com.example.ui.theme.TugTextMuted
import com.example.ui.theme.TugTextPrimary
import com.example.ui.theme.TugTextSecondary
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class GoldParticle(
    val xFraction: Float,
    val yFraction: Float,
    val radius: Float,
    val speed: Float,
    val phase: Float,
    val alpha: Float,
)

@Composable
fun GoldParticlesCanvas(
    modifier: Modifier = Modifier,
    density: Int = 34,
) {
    val particles = remember(density) {
        val rng = Random(777)
        List(density) {
            GoldParticle(
                xFraction = rng.nextFloat(),
                yFraction = rng.nextFloat(),
                radius = 1.5f + rng.nextFloat() * 3.0f,
                speed = 0.25f + rng.nextFloat() * 0.55f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.18f + rng.nextFloat() * 0.45f,
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "goldParticles")
    val tick by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "particleTick",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        particles.forEach { p ->
            val yProgress = (p.yFraction - tick * p.speed + 1f) % 1f
            val drift = sin(tick * 2f * PI.toFloat() + p.phase) * 14f
            val cx = (p.xFraction * w + drift).coerceIn(0f, w)
            val cy = yProgress * h
            drawCircle(
                color = TugGold.copy(alpha = p.alpha),
                radius = p.radius,
                center = Offset(cx, cy),
            )
        }
    }
}

@Composable
fun TugBanner(
    modifier: Modifier = Modifier,
    height: Dp = 160.dp,
    rounded: Boolean = true,
) {
    val shape = if (rounded) RoundedCornerShape(12.dp) else RoundedCornerShape(0.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(TugObsidian)
            .then(
                if (rounded) {
                    Modifier.border(1.dp, TugGold.copy(alpha = 0.30f), shape)
                } else {
                    Modifier
                },
            ),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_tug777_banner),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            TugBlack.copy(alpha = 0.18f),
                            Color.Transparent,
                            TugBlack.copy(alpha = 0.72f),
                        ),
                    ),
                ),
        )
    }
}

/**
 * Marca de agua fija en texto plano "tug777" (sin cuadros ni números separados).
 */
@Composable
fun BoxScope.TugFixedWatermark(
    extraBottomPadding: Dp = 16.dp,
) {
    Text(
        text = stringResource(R.string.watermark_text),
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Black,
        fontStyle = FontStyle.Italic,
        fontSize = 15.sp,
        letterSpacing = 2.2.sp,
        color = TugGold.copy(alpha = 0.42f),
        style = MaterialTheme.typography.titleMedium.copy(
            shadow = Shadow(
                color = TugBlack.copy(alpha = 0.8f),
                offset = Offset(0f, 1.5f),
                blurRadius = 3f,
            ),
        ),
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .navigationBarsPadding()
            .padding(end = 18.dp, bottom = extraBottomPadding)
            .testTag("fixed_tug777_watermark"),
    )
}

@Composable
fun TugSectionCard(
    modifier: Modifier = Modifier,
    borderColor: Color = TugBorder,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = TugCard,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun TugGoldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    testTag: String,
) {
    val brush = Brush.linearGradient(
        listOf(TugGoldLight, TugGold, TugGoldDark),
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                brush = brush,
                alpha = if (enabled && !loading) 1f else 0.45f,
            )
            .clickable(enabled = enabled && !loading, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = TugObsidian,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TugObsidian,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                color = TugObsidian,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun TugOutlineGoldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, TugGold.copy(alpha = 0.55f)),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TugGold,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = TugGold,
        )
    }
}

@Composable
fun TugTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    mono: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    enabled: Boolean = true,
    testTag: String,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = TugTextSecondary,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = singleLine,
            minLines = minLines,
            placeholder = {
                Text(
                    text = placeholder,
                    color = TugTextMuted,
                    fontFamily = if (mono) JetBrainsMonoFontFamily else null,
                )
            },
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = TugTextPrimary,
                fontFamily = if (mono) JetBrainsMonoFontFamily else MaterialTheme.typography.bodyMedium.fontFamily,
            ),
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = TugBlack,
                unfocusedContainerColor = TugBlack,
                disabledContainerColor = TugBlack.copy(alpha = 0.6f),
                focusedBorderColor = TugGold,
                unfocusedBorderColor = TugBorder,
                cursorColor = TugGold,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        )
    }
}

data class SelectOption(
    val value: String,
    val label: String,
)

@Composable
fun TugSelectField(
    label: String,
    selectedValue: String,
    options: List<SelectOption>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Seleccionar...",
    testTag: String,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.value == selectedValue }?.label ?: placeholder

    Column(modifier = modifier.fillMaxWidth()) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = TugTextSecondary,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(enabled = options.isNotEmpty()) { expanded = true }
                    .testTag(testTag),
                shape = RoundedCornerShape(10.dp),
                color = TugBlack,
                border = BorderStroke(1.dp, TugBorder),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = selectedLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (options.isEmpty()) TugTextMuted else TugTextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = TugGold,
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(TugCard),
            ) {
                options.forEach { opt ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = opt.label,
                                color = if (opt.value == selectedValue) TugGold else TugTextPrimary,
                                fontWeight = if (opt.value == selectedValue) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        onClick = {
                            onSelect(opt.value)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}
