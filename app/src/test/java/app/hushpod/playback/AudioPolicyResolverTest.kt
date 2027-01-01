package app.hushpod.playback

import app.hushpod.automute.dsp.AdPolicyMode
import app.hushpod.automute.dsp.MuteActionMode
import app.hushpod.automute.matcher.FilterSettings
import app.hushpod.automute.matcher.ProfanityLevel
import app.hushpod.background.ActivePlaybackSource
import app.hushpod.background.PlaybackStatePrefs
import app.hushpod.ui.route.oobe.OobeFilterPreset
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioPolicyResolverTest {
    private val defaults = AudioDefaults(1.25f, true, AdPolicyMode.MARK_ONLY, FilterSettings(ProfanityLevel.LIGHT), true)
    private val show =
        PodcastAudioSettings(1.5f, true, PlaybackProfile.Family.filters, AdPolicyMode.AUTO_SKIP, PlaybackProfile.Family.muteStyle)

    @Test
    fun episodeOverridesThePersistentChoiceUntilTheNextEpisode() {
        val once = EpisodeAudioOverride("a", PlaybackProfile.Original, 1.75f)

        fun play(
            id: String,
            sticky: PlaybackProfile?,
            podcast: PodcastAudioSettings,
        ) = AudioPolicyResolver.resolve(id, once, sticky, podcast, defaults)

        val first = play("a", PlaybackProfile.AdsAndPromos, show)
        assertFalse(first.wordMutingEnabled)
        assertFalse(first.holdUntilClean)
        assertEquals(AdPolicyMode.OFF, first.adPolicy)
        assertEquals(ProfileScope.EPISODE, first.scope)
        assertEquals(1.75f, first.speed)

        val next = play("b", PlaybackProfile.AdsAndPromos, show)
        assertEquals(ProfileScope.UNTIL_CHANGED, next.scope)
        assertFalse(next.wordMutingEnabled)
        assertEquals(AdPolicyMode.AUTO_SKIP, next.adPolicy)
        assertEquals(1.5f, next.speed)

        val saved = play("b", null, show)
        assertEquals(ProfileScope.PODCAST, saved.scope)
        assertEquals(PlaybackProfile.Family, saved.profile)
        assertTrue(saved.holdUntilClean)
        val other = play("c", null, PodcastAudioSettings())
        assertNull(other.scope)
        assertEquals(defaults.filters, other.filterSettings)
        assertEquals(1.25f, other.speed)
    }

    @Test
    fun wordStyleFollowsTheProfileAndOldPreferencesStillUseTheGlobalStyle() {
        val temporary = EpisodeAudioOverride("a", PlaybackProfile.ToneItDown)
        val active = AudioPolicyResolver.resolve("a", temporary, null, show, defaults)
        assertEquals(MuteActionMode.VOLUME_DUCK, active.profile.muteStyle)
        val following = AudioPolicyResolver.resolve("b", temporary, null, show, defaults)
        assertEquals(MuteActionMode.HARD_SILENCE, following.profile.muteStyle)
        val sticky = Json.decodeFromString<PlaybackProfile>(Json.encodeToString(PlaybackProfile.ToneItDown))
        assertEquals(sticky, AudioPolicyResolver.resolve("b", temporary, sticky, show, defaults).profile)
        val old = Json.decodeFromString<PlaybackProfile>("""{"adPolicy":"AUTO_SKIP","muteWords":true,"profanity":"STANDARD"}""")
        assertNull(old.muteStyle)
    }

    @Test
    fun speedOnlyOverrideKeepsPodcastFiltersAndManualSkip() {
        val policy =
            AudioPolicyResolver.resolve(
                "a",
                EpisodeAudioOverride("a", speed = 2f),
                null,
                show.copy(ads = AdPolicyMode.MARK_ONLY),
                defaults,
            )
        assertEquals(PolicySourceTier.EPISODE_ONE_OFF, policy.speedTier)
        assertEquals(ProfileScope.PODCAST, policy.scope)
        assertEquals(AdPolicyMode.MARK_ONLY, policy.adPolicy)
        assertEquals(OobeFilterPreset.FAMILY_FRIENDLY.filters, policy.filterSettings)
    }

    @Test
    fun presetsMatchSetupAndCustomChoiceSurvivesSerialization() {
        assertEquals(OobeFilterPreset.TONE_IT_DOWN.filters, PlaybackProfile.ToneItDown.filters)
        assertEquals(OobeFilterPreset.FAMILY_FRIENDLY.filters, PlaybackProfile.Family.filters)
        val custom = PlaybackProfile(AdPolicyMode.MARK_ONLY, true, ProfanityLevel.OFF, explicit = true)
        val saved = Json.decodeFromString<PlaybackProfile>(Json.encodeToString(custom))
        val result = AudioPolicyResolver.resolve("a", null, saved, show, defaults)
        assertEquals(custom, result.profile)
        assertFalse(result.filterSettings.religious)
        assertTrue(result.filterSettings.explicit)
    }

    @Test
    fun oldStationSourcesFallBackToUpNextAndPlaylistsStillResume() {
        assertEquals(ActivePlaybackSource.UpNext, PlaybackStatePrefs.parseSource("station:old"))
        assertEquals(ActivePlaybackSource.Playlist(123), PlaybackStatePrefs.parseSource("list:123"))
    }
}
