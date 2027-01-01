package app.hushpod.ui.route.oobe

import app.hushpod.automute.dsp.AdPolicyMode
import app.hushpod.automute.dsp.MuteActionMode
import app.hushpod.automute.matcher.FilterSettings
import app.hushpod.automute.matcher.ProfanityLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OobeFilterPresetsTest {

    @Test
    fun `a fresh install skips ads without filtering words`() {
        val fresh = OobeFilterConfig()
        assertEquals(AdPolicyMode.AUTO_SKIP, fresh.adPolicy)
        assertEquals(OobeFilterPreset.OFF, fresh.preset)
        assertFalse(fresh.wordMutingEnabled(hasOwnWords = false))
    }

    @Test
    fun `word presets are independent of ad policy and mute style`() {
        val presets = mapOf(
            OobeFilterPreset.OFF to FilterSettings(ProfanityLevel.OFF),
            OobeFilterPreset.TONE_IT_DOWN to FilterSettings(ProfanityLevel.STANDARD),
            OobeFilterPreset.FAMILY_FRIENDLY to FilterSettings(ProfanityLevel.STRICT, explicit = true, religious = true)
        )
        for (policy in AdPolicyMode.entries) {
            for ((preset, filters) in presets) {
                val config = OobeFilterConfig(filters, policy, MuteActionMode.CUSTOM_SOUND)
                assertEquals(filters, preset.filters)
                assertEquals(preset, config.preset)
                assertEquals(preset != OobeFilterPreset.OFF, config.wordMutingEnabled(hasOwnWords = false))
            }
        }
    }

    @Test
    fun `each built-in category can be used on its own`() {
        for (filters in listOf(
            FilterSettings(profanity = ProfanityLevel.LIGHT),
            FilterSettings(explicit = true),
            FilterSettings(religious = true)
        )) {
            val config = OobeFilterConfig(filters)
            assertNull(config.preset)
            assertTrue(config.wordMutingEnabled(hasOwnWords = false))
        }
    }

    @Test
    fun `disabling the built-in filters preserves personal words`() {
        assertTrue(OobeFilterConfig().wordMutingEnabled(hasOwnWords = true))
    }

    @Test
    fun `muteStyleOptions covers all 4 user-friendly mute modes`() {
        val modes = OobeFilterPresets.muteStyleOptions.map { it.mode }
        assertEquals(
            listOf(
                MuteActionMode.HARD_SILENCE,
                MuteActionMode.VOLUME_DUCK,
                MuteActionMode.BEEP,
                MuteActionMode.SAMPLE_DROP_MICRO_SKIP
            ),
            modes
        )
    }

    @Test
    fun `a custom sound is offered only to someone already using it`() {
        assertFalse(
            OobeFilterPresets.muteStyleOptionsFor(MuteActionMode.HARD_SILENCE)
                .any { it.mode == MuteActionMode.CUSTOM_SOUND }
        )
        val withCustom = OobeFilterPresets.muteStyleOptionsFor(MuteActionMode.CUSTOM_SOUND)
        assertEquals(5, withCustom.size)
        assertTrue(withCustom.any { it.mode == MuteActionMode.CUSTOM_SOUND })
    }
}
