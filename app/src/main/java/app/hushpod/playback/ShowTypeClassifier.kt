package app.hushpod.playback

import app.hushpod.api.db.model.PodcastEpisodeModel
import app.hushpod.api.db.model.PodcastModel
import app.hushpod.api.db.model.PodcastShowTypeOverride
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val PodcastEpisodeModel.pubDateMs: Long
    get() = normalizePubDateMs(pubDate)

fun normalizePubDateMs(raw: Long): Long = if (raw in 1L until 100_000_000_000L) raw * 1000L else raw

enum class ResolvedShowType {
    NEWS,
    SERIAL,
    EPISODIC,
}

data class ClassifiedShow(
    val type: ResolvedShowType,
    val isAutoClassified: Boolean,
    val distinctReleaseDays14d: Int,
)

object ShowTypeClassifier {
    private const val FOURTEEN_DAYS_MS = 14L * 24 * 60 * 60 * 1000
    const val AUTO_NEWS_MAX_AGE_MS = 36L * 60 * 60 * 1000

    private val PROMO_PREFIX_REGEX =
        Regex(
            pattern = "^\\s*(?:trailer|introducing|presenting|announcing|preview|out\\s+today)\\b[\\s:—\\-|]*",
            option = RegexOption.IGNORE_CASE,
        )
    private val FEED_DROP_REGEX = Regex("\\bfeed\\s+drop\\b", RegexOption.IGNORE_CASE)
    private val TRAILER_SUFFIX_REGEX = Regex("(?:[\\s:—\\-|(\\[])+trailer[)\\]]?\\s*$", RegexOption.IGNORE_CASE)
    private val BRACKET_PREVIEW_SUFFIX_REGEX = Regex("\\[[^\\]]*\\bpreview\\b[^\\]]*\\]\\s*$", RegexOption.IGNORE_CASE)

    fun classify(
        podcast: PodcastModel,
        episodes: List<PodcastEpisodeModel>,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ClassifiedShow {
        val cutoff14d = nowMs - FOURTEEN_DAYS_MS
        val recentNonTrailers =
            episodes.filter { ep ->
                ep.pubDateMs in cutoff14d..(nowMs + 86_400_000L) && !isTrailerOrPromo(ep)
            }
        val distinctDays =
            recentNonTrailers
                .map { Instant.ofEpochMilli(it.pubDateMs).atZone(zoneId).toLocalDate() }
                .distinct()
                .size

        when (podcast.showTypeOverrideEnum()) {
            PodcastShowTypeOverride.NEWS -> {
                return ClassifiedShow(
                    ResolvedShowType.NEWS,
                    isAutoClassified = false,
                    distinctReleaseDays14d = distinctDays,
                )
            }

            PodcastShowTypeOverride.SERIAL -> {
                return ClassifiedShow(
                    ResolvedShowType.SERIAL,
                    isAutoClassified = false,
                    distinctReleaseDays14d = distinctDays,
                )
            }

            PodcastShowTypeOverride.EPISODIC -> {
                return ClassifiedShow(
                    ResolvedShowType.EPISODIC,
                    isAutoClassified = false,
                    distinctReleaseDays14d = distinctDays,
                )
            }

            PodcastShowTypeOverride.AUTO -> {
                Unit
            }
        }

        if (podcast.itunesType.trim().equals("serial", ignoreCase = true)) {
            return ClassifiedShow(ResolvedShowType.SERIAL, isAutoClassified = true, distinctReleaseDays14d = distinctDays)
        }

        val catsLower = podcast.categoriesJson.lowercase(Locale.ROOT)
        val hasDailyNews = catsLower.contains("daily news")
        val hasNews = catsLower.contains("news")

        if (hasDailyNews && distinctDays >= 4) {
            return ClassifiedShow(ResolvedShowType.NEWS, isAutoClassified = true, distinctReleaseDays14d = distinctDays)
        }

        if (hasNews && distinctDays >= 8) {
            return ClassifiedShow(ResolvedShowType.NEWS, isAutoClassified = true, distinctReleaseDays14d = distinctDays)
        }

        return ClassifiedShow(ResolvedShowType.EPISODIC, isAutoClassified = true, distinctReleaseDays14d = distinctDays)
    }

    /**
     * Returns true if [episode] is a trailer or cross-promotional feed drop that playlists should skip.
     * `episodeType == "bonus"` is allowed unless its title matches a promo/feed-drop pattern.
     */
    fun isTrailerOrPromo(episode: PodcastEpisodeModel): Boolean {
        if (episode.episodeType.trim().equals("trailer", ignoreCase = true)) return true
        return isPromoTitle(episode.title)
    }

    fun isPromoTitle(rawTitle: String): Boolean {
        val title = rawTitle.trim()
        if (title.isEmpty()) return false
        if (PROMO_PREFIX_REGEX.containsMatchIn(title)) {
            // Guard against legitimate titles like "Out Today in Science" only if no separator follows;
            // PROMO_PREFIX_REGEX matches "Introducing: ...", "Trailer - ...", "Preview: ...", etc.
            val lower = title.lowercase(Locale.ROOT)
            if (lower.startsWith("out today")) {
                val rest = title.drop("out today".length).trimStart()
                if (rest.isNotEmpty() && rest[0] !in charArrayOf(':', '—', '-', '|', '!')) {
                    return false
                }
            }
            return true
        }
        if (FEED_DROP_REGEX.containsMatchIn(title)) return true
        if (TRAILER_SUFFIX_REGEX.containsMatchIn(title)) return true
        if (BRACKET_PREVIEW_SUFFIX_REGEX.containsMatchIn(title)) return true
        return false
    }
}
