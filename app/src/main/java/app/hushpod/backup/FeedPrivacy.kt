package app.hushpod.backup

import app.hushpod.api.db.model.PodcastModel
import java.net.URI
import java.util.Locale

object FeedPrivacy {
    private val PRIVATE_QUERY_KEYS =
        setOf(
            "token",
            "key",
            "auth",
            "sig",
            "signature",
            "secret",
            "jwt",
            "access_token",
            "api_key",
        )

    private val PRIVATE_HOST_SUFFIXES =
        listOf(
            "patreon.com",
            "supercast.com",
            "memberfulcontent.com",
            "memberful.com",
            "supportingcast.fm",
            "glow.fm",
        )

    // Matches >=24-char random hex, UUIDv4, or base64url tokens in URL path segments
    private val HEX_TOKEN_SEGMENT = Regex("^[0-9a-fA-F]{24,}$")
    private val UUID_TOKEN_SEGMENT = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
    private val BASE64_TOKEN_SEGMENT = Regex("^[A-Za-z0-9_-]{24,}$")

    /**
     * Checks whether a podcast or feed URL appears to contain private/member credentials or tokens.
     * Note: `<podcast:locked>` and `<itunes:block>` are standard public-feed tags and are NEVER treated as private.
     */
    fun isPrivatePodcast(podcast: PodcastModel): Boolean {
        if (podcast.isPrivateFeed) return true
        return isPrivateFeedUrl(podcast.fetchFeedUrl()) || isPrivateFeedUrl(podcast.origin)
    }

    fun isPrivateFeedUrl(rawUrl: String?): Boolean {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return trimmed.contains("@")

        // 1. user:pass@ basic auth in authority
        if (!uri.userInfo.isNullOrBlank()) return true
        if (uri.rawAuthority?.contains("@") == true) return true

        val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
        val path = uri.rawPath.orEmpty()
        val pathLower = path.lowercase(Locale.ROOT)

        // 2. Known member-only private feed hosts / endpoints
        if (PRIVATE_HOST_SUFFIXES.any { host == it || host.endsWith(".$it") }) return true
        if ((host == "substack.com" || host.endsWith(".substack.com")) &&
            (pathLower.contains("/api/v1/podcast/private") || pathLower.contains("/private/"))
        ) {
            return true
        }

        // 3. Query parameters carrying auth tokens/keys
        val rawQuery = uri.rawQuery.orEmpty()
        if (rawQuery.isNotBlank()) {
            for (pair in rawQuery.split("&")) {
                val key = pair.substringBefore("=").trim().lowercase(Locale.ROOT)
                if (key in PRIVATE_QUERY_KEYS ||
                    key.contains("token") ||
                    key.contains("secret") ||
                    key.contains("auth") ||
                    key.contains("pass")
                ) {
                    return true
                }
            }
        }

        // 4. >=24-char random hex, UUID, or mixed-case/digit base64url token path segments
        //    (exclude ordinary human-readable slug segments like "the-vergecast-podcast-feed")
        val segments = path.split("/").filter { it.length >= 24 }
        for (seg in segments) {
            val baseSeg = seg.substringBefore(".")
            if (baseSeg.length < 24) continue
            if (HEX_TOKEN_SEGMENT.matches(baseSeg) || UUID_TOKEN_SEGMENT.matches(baseSeg)) return true
            if (BASE64_TOKEN_SEGMENT.matches(baseSeg)) {
                val hasDigit = baseSeg.any { it.isDigit() }
                val hasUpper = baseSeg.any { it.isUpperCase() }
                val hasLower = baseSeg.any { it.isLowerCase() }
                val hyphenCount = baseSeg.count { it == '-' }
                // Human slugs are lowercase words separated by multiple hyphens; tokens mix case/digits with few hyphens
                if (hyphenCount <= 1 && ((hasDigit && (hasUpper || hasLower)) || (hasUpper && hasLower))) {
                    return true
                }
            }
        }

        return false
    }
}
