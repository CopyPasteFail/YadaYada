package app.hushpod.ui.route.oobe

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import app.hushpod.R
import app.hushpod.automute.dsp.MuteActionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FilterChoicesTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun labelsFitOnNarrowScreens() = checkLabels(1f, MuteActionMode.HARD_SILENCE)

    @Test
    fun largeTextAndFifthOptionFitOnNarrowScreens() = checkLabels(1.6f, MuteActionMode.CUSTOM_SOUND)

    private fun checkLabels(
        fontScale: Float,
        mode: MuteActionMode,
    ) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                Box(Modifier.requiredWidth(320.dp)) {
                    OobeContentFilterStep(OobeFilterConfig(muteStyle = mode)) {}
                }
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val labels = OobeFilterPresets.muteStyleOptionsFor(mode).map { it.labelRes } + R.string.oobe_level_standard
        for (resource in labels) {
            val text = context.getString(resource)
            val layouts = mutableListOf<TextLayoutResult>()
            compose
                .onNodeWithText(text, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            assertFalse("Clipped label: $text", layout.didOverflowHeight)
            assertEquals(text, text.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
            for (line in 0 until layout.lineCount) {
                assertTrue("Clipped label: $text", layout.getLineRight(line) <= layout.size.width + 0.5f)
            }
        }
    }
}
