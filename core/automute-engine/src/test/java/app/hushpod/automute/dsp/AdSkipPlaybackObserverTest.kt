package app.hushpod.automute.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdSkipPlaybackObserverTest {
    @Test
    fun defaultSkipsAdsAndPromosAtTheCutoffButLeavesIntrosAndOutrosAlone() {
        val observer = AdSkipPlaybackObserver()
        for (category in listOf("sponsor_ad", "membership_pitch", "house_promo")) {
            val atCutoff = AdWindow(1000, 9000, 0.65f, adClass = category)
            assertTrue(observer.willAutoSkip(atCutoff))
            assertFalse(observer.willAutoSkip(atCutoff.copy(confidence = 0.649f)))
        }
        assertFalse(observer.willAutoSkip(AdWindow(1000, 9000, 0.99f, adClass = "boilerplate")))
    }

    @Test
    fun changingConfidenceAndCategoriesReusesDetectedBreaksAndRespectsUndo() {
        val pitch = AdWindow(908_610, 954_670, 0.759f, adClass = "membership_pitch")
        val promo = AdWindow(1_583_020, 1_619_032, 0.994f, isHighConfidence = false, adClass = "house_promo")
        val observer = AdSkipPlaybackObserver()
        observer.setEpisodeAds(listOf(pitch, promo), AdPolicyMode.AUTO_SKIP)
        assertEquals(listOf(pitch.startMs, promo.startMs), observer.getActiveAutoSkipRanges().map { it.startMs })

        observer.autoSkipScope = AdAutoSkipScope.HIGH_CONFIDENCE_ONLY
        assertFalse(observer.willAutoSkip(pitch))
        assertTrue(observer.willAutoSkip(promo))
        observer.autoSkipScope = AdAutoSkipScope.MODERATE_AND_HIGH
        assertTrue(observer.willAutoSkip(pitch))

        observer.bypassAd(pitch.startMs)
        observer.autoSkipScope = AdAutoSkipScope.ALL_DETECTED
        assertFalse(observer.willAutoSkip(pitch))
        observer.autoSkipClasses = setOf("sponsor_ad")
        assertFalse(observer.willAutoSkip(promo))
    }
}
