package app.hushpod.automute.dsp

import androidx.media3.common.Player
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

data class AdSkipEvent(
    val adWindow: AdWindow,
    val jumpedFromMs: Long,
    val jumpedToMs: Long
)

/**
 * Applies the current category and confidence settings to detected breaks at playback time.
 * An automatic skip emits an AdSkipEvent for the Undo action.
 *
 * Tracks auto-skipped and user-bypassed ads separately (P6) so seeking back
 * into an auto-skipped ad still skips it unless the user explicitly chose Undo.
 */
class AdSkipPlaybackObserver {

    @Volatile
    var policyMode: AdPolicyMode = AdPolicyMode.AUTO_SKIP

    @Volatile
    var autoSkipScope: AdAutoSkipScope = AdSkipDefaults.scope

    @Volatile
    var autoSkipClasses: Set<String> = AdSkipDefaults.categories

    // The preview must use the same verified download as playback, even after a re-download.
    data class EpisodeAds(val episodeId: String, val windows: List<AdWindow>)
    private val _episodeAds = MutableStateFlow<EpisodeAds?>(null)
    val episodeAds = _episodeAds.asStateFlow()

    private val autoSkippedStartMs = ConcurrentHashMap.newKeySet<Long>()
    private val userBypassedStartMs = ConcurrentHashMap.newKeySet<Long>()

    private val _skipEvents = MutableSharedFlow<AdSkipEvent>(extraBufferCapacity = 4)
    val skipEvents: SharedFlow<AdSkipEvent> = _skipEvents.asSharedFlow()

    fun shouldAutoSkip(ad: AdWindow): Boolean = autoSkipScope.includes(ad, autoSkipClasses)

    fun setEpisodeAds(windows: List<AdWindow>, policy: AdPolicyMode, episodeId: String = "") {
        policyMode = policy
        _episodeAds.value = EpisodeAds(episodeId, windows.sortedBy { it.startMs })
        autoSkippedStartMs.clear()
        userBypassedStartMs.clear()
    }

    fun clear() {
        _episodeAds.value = null
        autoSkippedStartMs.clear()
        userBypassedStartMs.clear()
    }

    fun getAdWindows(): List<AdWindow> = episodeAds.value?.windows.orEmpty()

    /** Whether playback will jump past [ad] on its own (auto-skip on, in scope, not bypassed by Undo). */
    fun willAutoSkip(ad: AdWindow): Boolean =
        policyMode == AdPolicyMode.AUTO_SKIP && shouldAutoSkip(ad) && ad.startMs !in userBypassedStartMs

    /**
     * Checks whether [pos] is inside an eligible break matching [autoSkipScope] and triggers an auto-skip.
     * Used both by PlayerMessage callbacks (P5) and on position discontinuities.
     */
    fun checkPosition(player: Player, leadToleranceMs: Long = 0L): Boolean {
        if (policyMode != AdPolicyMode.AUTO_SKIP) return false
        if (!player.isPlaying) return false

        val pos = player.currentPosition
        for (ad in getAdWindows()) {
            if (!shouldAutoSkip(ad)) continue
            if (ad.startMs in userBypassedStartMs) continue
            val effectiveStart = (ad.startMs - leadToleranceMs).coerceAtLeast(0L)
            if (pos in effectiveStart until (ad.endMs - 500L)) {
                autoSkippedStartMs.add(ad.startMs)
                player.seekTo(ad.endMs)
                _skipEvents.tryEmit(
                    AdSkipEvent(
                        adWindow = ad,
                        jumpedFromMs = ad.startMs,
                        jumpedToMs = ad.endMs
                    )
                )
                return true
            }
        }
        return false
    }

    fun bypassAd(adStartMs: Long) {
        userBypassedStartMs.add(adStartMs)
    }

    /**
     * Called when the user taps "Undo" on the 6-second snackbar.
     * Seeks back to the ad start and suppresses re-skipping that span for this playback.
     */
    fun undoSkip(player: Player, event: AdSkipEvent) {
        userBypassedStartMs.add(event.adWindow.startMs)
        player.seekTo(event.jumpedFromMs)
    }

    fun getActiveAutoSkipRanges(): List<SkipAwareSeekCalculator.SkipRange> {
        if (policyMode != AdPolicyMode.AUTO_SKIP) return emptyList()
        return getAdWindows()
            .filter { shouldAutoSkip(it) && it.startMs !in userBypassedStartMs }
            .map { SkipAwareSeekCalculator.SkipRange(it.startMs, it.endMs) }
    }
}
