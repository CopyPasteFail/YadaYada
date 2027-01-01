package app.hushpod.ui.route.oobe

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import app.hushpod.R
import app.hushpod.automute.dsp.AdAutoSkipScope
import app.hushpod.automute.dsp.AdPolicyMode
import app.hushpod.automute.dsp.MuteActionMode
import app.hushpod.automute.matcher.ProfanityLevel
import app.hushpod.ui.hushcast.AdConfidenceChoices
import app.hushpod.ui.hushcast.MuteStyleChoices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FilterChoicesTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private var config by mutableStateOf(OobeFilterConfig())

    private fun showStep(
        fontScale: Float = 1f,
        hasOwnWords: Boolean = false,
    ) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                Box(Modifier.requiredWidth(320.dp)) {
                    OobeContentFilterStep(config, hasOwnWords) { config = it }
                }
            }
        }
    }

    private fun node(resource: Int) = compose.onNodeWithText(context.getString(resource))

    private fun tap(resource: Int) {
        node(resource).performScrollTo().performClick()
    }

    @Test
    fun adPolicyAndWordFiltersChangeIndependently() {
        showStep()
        node(R.string.oobe_mute_style_title).assertDoesNotExist()
        node(R.string.oobe_customize_words).assertDoesNotExist()
        tap(R.string.ad_policy_manual)
        tap(R.string.oobe_preset_balanced)
        node(R.string.ad_policy_manual_body).assertExists()
        node(R.string.oobe_filter_profanity).assertDoesNotExist()
        tap(R.string.oobe_mute_beep)
        tap(R.string.oobe_customize_words)
        tap(R.string.oobe_level_light)
        tap(R.string.oobe_filter_explicit)
        tap(R.string.oobe_filter_religious)
        compose.runOnIdle {
            assertEquals(AdPolicyMode.MARK_ONLY, config.adPolicy)
            assertEquals(ProfanityLevel.LIGHT, config.filters.profanity)
            assertTrue(config.filters.explicit && config.filters.religious)
        }

        tap(R.string.oobe_customize_words)
        node(R.string.oobe_filter_profanity).assertDoesNotExist()
        // Ads and words each have an Off option, in that order.
        val off = compose.onAllNodesWithText(context.getString(R.string.oobe_level_off))
        off[0].performScrollTo().performClick()
        node(R.string.profile_custom).assertExists()
        tap(R.string.oobe_preset_family)
        compose.runOnIdle {
            assertEquals(AdPolicyMode.OFF, config.adPolicy)
            assertEquals(OobeFilterPreset.FAMILY_FRIENDLY, config.preset)
            assertEquals(MuteActionMode.BEEP, config.muteStyle)
        }
        off[1].performScrollTo().performClick()
        node(R.string.oobe_mute_style_title).assertDoesNotExist()
        node(R.string.oobe_customize_words).assertDoesNotExist()
        tap(R.string.ad_policy_auto)
        compose.runOnIdle { assertEquals(OobeFilterConfig(muteStyle = MuteActionMode.BEEP), config) }
    }

    @Test
    fun canTurnOffProfanityAndChooseOnlySexualTerms() {
        showStep()
        tap(R.string.oobe_preset_balanced)
        tap(R.string.oobe_customize_words)
        node(R.string.oobe_filter_profanity).assertIsDisplayed()
        compose.onAllNodesWithText(context.getString(R.string.oobe_level_off))[2].performScrollTo().performClick()
        tap(R.string.oobe_filter_explicit)
        compose.runOnIdle {
            assertEquals(ProfanityLevel.OFF, config.filters.profanity)
            assertTrue(config.filters.explicit)
        }
    }

    @Test
    fun personalWordsKeepTheMuteStyleAvailable() {
        showStep(hasOwnWords = true)
        node(R.string.oobe_own_words).assertExists()
        tap(R.string.oobe_mute_duck)
        compose.runOnIdle { assertEquals(MuteActionMode.VOLUME_DUCK, config.muteStyle) }
    }

    @Test
    fun confidenceShowsAllThresholdsAndPreservesTheMiddleOption() {
        var current by mutableStateOf(AdAutoSkipScope.MODERATE_AND_HIGH)
        compose.setContent {
            Box(Modifier.requiredWidth(320.dp)) {
                AdConfidenceChoices(current) { current = it }
            }
        }
        node(R.string.confidence_likely).assertIsOn()
        node(R.string.confidence_high).performClick()
        node(R.string.confidence_high).assertIsOn()
        node(R.string.confidence_all).performClick()
        node(R.string.confidence_all).assertIsOn()
    }

    @Test
    fun labelsFitOnNarrowScreens() = checkLabels(1f, MuteActionMode.HARD_SILENCE)

    @Test
    fun largeTextAndFifthOptionFitOnNarrowScreens() = checkLabels(1.6f, MuteActionMode.CUSTOM_SOUND)

    @Test
    fun muteStylesFitInsideSettingsAndKeepTheirSelectionAtLargeTextSizes() {
        var fontScale by mutableStateOf(1f)
        var enabled by mutableStateOf(false)
        var mode by mutableStateOf(MuteActionMode.CUSTOM_SOUND)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                Box(Modifier.requiredWidth(256.dp)) {
                    MuteStyleChoices(mode, enabled) { mode = it }
                }
            }
        }
        compose.onNodeWithText("Sound").assertIsNotEnabled().assertIsOn()
        for (scale in listOf(1f, 1.6f, 2f)) {
            compose.runOnIdle { fontScale = scale }
            for (label in listOf("Silence", "Lower", "Sound", "Skip")) {
                compose.onNodeWithText(label).assertIsDisplayed()
                assertLabelFits(label)
            }
        }
        compose.runOnIdle { enabled = true }
        compose.onNodeWithText("Lower").performClick().assertIsOn()
        compose.runOnIdle { assertEquals(MuteActionMode.VOLUME_DUCK, mode) }
    }

    private fun checkLabels(
        fontScale: Float,
        mode: MuteActionMode,
    ) {
        config = OobeFilterConfig(filters = OobeFilterPreset.BALANCED.filters, muteStyle = mode)
        showStep(fontScale)
        tap(R.string.oobe_customize_words)
        val labels =
            OobeFilterPresets.muteStyleOptionsFor(mode).map { it.labelRes } +
                listOf(
                    R.string.ad_policy_auto,
                    R.string.ad_policy_manual,
                    R.string.oobe_preset_balanced,
                    R.string.oobe_preset_family,
                    R.string.oobe_customize_words,
                    R.string.oobe_filter_profanity,
                    R.string.oobe_level_standard,
                )
        for (resource in labels) assertLabelFits(context.getString(resource))
    }

    private fun assertLabelFits(text: String) {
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
