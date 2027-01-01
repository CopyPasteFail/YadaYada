package app.hushpod.ui.route.oobe

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import app.hushpod.R
import app.hushpod.ui.vm.discover.Topics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ShowPickerTest {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private var selected by mutableStateOf(emptyList<SetupShow>())
    private var imported = false
    private val requests = mutableListOf<String>()

    private fun show(
        disabled: Boolean = false,
        fail: Boolean = false,
    ) {
        compose.setContent {
            ShowPickerContent(
                country = "US",
                disabled = disabled,
                selected = selected,
                onToggle = { selected = selected.toggle(it) },
                onImport = { imported = true },
                onCountry = {},
                enabled = true,
                load = { _, topic, term ->
                    requests.add(term)
                    if (fail) error("Offline")
                    val name =
                        if (term.isNotEmpty()) {
                            "Searched show"
                        } else if (topic == Topics.ALL) {
                            "Test chart"
                        } else {
                            topic.name
                        }
                    listOf(SetupShow(name, name, "Test", null))
                },
                permissions = {},
            )
        }
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performClick()

    @Test
    fun reviewCombinesChartAndSearchPicks() {
        show()
        tap("Test chart")
        compose.onNode(hasSetTextAction()).performTextInput("Searched")
        compose.onNode(hasSetTextAction()).performImeAction()
        compose.mainClock.advanceTimeBy(600)
        tap("Searched show")
        tap(context.getString(R.string.shows_selected, 2))
        compose.onNodeWithText("Test chart").assertIsOn()
        compose.onNodeWithText("Searched show").assertIsOn()
        tap("Test chart")
        compose.runOnIdle { assertEquals(listOf("Searched show"), selected.map { it.title }) }
    }

    @Test
    fun offlineStillOffersImportAndStarterShows() {
        show(fail = true)
        compose.onNodeWithText(context.getString(R.string.shows_load_error)).assertExists()
        tap(context.getString(R.string.oobe_import_opml))
        tap(starterShows.first().title)
        compose.runOnIdle {
            assertTrue(imported)
            assertEquals(listOf(starterShows.first()), selected)
        }
    }

    @Test
    fun disablingAppleMakesNoDirectoryRequests() {
        show(disabled = true)
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        tap(starterShows.first().title)
        compose.runOnIdle { assertTrue(requests.isEmpty()) }
    }
}
