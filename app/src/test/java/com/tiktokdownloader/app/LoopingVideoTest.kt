package com.tiktokdownloader.app

import androidx.lifecycle.Lifecycle
import com.tiktokdownloader.app.ui.components.preview.PlaybackAction
import com.tiktokdownloader.app.ui.components.preview.playbackActionFor
import org.junit.Assert.assertEquals
import org.junit.Test

/** El video de vista previa solo reacciona a los dos eventos de visibilidad. */
class LoopingVideoTest {

    @Test
    fun pausaAlPasarASegundoPlanoYReanudaAlVolver() {
        assertEquals(PlaybackAction.PAUSE, playbackActionFor(Lifecycle.Event.ON_STOP))
        assertEquals(PlaybackAction.RESUME, playbackActionFor(Lifecycle.Event.ON_START))
    }

    @Test
    fun ignoraElRestoDelCicloDeVida() {
        listOf(
            Lifecycle.Event.ON_CREATE,
            Lifecycle.Event.ON_RESUME,
            Lifecycle.Event.ON_PAUSE,
            Lifecycle.Event.ON_DESTROY,
            Lifecycle.Event.ON_ANY
        ).forEach { event ->
            assertEquals("$event no debe alterar la reproduccion", PlaybackAction.NONE, playbackActionFor(event))
        }
    }
}
