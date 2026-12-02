package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.SERVICE_BASE_URL
import io.github.ricker72.clipvault.data.SERVICE_RESOLVE_URL
import io.github.ricker72.clipvault.data.decodeObfuscated
import io.github.ricker72.clipvault.data.serviceOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SsstikUrlTest {

    @Test
    fun decodificaBase64SinDependenciasDeAndroid() {
        assertEquals("abc", decodeObfuscated("YWJj"))
    }

    @Test
    fun lasUrlsSeConstruyenDesdeUnUnicoOrigenOfuscado() {
        assertTrue(SERVICE_BASE_URL.startsWith("https://"))
        assertTrue(SERVICE_BASE_URL.endsWith("/"))
        assertEquals("${SERVICE_BASE_URL}abc?url=dl", SERVICE_RESOLVE_URL)
        assertEquals(SERVICE_BASE_URL, serviceOrigin() + "/")
    }
}
