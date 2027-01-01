package app.hushpod.playback

import app.hushpod.automute.dsp.AdPolicyMode
import app.hushpod.automute.dsp.MuteActionMode
import app.hushpod.automute.matcher.FilterSettings
import app.hushpod.automute.matcher.ProfanityLevel
import app.hushpod.background.PlaybackSpeedResolver
import kotlinx.serialization.Serializable

@Serializable
data class PlaybackProfile(
    val adPolicy: AdPolicyMode,
    val muteWords: Boolean,
    val profanity: ProfanityLevel = ProfanityLevel.OFF,
    val explicit: Boolean = false,
    val religious: Boolean = false,
    val muteStyle: MuteActionMode? = null,
) {
    val filters get() = FilterSettings(profanity, explicit, religious)

    companion object {
        val Original = PlaybackProfile(AdPolicyMode.OFF, false)
        val AdsAndPromos = PlaybackProfile(AdPolicyMode.AUTO_SKIP, false)
        val ToneItDown = PlaybackProfile(AdPolicyMode.AUTO_SKIP, true, ProfanityLevel.STANDARD, muteStyle = MuteActionMode.VOLUME_DUCK)
        val Family =
            PlaybackProfile(
                AdPolicyMode.AUTO_SKIP,
                true,
                ProfanityLevel.STRICT,
                explicit = true,
                religious = true,
                muteStyle = MuteActionMode.HARD_SILENCE,
            )

        fun from(
            ads: AdPolicyMode,
            mute: Boolean,
            filters: FilterSettings,
            muteStyle: MuteActionMode? = null,
        ): PlaybackProfile =
            if (mute) {
                PlaybackProfile(ads, true, filters.profanity, filters.explicit, filters.religious, muteStyle)
            } else {
                PlaybackProfile(ads, false)
            }
    }
}

data class EpisodeAudioOverride(
    val episodeId: String,
    val profile: PlaybackProfile? = null,
    val speed: Float? = null,
) {
    val hasAnyOverride get() = profile != null || speed != null
}

enum class PolicySourceTier { EPISODE_ONE_OFF, PODCAST, GLOBAL }

enum class ProfileScope { EPISODE, UNTIL_CHANGED, PODCAST }

data class ResolvedAudioPolicy(
    val episodeId: String?,
    val profile: PlaybackProfile,
    val scope: ProfileScope?,
    val speed: Float,
    val speedTier: PolicySourceTier,
    val holdUntilClean: Boolean,
) {
    val wordMutingEnabled get() = profile.muteWords
    val filterSettings get() = profile.filters
    val adPolicy get() = profile.adPolicy
    val isAnyProtectionActive get() = wordMutingEnabled || adPolicy != AdPolicyMode.OFF
}

data class AudioDefaults(
    val speed: Float,
    val muteWords: Boolean,
    val ads: AdPolicyMode,
    val filters: FilterSettings,
    val waitForFiltering: Boolean,
)

data class PodcastAudioSettings(
    val speed: Float = 0f,
    val muteWords: Boolean? = null,
    val filters: FilterSettings? = null,
    val ads: AdPolicyMode? = null,
    val muteStyle: MuteActionMode? = null,
)

object AudioPolicyResolver {
    fun resolve(
        episodeId: String?,
        episodeOverride: EpisodeAudioOverride?,
        untilChanged: PlaybackProfile?,
        podcast: PodcastAudioSettings,
        defaults: AudioDefaults,
    ): ResolvedAudioPolicy {
        val episode = episodeOverride?.takeIf { it.episodeId == episodeId }
        val profile =
            episode?.profile ?: untilChanged ?: PlaybackProfile.from(
                podcast.ads ?: defaults.ads,
                podcast.muteWords ?: (podcast.filters != null || defaults.muteWords),
                podcast.filters ?: defaults.filters,
                podcast.muteStyle,
            )
        val scope =
            when {
                episode?.profile != null -> ProfileScope.EPISODE
                untilChanged != null -> ProfileScope.UNTIL_CHANGED
                podcast.muteWords != null || podcast.filters != null || podcast.ads != null -> ProfileScope.PODCAST
                else -> null
            }
        val speedTier =
            when {
                PlaybackSpeedResolver.hasOverride(episode?.speed) -> PolicySourceTier.EPISODE_ONE_OFF
                PlaybackSpeedResolver.hasOverride(podcast.speed) -> PolicySourceTier.PODCAST
                else -> PolicySourceTier.GLOBAL
            }
        return ResolvedAudioPolicy(
            episodeId,
            profile,
            scope,
            PlaybackSpeedResolver.resolve(episode?.speed, PlaybackSpeedResolver.resolve(podcast.speed, defaults.speed)),
            speedTier,
            defaults.waitForFiltering && (profile.muteWords || profile.adPolicy == AdPolicyMode.AUTO_SKIP),
        )
    }
}
