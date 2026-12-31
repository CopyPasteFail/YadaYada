package app.hushpod.automute.desktop

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingTest {
    @Test
    fun pairingRequiresAnHttpsOriginTokenAndCertificatePin() {
        val pin = "2B".repeat(32)
        val url = "https://192.168.1.50:8765"
        assertTrue(DesktopWorkerClient.validPairing(url, "test", pin))
        assertTrue(DesktopWorkerClient.validPairing(url, "test", pin.chunked(2).joinToString(":")))
        assertFalse(DesktopWorkerClient.validPairing(url, "", pin))
        assertFalse(DesktopWorkerClient.validPairing(url, "test", "xyz"))
        for (invalid in listOf("http://pc", "https://test@pc", "$url/api", "$url?x", "$url#x")) {
            assertFalse(DesktopWorkerClient.validPairing(invalid, "test", pin))
        }
    }
}
