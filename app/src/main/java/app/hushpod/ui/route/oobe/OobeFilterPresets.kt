package app.hushpod.ui.route.oobe

import androidx.annotation.StringRes
import app.hushpod.automute.dsp.AdPolicyMode
import app.hushpod.automute.dsp.MuteActionMode
import app.hushpod.automute.matcher.FilterSettings
import app.hushpod.automute.matcher.ProfanityLevel
import app.hushpod.R

enum class OobeFilterPreset(@param:StringRes val labelRes: Int, val filters: FilterSettings) {
    OFF(R.string.oobe_level_off, FilterSettings()),
    BALANCED(R.string.oobe_preset_balanced, FilterSettings(profanity = ProfanityLevel.STANDARD)),
    FAMILY_FRIENDLY(
        R.string.oobe_preset_family,
        FilterSettings(profanity = ProfanityLevel.STRICT, explicit = true, religious = true)
    )
}

data class OobeFilterConfig(
    val filters: FilterSettings = FilterSettings(),
    val adPolicy: AdPolicyMode = AdPolicyMode.AUTO_SKIP,
    val muteStyle: MuteActionMode = MuteActionMode.HARD_SILENCE
) {
    val preset: OobeFilterPreset?
        get() = OobeFilterPreset.entries.firstOrNull { it.filters == filters }

    // Turning off built-in filters leaves the user's own word list in effect.
    fun wordMutingEnabled(hasOwnWords: Boolean) = hasOwnWords || preset != OobeFilterPreset.OFF
}

data class OobeMuteStyleOption(
    val mode: MuteActionMode,
    @param:StringRes val labelRes: Int,
    @param:StringRes val descriptionRes: Int
)

object OobeFilterPresets {

    val muteStyleOptions: List<OobeMuteStyleOption> = listOf(
        OobeMuteStyleOption(MuteActionMode.HARD_SILENCE, R.string.oobe_mute_silence, R.string.oobe_mute_silence_body),
        OobeMuteStyleOption(MuteActionMode.VOLUME_DUCK, R.string.oobe_mute_duck, R.string.oobe_mute_duck_body),
        OobeMuteStyleOption(MuteActionMode.BEEP, R.string.oobe_mute_beep, R.string.oobe_mute_beep_body),
        OobeMuteStyleOption(MuteActionMode.SAMPLE_DROP_MICRO_SKIP, R.string.oobe_mute_skip, R.string.oobe_mute_skip_body)
    )

    /** The user's own sound (picked in Settings): offered only to someone already using it. */
    val customSoundOption = OobeMuteStyleOption(
        MuteActionMode.CUSTOM_SOUND,
        R.string.oobe_mute_custom,
        R.string.oobe_mute_custom_body
    )

    /** The mute styles to show: the four basic ones, plus "your sound" if that's the current one. */
    fun muteStyleOptionsFor(current: MuteActionMode): List<OobeMuteStyleOption> =
        if (muteStyleOptions.any { it.mode == current }) muteStyleOptions
        else muteStyleOptions + customSoundOption.copy(mode = current)
}
