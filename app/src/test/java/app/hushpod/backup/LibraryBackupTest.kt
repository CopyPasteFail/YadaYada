package app.hushpod.backup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryBackupTest {
    @Test
    fun onlyPlainPublicHttpsFeedsArePortable() {
        assertTrue(publicFeed("https://feeds.example.org/talk.rss"))
        for (feed in listOf(
            "http://feeds.example.org/talk.rss",
            "https://user:pass@example.org/talk",
            "https://example.org/talk?key=fake",
            "https://example.org/talk#secret",
            "https://example.org/123456789012345678901234567890/feed",
            "https://feeds.supportingcast.fm/show",
            "not a URL",
        )) {
            assertFalse(feed, publicFeed(feed))
        }
    }

    @Test
    fun episodeIdentitySurvivesDownloadUrlAndIdChanges() {
        val secret = "https://example.org/episode?auth=private"
        val key = episodeKey(secret, "old")
        assertTrue(key.matches(Regex("[a-f0-9]{64}")))
        assertTrue(key == episodeKey(secret, "new"))
        assertFalse(key == episodeKey("", "new"))
    }
}
