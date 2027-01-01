package app.hushpod.ui.route.oobe

import app.hushpod.api.model.PodcastPreviewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OobeStarterShowsTest {
    private val feed = "https://example.org/podcast.xml"
    private val chart = SetupShow("42", "Title", "Author", null, country = "IL")

    @Test
    fun offlineCatalogHasUniqueShowsAndSecureFeeds() {
        assertTrue(starterShows.isNotEmpty())
        assertEquals(starterShows.size, starterShows.distinctBy { it.id }.size)
        assertTrue(starterShows.all { it.feedUrl?.startsWith("https://") == true })
    }

    @Test
    fun selectionSurvivesChangesOfSourceAndRegionWithoutDuplicates() {
        val preview = PodcastPreviewModel("itunes-lookup:42", "", "Title", "", "Author", "", "unknown", "42")
        val first = requireNotNull(preview.setupShow("IL"))
        val same = requireNotNull(preview.copy(fetchUrl = feed).setupShow("US"))
        val selected = listOf(first).toggle(starterShows.first())
        assertEquals(listOf(starterShows.first()), selected.toggle(same))
        assertNull(preview.copy(fetchUrl = "http://example.org/").setupShow("US"))
        assertNull(preview.copy(fetchUrl = "itunes-lookup:99").setupShow("US"))
    }

    @Test
    fun onlyChosenChartEntriesNeedALookupAndFailuresRemainSelected() =
        runBlocking {
            val subscribed = mutableListOf<String>()
            val bad = chart.copy(id = "43")
            val missing = chart.copy(id = "44")
            val direct = starterShows.first()
            val retry =
                addSelectedShows(
                    listOf(chart, bad, missing, direct),
                    lookup = { id, region ->
                        assertEquals("IL", region)
                        when (id) {
                            "42" -> feed
                            "43" -> "http://example.org/"
                            else -> error("No feed")
                        }
                    },
                    subscribe = { subscribed.add(it) },
                )
            assertEquals(listOf(feed, direct.feedUrl), subscribed)
            assertEquals(listOf(bad, missing), retry)
        }

    @Test(expected = CancellationException::class)
    fun cancellationStopsSubscription() {
        runBlocking { addSelectedShows(starterShows, { _, _ -> error("Unexpected lookup") }) { throw CancellationException() } }
    }
}
