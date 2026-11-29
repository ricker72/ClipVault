package com.tiktokdownloader.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiktokdownloader.app.ui.theme.TikTokBlack
import com.tiktokdownloader.app.ui.theme.TikTokCyan
import com.tiktokdownloader.app.ui.theme.TikTokPink
import com.tiktokdownloader.app.ui.theme.TikTokPurple
import com.tiktokdownloader.app.ui.theme.TikTokWhite
import kotlinx.coroutines.delay

@Composable
fun IntroScreen(onFinished: () -> Unit) {
    var started by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }

    fun finish() {
        if (!finished) {
            finished = true
            onFinished()
        }
    }

    LaunchedEffect(Unit) {
        started = true
        delay(2800)
        finish()
    }

    val infinite = rememberInfiniteTransition(label = "intro-infinite")
    val gradientShift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Reverse),
        label = "gradient-shift"
    )
    val floatA by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse),
        label = "float-a"
    )
    val floatB by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Reverse),
        label = "float-b"
    )

    val logoScale by animateFloatAsState(
        targetValue = if (started) 1f else 0.55f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 140f),
        label = "logo-scale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(700),
        label = "logo-alpha"
    )
    val logoRotation by animateFloatAsState(
        targetValue = if (started) 0f else -35f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 120f),
        label = "logo-rotation"
    )
    val textOffset by animateDpAsState(
        targetValue = if (started) 0.dp else 48.dp,
        animationSpec = tween(900, delayMillis = 250),
        label = "text-offset"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(900, delayMillis = 250),
        label = "text-alpha"
    )
    val progress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(2800, easing = LinearEasing),
        label = "intro-progress"
    )

    val background = Brush.linearGradient(
        colors = listOf(TikTokBlack, TikTokPurple, TikTokPink, TikTokCyan),
        start = Offset(gradientShift * 500f, 0f),
        end = Offset(1100f, 1500f - gradientShift * 500f)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Partículas decorativas con movimiento infinito
        Box(
            modifier = Modifier
                .offset(x = (30 + floatA * 60).dp, y = (120 + floatA * 40).dp)
                .size(150.dp)
                .alpha(0.18f)
                .background(TikTokCyan, CircleShape)
        )
        Box(
            modifier = Modifier
                .offset(x = (250 - floatB * 50).dp, y = (520 + floatB * 70).dp)
                .size(210.dp)
                .alpha(0.14f)
                .background(TikTokPink, CircleShape)
        )
        Box(
            modifier = Modifier
                .offset(x = (150 + floatA * 40).dp, y = (700 - floatB * 60).dp)
                .size(120.dp)
                .alpha(0.16f)
                .background(TikTokWhite, CircleShape)
        )

        TextButton(
            onClick = { finish() },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
        ) {
            Text(text = "Omitir", color = TikTokWhite, fontWeight = FontWeight.Medium)
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(150.dp)
                    .alpha(logoAlpha)
                    .graphicsLayer(scaleX = logoScale, scaleY = logoScale, rotationZ = logoRotation),
                contentAlignment = Alignment.Center
            ) {
                AppLogo(size = 140.dp)
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "Tiktok Downloader",
                color = TikTokWhite,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .offset(y = textOffset)
                    .alpha(textAlpha)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Videos · Imágenes · MP3",
                color = TikTokCyan,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .offset(y = textOffset)
                    .alpha(textAlpha)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Sin marca de agua. Rápido y gratis.",
                color = TikTokWhite.copy(alpha = 0.75f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(textAlpha)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(progress)
                .height(4.dp)
                .background(
                    Brush.horizontalGradient(listOf(TikTokPink, TikTokCyan))
                )
        )
    }
}
