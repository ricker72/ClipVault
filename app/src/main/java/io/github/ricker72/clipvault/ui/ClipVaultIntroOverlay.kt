package io.github.ricker72.clipvault.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.ui.theme.appTween
import io.github.ricker72.clipvault.ui.theme.isReducedMotionEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Overlay de bienvenida "Boveda" de ClipVault: logo con pestillos y play,
 * dos anillos orbitales animados (punteado + discontinuo), tres tarjetas
 * glassmorphism (Video, Musica, Imagenes) que entran con spring y flotan,
 * titulo con gradiente y tres pilulas. Cierra solo con fadeOut+scaleOut
 * tras 3.5 s o al pulsar "Omitir". Respeta reduce motion y permite uso
 * como overlay flotante (isTransparentOverlay=true elimina el fondo).
 */
@Composable
fun ClipVaultIntroOverlay(
    onFinished: () -> Unit,
    isTransparentOverlay: Boolean = false
) {
    val reduced = isReducedMotionEnabled()
    val scope = rememberCoroutineScope()

    var contentVisible by remember { mutableStateOf(false) }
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
        contentVisible = true                 // +0 ms
        delay(800); showSkip = true           // +800
        delay(2700)                           // hasta ~3500
        isExiting = true
        delay(400)
        finish()
    }

    val infinite = rememberInfiniteTransition(label = "vault-bg")
    val ringRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = if (reduced) {
            infiniteRepeatable(animation = tween(1), repeatMode = RepeatMode.Restart)
        } else {
            infiniteRepeatable(
                animation = tween(26000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            )
        },
        label = "ring-rotation"
    )
    val ringRotationReverse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -360f,
        animationSpec = if (reduced) {
            infiniteRepeatable(animation = tween(1), repeatMode = RepeatMode.Restart)
        } else {
            infiniteRepeatable(
                animation = tween(20000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            )
        },
        label = "ring-rotation-reverse"
    )
    val shimmerOffset by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = if (reduced) {
            infiniteRepeatable(animation = tween(1), repeatMode = RepeatMode.Restart)
        } else {
            infiniteRepeatable(
                animation = tween(2500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            )
        },
        label = "vault-shimmer"
    )
    val floatOffset by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = if (reduced) {
            infiniteRepeatable(animation = tween(1), repeatMode = RepeatMode.Reverse)
        } else {
            infiniteRepeatable(
                animation = tween(2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            )
        },
        label = "card-float"
    )

    val vaultIndigo = Color(0xFF6366F1)
    val vaultCyan = Color(0xFF06B6D4)
    val vaultPink = Color(0xFFEC4899)
    val cardBg = Color(0xFF0F172A)
    val vaultDeep = Color(0xFF07090F)
    val logoBg = Color(0xFF020617)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer(alpha = if (isExiting) 0f else 1f)
            .graphicsLayer(scaleX = if (isExiting) 0.94f else 1f, scaleY = if (isExiting) 0.94f else 1f)
            .then(
                if (isTransparentOverlay) {
                    Modifier
                } else {
                    Modifier
                        .background(vaultDeep)
                        .drawBehind {
                            // Cuadricula sutil cada 48.dp
                            val step = 48.dp.toPx()
                            var x = 0f
                            while (x <= size.width) {
                                drawLine(
                                    color = Color.White.copy(alpha = 0.03f),
                                    start = Offset(x, 0f),
                                    end = Offset(x, size.height),
                                    strokeWidth = 1f
                                )
                                x += step
                            }
                            var y = 0f
                            while (y <= size.height) {
                                drawLine(
                                    color = Color.White.copy(alpha = 0.03f),
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1f
                                )
                                y += step
                            }
                            // Halo radial central indigo -> cian -> rosa
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        vaultIndigo.copy(alpha = 0.22f),
                                        vaultCyan.copy(alpha = 0.12f),
                                        vaultPink.copy(alpha = 0.06f),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = size.minDimension * 0.9f
                                ),
                                radius = size.minDimension * 0.9f,
                                center = center
                            )
                        }
                }
            )
    ) {
        // Anillos orbitales detras del logo
        Canvas(modifier = Modifier
            .align(Alignment.Center)
            .size(280.dp)
            .offset(y = (-40).dp)
        ) {
            val ringOuter = size.minDimension * 0.5f
            val ringInner = size.minDimension * 0.36f
            val center = Offset(size.width / 2f, size.height / 2f)
            val gradient = Brush.sweepGradient(
                listOf(vaultIndigo, vaultCyan, vaultPink)
            )
            val gradientFaded = Brush.sweepGradient(
                listOf(
                    vaultIndigo.copy(alpha = 0.5f),
                    vaultCyan.copy(alpha = 0.5f),
                    vaultPink.copy(alpha = 0.5f)
                )
            )

            // Anillo exterior punteado, horario
            drawCircle(
                brush = gradientFaded,
                radius = ringOuter,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 14f))
                )
            )
            // Anillo interior discontinuo, antihorario
            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(
                        vaultCyan.copy(alpha = 0.35f),
                        vaultPink.copy(alpha = 0.35f),
                        vaultIndigo.copy(alpha = 0.35f)
                    )
                ),
                radius = ringInner,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 1.5f.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            )
        }
        Canvas(modifier = Modifier
            .align(Alignment.Center)
            .size(280.dp)
            .offset(y = (-40).dp)
            .graphicsLayer(rotationZ = ringRotation)
        ) {
            val r = size.minDimension * 0.5f
            drawCircle(
                color = vaultIndigo.copy(alpha = 0.5f),
                radius = r,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 14f))
                )
            )
        }
        Canvas(modifier = Modifier
            .align(Alignment.Center)
            .size(280.dp)
            .offset(y = (-40).dp)
            .graphicsLayer(rotationZ = ringRotationReverse)
        ) {
            val r = size.minDimension * 0.36f
            drawCircle(
                color = vaultCyan.copy(alpha = 0.35f),
                radius = r,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 1.5f.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            )
        }

        // Logo Vault
        AnimatedVisibility(
            visible = contentVisible,
            enter = fadeIn(animationSpec = appTween(700)) + scaleIn(
                initialScale = 0.8f,
                animationSpec = tween(700, easing = FastOutSlowInEasing)
            ),
            modifier = Modifier.align(Alignment.Center)
        ) {
            VaultLogo(
                shimmerOffset = shimmerOffset,
                onShimmerEnabled = !reduced,
                contentDescription = stringResource(R.string.intro_logo_cd)
            )
        }

        // Tarjetas glassmorphism
        if (!reduced) {
            FloatingCard(
                text = stringResource(R.string.intro_video),
                badge = "4K",
                subtitle = stringResource(R.string.intro_video_formats),
                icon = Icons.Rounded.Videocam,
                accentStart = Color(0xFF6366F1),
                accentEnd = Color(0xFF8B5CF6),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 20.dp, top = 96.dp)
                    .offset(y = (floatOffset * 6).dp),
                visible = contentVisible
            )
            FloatingCard(
                text = stringResource(R.string.intro_music),
                subtitle = stringResource(R.string.intro_music_formats),
                icon = Icons.Rounded.MusicNote,
                accentStart = Color(0xFF06B6D4),
                accentEnd = Color(0xFF14B8A6),
                equalizer = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 20.dp, top = 96.dp)
                    .offset(y = (-floatOffset * 6).dp),
                visible = contentVisible
            )
            FloatingCard(
                text = stringResource(R.string.intro_images),
                badge = "RAW",
                subtitle = stringResource(R.string.intro_images_formats),
                icon = Icons.Rounded.Image,
                accentStart = Color(0xFFEC4899),
                accentEnd = Color(0xFFF97316),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 120.dp)
                    .offset(y = (floatOffset * 6).dp),
                visible = contentVisible
            )
        }

        // Titulo y subtitulo
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .offset(y = 150.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val title = remember {
                buildAnnotatedString {
                    append("Clip")
                    withStyle(
                        SpanStyle(
                            brush = Brush.horizontalGradient(
                                listOf(Color(0xFF6366F1), Color(0xFF06B6D4), Color(0xFFEC4899))
                            )
                        )
                    ) {
                        append("Vault")
                    }
                }
            }
            AnimatedVisibility(
                visible = contentVisible,
                enter = fadeIn(animationSpec = appTween(600)) +
                    slideInVertically(initialOffsetY = { it / 2 }, animationSpec = appTween(600))
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            AnimatedVisibility(
                visible = contentVisible,
                enter = fadeIn(animationSpec = appTween(600))
            ) {
                Text(
                    text = stringResource(R.string.intro_tagline),
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp)
                )
            }
        }

        // Pilulas inferiores
        AnimatedVisibility(
            visible = contentVisible,
            enter = fadeIn(animationSpec = appTween(600)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 56.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Pill(icon = Icons.Rounded.Videocam, label = stringResource(R.string.intro_pill_videos))
                Pill(icon = Icons.Rounded.MusicNote, label = stringResource(R.string.intro_pill_audio))
                Pill(icon = Icons.Rounded.Image, label = stringResource(R.string.intro_pill_gallery))
            }
        }

        // Boton Omitir
        AnimatedVisibility(
            visible = showSkip,
            enter = fadeIn(animationSpec = appTween(400)),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            val skipDescription = stringResource(R.string.intro_skip_cd)
            TextButton(
                onClick = { skip() },
                modifier = Modifier
                    .padding(16.dp)
                    .semantics { contentDescription = skipDescription }
            ) {
                Text(
                    text = stringResource(R.string.intro_skip),
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun VaultLogo(
    shimmerOffset: Float,
    onShimmerEnabled: Boolean,
    contentDescription: String?
) {
    val borderGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF818CF8), Color(0xFF22D3EE), Color(0xFFF472B6))
    )
    Box(
        modifier = Modifier
            .size(96.dp)
            .clip(RoundedCornerShape(32.dp))
            .border(2.dp, borderGradient, RoundedCornerShape(32.dp))
            .background(Color(0xFF020617)),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = contentDescription,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(40.dp)
            )
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        if (onShimmerEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val width = size.width * 0.4f
                        val x = (shimmerOffset * 2f - 1f) * size.width
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.18f),
                                    Color.Transparent
                                ),
                                start = Offset(x, 0f),
                                end = Offset(x + width, size.height)
                            )
                        )
                    }
            )
        }
    }
}

