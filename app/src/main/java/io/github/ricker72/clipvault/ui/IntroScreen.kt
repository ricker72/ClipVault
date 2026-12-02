package io.github.ricker72.clipvault.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.ui.theme.LocalAppColors
import io.github.ricker72.clipvault.ui.theme.appTween
import kotlinx.coroutines.delay

@Composable
fun IntroScreen(onFinished: () -> Unit) {
    val colors = LocalAppColors.current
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

    val logoScale by animateFloatAsState(
        targetValue = if (started) 1f else 0.6f,
        animationSpec = appTween(600),
        label = "logo-scale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = appTween(500),
        label = "logo-alpha"
    )
    val textOffset by animateDpAsState(
        targetValue = if (started) 0.dp else 24.dp,
        animationSpec = appTween(600),
        label = "text-offset"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = appTween(600),
        label = "text-alpha"
    )
    val progress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = appTween(2800),
        label = "intro-progress"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(colors.background, colors.surface))
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Dos resplandores estaticos: identidad sin animacion infinita.
        Box(
            modifier = Modifier
                .offset(x = (-80).dp, y = 80.dp)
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
                .offset(x = 100.dp, y = 120.dp)
                .size(300.dp)
                .background(
                    Brush.radialGradient(
                        listOf(colors.accent.copy(alpha = 0.18f), Color.Transparent)
                    )
                )
        )

        TextButton(
            onClick = { finish() },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
        ) {
            Text(
                text = "Omitir",
                color = colors.textSecondary,
                style = MaterialTheme.typography.labelLarge
            )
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
                    .graphicsLayer(scaleX = logoScale, scaleY = logoScale),
                contentAlignment = Alignment.Center
            ) {
                AppLogo(size = 140.dp)
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = stringResource(R.string.app_name),
                color = colors.textPrimary,
                style = MaterialTheme.typography.displaySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .offset { IntOffset(0, textOffset.roundToPx()) }
                    .alpha(textAlpha)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Videos · Imágenes · MP3",
                color = colors.accent,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .offset { IntOffset(0, textOffset.roundToPx()) }
                    .alpha(textAlpha)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Sin marca de agua. Rápido y gratis.",
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(textAlpha)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(progress)
                .height(3.dp)
                .background(
                    Brush.horizontalGradient(listOf(colors.primary, colors.accent))
                )
        )
    }
}
