package app.hushpod.automute.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdSkipPlaybackObserverTest {
    @Test
    fun changingConfidenceAndCategoriesReusesDetectedBreaksAndRespectsUndo() {
        val pitch = AdWindow(908_610, 954_670, 0.759f, adClass = "membership_pitch")
        val promo = AdWindow(1_583_020, 1_619_032, 0.994f, isHighConfidence = false, adClass = "house_promo")
        val observer = AdSkipPlaybackObserver()
        observer.setEpisodeAds(listOf(pitch, promo), AdPolicyMode.AUTO_SKIP)
        assertTrue(observer.getActiveAutoSkipRanges().isEmpty())

        observer.autoSkipClasses = setOf("house_promo", "membership_pitch")
        assertFalse(observer.willAutoSkip(pitch))
        assertTrue(observer.willAutoSkip(promo))
        observer.autoSkipScope = AdAutoSkipScope.MODERATE_AND_HIGH
        assertEquals(listOf(pitch.startMs, promo.startMs), observer.getActiveAutoSkipRanges().map { it.startMs })

        observer.bypassAd(pitch.startMs)
        observer.autoSkipScope = AdAutoSkipScope.ALL_DETECTED
        assertFalse(observer.willAutoSkip(pitch))
        observer.autoSkipClasses = setOf("sponsor_ad")
        assertFalse(observer.willAutoSkip(promo))
    }
}
