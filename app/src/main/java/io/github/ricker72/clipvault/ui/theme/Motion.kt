package io.github.ricker72.clipvault.ui.theme

import android.animation.ValueAnimator
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle

/**
 * Respeta la preferencia del sistema de reducir animaciones.
 * Se reevalua al volver a primer plano para reaccionar a cambios en Ajustes.
 */
@Composable
internal fun isReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var reduced by remember { mutableStateOf(false) }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            reduced = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    !ValueAnimator.areAnimatorsEnabled()
                } else {
                    Settings.Global.getFloat(
                        context.contentResolver,
                        Settings.Global.ANIMATOR_DURATION_SCALE,
                        1f
                    ) == 0f
                }
            }.getOrDefault(false)
        }
    }
    return reduced
}

/** Duracion de animacion que colapsa a `snap()` cuando el usuario pide menos movimiento. */
@Composable
internal fun <T> appTween(durationMillis: Int = 220): FiniteAnimationSpec<T> =
    if (isReducedMotionEnabled()) snap() else tween(durationMillis)
