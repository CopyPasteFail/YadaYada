package app.hushpod.automute.dsp

import kotlinx.serialization.Serializable

@Serializable
enum class MuteActionMode {
    HARD_SILENCE,
    VOLUME_DUCK,
    SAMPLE_DROP_MICRO_SKIP,
    BEEP,
    CUSTOM_SOUND
}

@Serializable
enum class AdPolicyMode {
    AUTO_SKIP,
    MARK_ONLY,
    OFF
}

@Serializable
enum class AdAutoSkipScope(val percent: Int) {
    MIN_25(25), MIN_50(50), MIN_65(65), MIN_80(80), MIN_90(90);

    fun includes(ad: AdWindow, categories: Set<String>): Boolean =
        ad.adClass in categories && ad.confidence >= percent / 100f

    companion object {
        // Preferences and Android backups both used the old three names.
        fun fromStored(value: String?): AdAutoSkipScope = when (value) {
            "ALL_DETECTED" -> MIN_25
            "MODERATE_AND_HIGH" -> MIN_65
            "HIGH_CONFIDENCE_ONLY" -> MIN_80
            else -> entries.find { it.name == value } ?: AdSkipDefaults.scope
        }
    }
}

object AdSkipDefaults {
    val scope = AdAutoSkipScope.MIN_65
    val categories = setOf("sponsor_ad", "house_promo", "membership_pitch")
}

enum class ReadinessBadge {
    NOT_PROCESSED,
    ANALYZING,
    WORD_MUTE_READY,
    READY
}

@Serializable
data class MuteWindow(
    val startMs: Long,
    val endMs: Long,
    val word: String,
    val ruleId: Long = 0L,
    val actionMode: MuteActionMode = MuteActionMode.HARD_SILENCE,
    val enabled: Boolean = true
)

@Serializable
data class AdWindow(
    val startMs: Long,
    val endMs: Long,
    val confidence: Float,
    val isHighConfidence: Boolean = confidence >= 0.80f,
    val label: String = if (confidence >= 0.80f) "Sponsor / Ad" else "Suggested Ad",
    val adClass: String = "sponsor_ad"
)
