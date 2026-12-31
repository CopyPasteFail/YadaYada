package app.hushpod.background.work

import app.hushpod.automute.dsp.AdPolicyMode
import app.hushpod.automute.engine.DownloadAnalysisMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadPolicyTest {
    @Test
    fun disabledShowsAndExplicitSkipsNeverQueueJobs() {
        DownloadAnalysisMethod.entries.forEach { method ->
            assertEquals(
                DownloadAnalysisMethod.SKIP_ANALYSIS,
                downloadAnalysisMethod(method, true, AdPolicyMode.AUTO_SKIP, true, false),
            )
            assertEquals(
                DownloadAnalysisMethod.SKIP_ANALYSIS,
                downloadAnalysisMethod(method, false, AdPolicyMode.OFF, false, false),
            )
        }
        assertEquals(
            DownloadAnalysisMethod.SKIP_ANALYSIS,
            downloadAnalysisMethod(DownloadAnalysisMethod.SKIP_ANALYSIS, false, AdPolicyMode.AUTO_SKIP, false, true),
        )
    }

    @Test
    fun markOnlyStillAnalyzesButPrivateShowsStayLocal() {
        assertEquals(
            DownloadAnalysisMethod.AUTO,
            downloadAnalysisMethod(DownloadAnalysisMethod.AUTO, false, AdPolicyMode.MARK_ONLY, false, false),
        )
        assertEquals(
            DownloadAnalysisMethod.ON_DEVICE,
            downloadAnalysisMethod(DownloadAnalysisMethod.DESKTOP, false, AdPolicyMode.MARK_ONLY, false, true),
        )
    }

    @Test
    fun workerRejectsPrivateOrPlaintextMediaLinks() {
        assertTrue(canSendMediaLinks("https://example.org/public.mp3", ""))
        assertFalse(canSendMediaLinks("https://example.org/public.mp3", "https://example.org/t?token=test"))
        assertFalse(canSendMediaLinks("http://example.org/feed"))
    }
}
