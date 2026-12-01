package com.tiktokdownloader.app

import android.app.DownloadManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tiktokdownloader.app.data.DownloadFormat
import com.tiktokdownloader.app.data.DownloadOutcome
import com.tiktokdownloader.app.data.DownloadPreview
import com.tiktokdownloader.app.data.DownloadRecord
import com.tiktokdownloader.app.data.DownloadSnapshot
import com.tiktokdownloader.app.data.DownloadSource
import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.ui.downloads.DownloadItemState
import com.tiktokdownloader.app.ui.downloads.DownloadsContent
import com.tiktokdownloader.app.ui.theme.TikTokDownloaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DownloadsContentTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun elEstadoVacioInvitaAVolverAlInicio() {
        var wentHome = false
        setContent(
            records = emptyList(),
            states = emptyMap(),
            onGoHome = { wentHome = true }
        )

        composeRule.onNodeWithTag("downloads_empty").assertIsDisplayed()
        composeRule.onNodeWithText("Aún no hay descargas").assertIsDisplayed()
        composeRule.onNodeWithText("Ir a Inicio").performClick()

        composeRule.runOnIdle { assertTrue(wentHome) }
    }

    @Test
    fun unaDescargaActivaMuestraProgresoYCancelar() {
        val record = record("activa")
        var cancelled: DownloadRecord? = null
        setContent(
            records = listOf(record),
            states = mapOf(
                record.id to DownloadItemState(
                    snapshot = DownloadSnapshot(
                        status = DownloadManager.STATUS_RUNNING,
                        progress = 45,
                        bytes = 45L,
                        total = 100L
                    ),
                    outcome = DownloadOutcome.PENDING
                )
            ),
            onCancel = { cancelled = it }
        )

        composeRule.onNodeWithText("En curso").assertIsDisplayed()
        composeRule.onNodeWithText("45%").assertIsDisplayed()
        composeRule.onNodeWithTag("download_cancel").performClick()

        composeRule.runOnIdle { assertEquals(record.id, cancelled?.id) }
    }

    @Test
    fun unaDescargaTerminadaApareceEnElHistorialYPuedeQuitarse() {
        val record = record("terminada").copy(
            lastSnapshot = DownloadSnapshot(
                status = DownloadManager.STATUS_SUCCESSFUL,
                progress = 100,
                fileName = "video.mp4"
            )
        )
        var removed: DownloadRecord? = null
        setContent(
            records = listOf(record),
            states = emptyMap(),
            onRemove = { removed = it }
        )

        composeRule.onNodeWithText("Recientes").assertIsDisplayed()
        composeRule.onNodeWithText("Completado").assertIsDisplayed()
        composeRule.onNodeWithTag("download_remove").performClick()

        composeRule.runOnIdle { assertEquals(record.id, removed?.id) }
    }

    @Test
    fun borrarHistorialPasaSoloLosIdsTerminados() {
        val done = record("lista").copy(
            lastSnapshot = DownloadSnapshot(
                status = DownloadManager.STATUS_SUCCESSFUL,
                progress = 100
            )
        )
        val failed = record("fallida", createdAt = 2L).copy(
            lastSnapshot = DownloadSnapshot(status = DownloadManager.STATUS_FAILED)
        )
        var cleared: List<String> = emptyList()
        setContent(
            records = listOf(done, failed),
            states = emptyMap(),
            onClearHistory = { cleared = it }
        )

        composeRule.onNodeWithTag("downloads_clear_history").performClick()

        composeRule.runOnIdle {
            assertEquals(setOf(done.id, failed.id), cleared.toSet())
        }
    }

    private fun setContent(
        records: List<DownloadRecord>,
        states: Map<String, DownloadItemState>,
        onGoHome: () -> Unit = {},
        onCancel: (DownloadRecord) -> Unit = {},
        onRemove: (DownloadRecord) -> Unit = {},
        onClearHistory: (List<String>) -> Unit = {}
    ) {
        composeRule.setContent {
            TikTokDownloaderTheme {
                DownloadsContent(
                    records = records,
                    states = states,
                    onOpen = { _, _ -> },
                    onCancel = onCancel,
                    onRemove = onRemove,
                    onClearHistory = onClearHistory,
                    onGoHome = onGoHome
                )
            }
        }
    }

    private fun record(id: String, createdAt: Long = 1L) = DownloadRecord(
        id = id,
        source = DownloadSource.System(listOf(1L)),
        platform = Platform.TIKTOK,
        label = "Descarga $id",
        preview = DownloadPreview(format = DownloadFormat.VIDEO),
        createdAt = createdAt
    )
}
