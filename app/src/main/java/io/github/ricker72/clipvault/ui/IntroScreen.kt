package io.github.ricker72.clipvault.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.ui.theme.LocalAppColors
import io.github.ricker72.clipvault.ui.theme.appTween
import io.github.ricker72.clipvault.ui.theme.isReducedMotionEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Overlay inicial profesional: entrada escalonada (logo → titulo → subtitulo →
 * barra), fondo con resplandores animados, shimmer en el titulo, particulas
 * opcionales y salida global con fadeOut. Respeta la reduccion de animaciones
 * del sistema y se adapta al ancho de pantalla con [BoxWithConstraints].
 */
@Composable
fun IntroScreen(
    onFinished: () -> Unit,
    enableParticles: Boolean = true
) {
    val colors = LocalAppColors.current
    val reduced = isReducedMotionEnabled()
    val scope = rememberCoroutineScope()

    var logoVisible by remember { mutableStateOf(false) }
    var titleVisible by remember { mutableStateOf(false) }
    var subtitleVisible by remember { mutableStateOf(false) }
    var progressVisible by remember { mutableStateOf(false) }
    var showSkip by remember { mutableStateOf(false) }
    var isExiting by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }

    fun finish() {
        if (!finished) {
            finished = true
            onFinished()
        }
    }

    fun skip() {
        if (!finished) {
            isExiting = true
            scope.launch {
                delay(400)
                finish()
            }
        }
    }

    LaunchedEffect(Unit) {
        logoVisible = true                       // +0 ms
        delay(250); titleVisible = true          // +250
        delay(250); subtitleVisible = true       // +500
        delay(150); progressVisible = true       // +650
        delay(150); showSkip = true              // +800
        delay(2000)                              // hasta ~2800
        isExiting = true
        delay(400)
        finish()
    }

    val infinite = rememberInfiniteTransition(label = "intro-bg")
    val glowOffset by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = if (reduced) {
            infiniteRepeatable(
                animation = tween(1, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            )
        } else {
            infiniteRepeatable(
                animation = tween(8000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            )
        },
        label = "glow-offset"
    )
    val shimmerOffset by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = if (reduced) {
            infiniteRepeatable(
                animation = tween(1, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            )
        } else {
            infiniteRepeatable(
                animation = tween(3000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            )
        },
        label = "shimmer-offset"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer(alpha = if (isExiting) 0f else 1f)
            .background(
                Brush.verticalGradient(listOf(colors.background, colors.surface))
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val compact = maxWidth < 360.dp
        val logoSize = when {
            compact -> 100.dp
            maxWidth < 600.dp -> 140.dp
            else -> 180.dp
        }

        // Resplandores animados de fondo (identidad sin jank).
        Box(
            modifier = Modifier
                .offset(x = (-80).dp + (glowOffset * 40).dp, y = 80.dp)
                .size(320.dp)
                .background(
                    Brush.radialGradient(
                        listOf(colors.primary.copy(alpha = 0.28f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 100.dp - (glowOffset * 60).dp, y = 120.dp)
                .size(300.dp)
                .background(
                    Brush.radialGradient(
                        listOf(colors.accent.copy(alpha = 0.18f), Color.Transparent)
                    )
                )
        )

        // Particulas flotantes opcionales; se omiten con reduce motion.
        if (enableParticles && !reduced) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                repeat(15) { i ->
                    val x = (size.width * (i / 15f) + glowOffset * 50f) % size.width
                    val y = (size.height * (i % 5) / 5f + glowOffset * 30f) % size.height
                    drawCircle(
                        color = colors.accent.copy(alpha = 0.15f),
                        radius = 3f,
                        center = Offset(x, y)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showSkip,
            enter = fadeIn(animationSpec = appTween(400)),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            TextButton(
                onClick = { skip() },
                modifier = Modifier
                    .padding(16.dp)
                    .semantics { contentDescription = "Omitir la presentación" }
            ) {
                Text(
                    text = "Omitir",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(
                visible = logoVisible,
                enter = fadeIn(animationSpec = appTween(600)) +
                    scaleIn(initialScale = 0.8f, animationSpec = appTween(600))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AppLogo(
                        size = logoSize,
                        contentDescription = "Logo de ClipVault"
                    )
                    Spacer(modifier = Modifier.height(28.dp))
                }
            }

            AnimatedVisibility(
                visible = titleVisible,
                enter = fadeIn(animationSpec = appTween(500)) +
                    slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = appTween(500)
                    )
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.Bold,
                            shadow = Shadow(Color.Black.copy(alpha = 0.3f), blurRadius = 8f),
                            brush = if (reduced) {
                                null
                            } else {
                                Brush.linearGradient(
                                    colors = listOf(colors.textPrimary, colors.accent, colors.textPrimary),
                                    start = Offset(shimmerOffset * 300f, 0f),
                                    end = Offset(shimmerOffset * 300f + 300f, 0f)
                                )
                            }
                        ),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            AnimatedVisibility(
                visible = subtitleVisible,
                enter = fadeIn(animationSpec = appTween(500)) +
                    slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = appTween(500)
                    )
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Videos · Imágenes · MP3",
                        color = colors.accent,
                        style = MaterialTheme.typography.titleMedium.copy(
                            letterSpacing = 1.5.sp,
                            fontWeight = FontWeight.Medium,
                            shadow = Shadow(Color.Black.copy(alpha = 0.4f), blurRadius = 6f)
                        ),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            AnimatedVisibility(
                visible = subtitleVisible,
                enter = fadeIn(animationSpec = appTween(500))
            ) {
                Text(
                    text = "Sin marca de agua. Rápido y gratis.",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        shadow = Shadow(Color.Black.copy(alpha = 0.3f), blurRadius = 4f)
                    ),
                    textAlign = TextAlign.Center
                )
            }
        }

        AnimatedVisibility(
            visible = progressVisible,
            enter = fadeIn(animationSpec = appTween(400)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(
                        Brush.horizontalGradient(listOf(colors.primary, colors.accent))
                    )
            )
        }
    }
}
