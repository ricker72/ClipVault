package io.github.ricker72.clipvault.data.storage

import org.junit.Test

class PrivateDownloadCoordinatorTest {
    @Test(expected = IllegalArgumentException::class)
    fun `private coordinator rejects non HTTPS`() {
        PrivateDownloadCoordinator.requireHttpsUrl("http://example.com")
    }
}
