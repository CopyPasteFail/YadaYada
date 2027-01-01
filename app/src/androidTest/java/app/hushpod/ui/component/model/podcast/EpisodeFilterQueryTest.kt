package app.hushpod.ui.component.model.podcast

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import app.hushpod.api.db.AppDatabase
import app.hushpod.api.db.dao.EpisodeFilters
import app.hushpod.api.db.dao.EpisodePlayback
import app.hushpod.api.db.dao.PodcastEpisodesOrder
import app.hushpod.api.db.dao.PodcastEpisodesOrderBy
import app.hushpod.api.db.model.PodcastEpisodeModel
import app.hushpod.api.db.model.PodcastModel
import app.hushpod.api.db.model.SystemLists
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class EpisodeFilterQueryTest {
    @Test
    fun playbackChoicesMatchEitherStateAndOtherFiltersNarrowTheResults() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
            try {
                db.podcasts().insertAll(PodcastModel("show", "", "Podcast", "", "", "", 0, "en", 0))
                val fresh = PodcastEpisodeModel("new", "", "show", "", "News", "", null, "", 3, 60, "", "", 0, new = true)
                val started = fresh.copy(id = "started", title = "Sports", new = false, pubDate = 2, duration = 0)
                val finished = started.copy(id = "played", title = "Culture", pubDate = 1)
                db.podcastEpisodes().insertAllAndUpdateNewEpisodesCount("show", fresh, started, finished)
                db.podcastEpisodePlayStates().set("started", 12, false)
                db.podcastEpisodePlayStates().set("played", 25, true)
                for (id in listOf("started", "played")) {
                    db.podcastEpisodeDownloads().add(id)
                    db.podcastEpisodeDownloads().registerDownload(id, "$id.mp3")
                }
                db.lists().createFavorites()
                db.listItems().addListItemAndRefreshItemCount(SystemLists.FAVORITES.id, "played", false, 0)

                fun matches(
                    filters: EpisodeFilters,
                    query: String = "",
                ): List<String> {
                    val sql =
                        db
                            .podcastEpisodes()
                            .buildQuery("show", query, PodcastEpisodesOrderBy.DATE, PodcastEpisodesOrder.DESCENDING, filters)
                    return db.openHelper.readableDatabase.query(sql).use { rows ->
                        val id = rows.getColumnIndexOrThrow("id")
                        buildList { while (rows.moveToNext()) add(rows.getString(id)) }
                    }
                }

                val downloaded = EpisodeFilters(downloaded = true)
                val startedOnly = downloaded.toggle(EpisodePlayback.IN_PROGRESS)
                val both = startedOnly.toggle(EpisodePlayback.PLAYED)
                assertEquals(listOf("started"), matches(startedOnly))
                assertEquals(listOf("started", "played"), matches(both))
                assertEquals(listOf("played"), matches(both.copy(favorite = true)))
                assertEquals(listOf("started"), matches(both.copy(favorite = false)))
                assertEquals(listOf("played"), matches(both, "culture"))
                assertEquals(emptyList<String>(), matches(both, "news"))
                assertEquals(downloaded, both.toggle(EpisodePlayback.UNPLAYED))
                assertEquals(listOf("new"), matches(EpisodeFilters(downloaded = false, new = true)))
                assertEquals(
                    listOf("new", "started"),
                    matches(EpisodeFilters().toggle(EpisodePlayback.UNPLAYED).toggle(EpisodePlayback.IN_PROGRESS)),
                )
                assertEquals(listOf("new", "started", "played"), matches(EpisodeFilters()))
            } finally {
                db.close()
            }
        }
}
