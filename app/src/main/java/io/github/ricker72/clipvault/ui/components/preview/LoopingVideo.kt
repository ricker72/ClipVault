package io.github.ricker72.clipvault.ui.components.preview

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.ricker72.clipvault.data.mediaRequestHeaders

/**
 * Reproduce un video en bucle. Cuando [muted] es falso lleva audio activado.
 *
 * Pausa al pasar a segundo plano y reanuda al volver, para no mantener el
 * decodificador activo cuando la pantalla ya no es visible. Al salir de la
 * composicion libera el reproductor por completo.
 */
@Composable
internal fun LoopingVideo(
    videoUrl: String,
    muted: Boolean = false,
    modifier: Modifier = Modifier,
    onError: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnError = rememberUpdatedState(onError)
    val latestMuted = rememberUpdatedState(muted)
    val playback = remember { VideoPlaybackState() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (playbackActionFor(event)) {
                PlaybackAction.PAUSE -> playback.pause()
                PlaybackAction.RESUME -> playback.resume()
                PlaybackAction.NONE -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            playback.release()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            VideoView(context).apply {
                setOnPreparedListener { player ->
                    player.isLooping = true
                    player.setVolume(previewVolume(latestMuted.value), previewVolume(latestMuted.value))
                    playback.player = player
                    playback.prepared = true
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                        player.start()
                    }
                }
                setOnErrorListener { _, _, _ ->
                    playback.prepared = false
                    playback.player = null
                    latestOnError.value()
                    true
                }
            }
        },
        update = { view ->
            playback.view = view
            if (view.tag != videoUrl) {
                view.tag = videoUrl
                playback.prepared = false
                playback.player = null
                // Los CDN de TikTok pueden responder 204 si la petición no lleva
                // User-Agent/Referer; los enviamos para que el preview se reproduzca.
                view.setVideoURI(Uri.parse(videoUrl), mediaRequestHeaders(videoUrl))
            }
            // Aplica el silencio cuando cambia (el player ya puede estar preparado).
            val player = playback.player
            if (player != null && playback.prepared) {
                player.setVolume(previewVolume(latestMuted.value), previewVolume(latestMuted.value))
            }
        }
    )
}

/** Volumen del preview: 0 si esta silenciado, 1 si lleva sonido. */
internal fun previewVolume(muted: Boolean): Float = if (muted) 0f else 1f

internal enum class PlaybackAction { NONE, PAUSE, RESUME }

/** Decision pura al cambiar el ciclo de vida; probada en JVM. */
internal fun playbackActionFor(event: Lifecycle.Event): PlaybackAction = when (event) {
    Lifecycle.Event.ON_STOP -> PlaybackAction.PAUSE
    Lifecycle.Event.ON_START -> PlaybackAction.RESUME
    else -> PlaybackAction.NONE
}

/** Estado mutable del reproductor, fuera de Compose para no recomponer al pausar. */
private class VideoPlaybackState {
    var view: VideoView? = null
    var player: MediaPlayer? = null
    var prepared: Boolean = false

    fun pause() {
        view?.pause()
    }

    fun resume() {
        if (prepared) view?.start()
    }

    fun release() {
        prepared = false
        player = null
        view?.stopPlayback()
        view = null
    }
}
