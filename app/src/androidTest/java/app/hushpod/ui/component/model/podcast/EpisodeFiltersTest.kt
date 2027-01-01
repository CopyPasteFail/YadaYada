package app.hushpod.ui.component.model.podcast

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import app.hushpod.R
import app.hushpod.api.db.dao.EpisodeFilters
import app.hushpod.api.db.dao.EpisodePlayback
import app.hushpod.api.db.dao.PodcastEpisodesOrder
import app.hushpod.ui.component.model.episode.EpisodeStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class EpisodeFiltersTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val state = PodcastSearchFilterOrderBarState()

    private fun node(id: Int) = compose.onNodeWithText(context.getString(id))

    @Test
    fun filtersAreEditedInOnePlaceAndClearedIndependentlyOfSearch() {
        compose.setContent {
            PodcastSearchFilterOrderBar(Modifier.requiredWidth(288.dp), state, hasSeasons = false)
        }
        node(R.string.filter_downloaded).assertDoesNotExist()
        node(R.string.common_search).performClick()
        compose.onNode(hasSetTextAction()).performTextInput("storm")
        node(R.string.common_filter).performClick()
        node(R.string.episodes_in_progress).performScrollTo().performClick()
        node(R.string.common_state_played).performScrollTo().performClick()
        compose.onAllNodesWithText(context.getString(R.string.common_action_yes))[0].performScrollTo().performClick()
        compose.runOnIdle { assertFalse(state.hasFilters) }
        node(R.string.episodes_apply).performClick()
        compose.runOnIdle {
            assertEquals(setOf(EpisodePlayback.PLAYED, EpisodePlayback.IN_PROGRESS), state.filters.playback)
            assertEquals(true, state.filters.downloaded)
        }
        compose.onNodeWithText(context.getString(R.string.filter_downloaded), substring = true).assertIsDisplayed()
        node(R.string.episodes_clear).performClick()
        compose.runOnIdle {
            assertFalse(state.hasFilters)
            assertEquals("storm", state.searchQuery.value)
        }
        compose.onNodeWithContentDescription(context.getString(R.string.episodes_clear_search)).performClick()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
    }

    @Test
    fun showAllClearsSearchAndFiltersButPreservesSeasonGroupingAndOrder() {
        state.setGroupBySeason(true)
        state.setOrder(PodcastEpisodesOrder.ASCENDING)
        state.filters = EpisodeFilters(downloaded = true)
        state.searching = true
        state.searchQuery.value = "missing"
        state.showAllEpisodes()
        assertFalse(state.hasFilters)
        assertFalse(state.searching)
        assertEquals("", state.searchQuery.value)
        assertTrue(state.groupBySeason.value)
        assertEquals(PodcastEpisodesOrder.ASCENDING, state.order.value)
    }

    @Test
    fun downloadAndPlaybackLabelsFitTogetherOrWrapOnNarrowRows() {
        var played by mutableStateOf(false)
        var downloaded by mutableStateOf(true)
        var scale by mutableStateOf(1f)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                FlowRow(Modifier.requiredWidth(210.dp)) {
                    EpisodeStatus(played, hasProgress = !played, isPlaying = false, isDownloaded = downloaded)
                }
            }
        }
        for (font in listOf(1f, 1.6f, 2f)) {
            compose.runOnIdle { scale = font }
            for (finished in listOf(false, true)) {
                compose.runOnIdle { played = finished }
                val status = if (finished) R.string.common_state_played else R.string.episodes_in_progress
                for (id in listOf(status, R.string.common_downloaded)) {
                    val layouts = mutableListOf<TextLayoutResult>()
                    node(id).assertIsDisplayed().performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                    val layout = layouts.single()
                    val label = context.getString(id)
                    assertFalse("$label at $font", layout.didOverflowHeight)
                    assertEquals(label.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
                    for (line in 0 until layout.lineCount) {
                        assertTrue("$label at $font", layout.getLineRight(line) <= layout.size.width + 0.5f)
                    }
                }
            }
        }
        compose.runOnIdle { downloaded = false }
        node(R.string.common_downloaded).assertDoesNotExist()
        node(R.string.common_state_played).assertIsDisplayed()
    }
}
