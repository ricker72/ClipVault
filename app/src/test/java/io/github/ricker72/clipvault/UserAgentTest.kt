package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.MOBILE_AGENT
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.platformUserAgent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UserAgentTest {

    private val deviceAgent =
        "Mozilla/5.0 (Linux; Android 13; 2207117BPG) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Version/4.0 Chrome/157.0.0.0 Mobile Safari/537.36"

    @Test
    fun tiktokMantieneElAgenteFijo() {
        assertEquals(MOBILE_AGENT, platformUserAgent(Platform.TIKTOK, deviceAgent))
    }

    @Test
    fun youtubeYFacebookUsanElAgenteDelDispositivo() {
        assertEquals(deviceAgent, platformUserAgent(Platform.YOUTUBE, deviceAgent))
        assertEquals(deviceAgent, platformUserAgent(Platform.FACEBOOK, deviceAgent))
    }

    @Test
    fun unAgenteInvalidoCaeAlRespaldo() {
        assertEquals(MOBILE_AGENT, platformUserAgent(Platform.FACEBOOK, ""))
        assertEquals(MOBILE_AGENT, platformUserAgent(Platform.YOUTUBE, "Mozilla/5.0 sin Chrome"))
    }

    @Test
    fun elAgenteDelDispositivoSeSanea() {
        val withControl = deviceAgent.replace("157.0", "157\u0007.0")

        assertTrue(platformUserAgent(Platform.FACEBOOK, withControl).none { it == '\u0007' })
    }
}
