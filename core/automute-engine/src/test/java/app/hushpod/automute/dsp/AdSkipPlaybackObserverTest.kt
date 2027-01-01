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

        observer.autoSkipScope = AdAutoSkipScope.MIN_80
        assertFalse(observer.willAutoSkip(pitch))
        assertTrue(observer.willAutoSkip(promo))
        observer.autoSkipScope = AdAutoSkipScope.MIN_65
        assertTrue(observer.willAutoSkip(pitch))

        observer.bypassAd(pitch.startMs)
        observer.autoSkipScope = AdAutoSkipScope.MIN_25
        assertFalse(observer.willAutoSkip(pitch))
        observer.autoSkipClasses = setOf("sponsor_ad")
        assertFalse(observer.willAutoSkip(promo))
    }

    @Test
    fun legacyAndCurrentPreferencesResolveToSliderStops() {
        assertEquals(AdAutoSkipScope.MIN_25, AdAutoSkipScope.fromStored("ALL_DETECTED"))
        assertEquals(AdAutoSkipScope.MIN_65, AdAutoSkipScope.fromStored("MODERATE_AND_HIGH"))
        assertEquals(AdAutoSkipScope.MIN_80, AdAutoSkipScope.fromStored("HIGH_CONFIDENCE_ONLY"))
        assertEquals(AdAutoSkipScope.MIN_65, AdAutoSkipScope.fromStored("unknown"))
        assertEquals(AdAutoSkipScope.MIN_65, AdAutoSkipScope.fromStored(null))
        for (stop in AdAutoSkipScope.entries) assertEquals(stop, AdAutoSkipScope.fromStored(stop.name))
    }

    @Test
    fun everyStopChecksTheNumericScoreEvenIfTheOldHighConfidenceFlagIsSet() {
        val observer = AdSkipPlaybackObserver()
        assertEquals(listOf(25, 50, 65, 80, 90), AdAutoSkipScope.entries.map { it.percent })
        for (stop in AdAutoSkipScope.entries) {
            observer.autoSkipScope = stop
            val threshold = stop.percent / 100f
            assertTrue(observer.willAutoSkip(AdWindow(0, 5000, threshold, isHighConfidence = false)))
            assertFalse(observer.willAutoSkip(AdWindow(0, 5000, threshold - 0.001f, isHighConfidence = true)))
            assertFalse(observer.willAutoSkip(AdWindow(0, 5000, 1f, adClass = "boilerplate")))
        }
    }
}