@Composable
private fun FloatingCard(
    text: String,
    subtitle: String,
    icon: ImageVector,
    accentStart: Color,
    accentEnd: Color,
    modifier: Modifier = Modifier,
    badge: String? = null,
    equalizer: Boolean = false,
    visible: Boolean
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = appTween(500)) + scaleIn(
            initialScale = 0.6f,
            animationSpec = tween(600, easing = FastOutSlowInEasing)
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0F172A).copy(alpha = 0.78f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(accentStart, accentEnd))),
                contentAlignment = Alignment.Center
            ) {
                if (equalizer) {
                    EqualizerBars()
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = text,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    if (badge != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = badge,
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accentStart.copy(alpha = 0.35f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun EqualizerBars() {
    val infinite = rememberInfiniteTransition(label = "eq")
    @Composable
    fun bar(initial: Float, target: Float, duration: Int) = infinite.animateFloat(
        initialValue = initial,
        targetValue = target,
        animationSpec = infiniteRepeatable(
            animation = tween(duration, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq-$duration"
    )
    val heights = listOf(
        bar(0.4f, 1f, 480),
        bar(1f, 0.5f, 420),
        bar(0.6f, 1f, 520),
        bar(1f, 0.6f, 460)
    )
    Row(
        modifier = Modifier.size(20.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        heights.forEach { h ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((8 * h.value).dp)
                    .background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
private fun Pill(icon: ImageVector, label: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(999.dp))
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFFA5B4FC),
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.85f),
            style = MaterialTheme.typography.labelMedium
        )
    }
}
