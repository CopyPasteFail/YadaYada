package app.hushpod.ui.dialog.bottomsheet.media

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import app.hushpod.R
import app.hushpod.automute.dsp.AdPolicyMode
import app.hushpod.automute.dsp.ReadinessBadge
import app.hushpod.playback.PlaybackProfile
import app.hushpod.playback.PolicySourceTier
import app.hushpod.playback.ProfileScope
import app.hushpod.playback.ResolvedAudioPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class ProfilePickerTest {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private var active by mutableStateOf(ResolvedAudioPolicy("a", PlaybackProfile.AdsAndPromos, null, 1f, PolicySourceTier.GLOBAL, false))

    private fun show(badge: ReadinessBadge = ReadinessBadge.READY) {
        compose.setContent {
            Column(Modifier.requiredWidth(320.dp).verticalScroll(rememberScrollState())) {
                ProfilePicker(active, badge, true) { duration, profile ->
                    active = active.copy(profile = profile ?: PlaybackProfile.AdsAndPromos, scope = profile?.let { duration })
                }
            }
        }
    }

    private fun node(id: Int) = compose.onNodeWithText(context.getString(id))

    private fun tap(id: Int) = node(id).performScrollTo().performClick()

    private fun choose(id: Int) {
        val scope =
            when (active.scope) {
                ProfileScope.EPISODE -> R.string.profile_episode
                ProfileScope.UNTIL_CHANGED -> R.string.profile_until_changed
                ProfileScope.PODCAST -> R.string.profile_podcast
                null -> R.string.profile_default
            }
        tap(scope)
        compose
            .onAllNodesWithText(context.getString(id))
            .onLast()
            .performScrollTo()
            .performClick()
    }

    @Test
    fun collapsedUntilOpenedAndCancelKeepsThePlayingProfile() {
        show()
        node(R.string.oobe_preset_tone_down).assertDoesNotExist()
        choose(R.string.oobe_preset_tone_down)
        tap(android.R.string.cancel)
        compose.runOnIdle { assertEquals(PlaybackProfile.AdsAndPromos, active.profile) }
        choose(R.string.oobe_preset_tone_down)
        tap(R.string.profile_episode)
        compose.runOnIdle { assertEquals(PlaybackProfile.ToneItDown, active.profile) }
    }

    @Test
    fun requiresExplicitDurationAndSupportsClearingEachScope() {
        show()
        choose(R.string.oobe_preset_family)
        compose.runOnIdle { assertNull(active.scope) }
        tap(R.string.profile_episode)
        compose.runOnIdle {
            assertEquals(PlaybackProfile.Family, active.profile)
            assertEquals(ProfileScope.EPISODE, active.scope)
        }
        tap(R.string.profile_clear)
        choose(R.string.ads_and_promos)
        tap(R.string.profile_until_changed)
        compose.runOnIdle { assertEquals(ProfileScope.UNTIL_CHANGED, active.scope) }
        choose(R.string.profile_original)
        tap(R.string.profile_podcast)
        compose.runOnIdle {
            assertEquals(PlaybackProfile.Original, active.profile)
            assertEquals(ProfileScope.PODCAST, active.scope)
        }
        tap(R.string.profile_clear_podcast)
        compose.runOnIdle { assertNull(active.scope) }
    }

    @Test
    fun customAllowsOnlySexualTermsAndManualAdSkipping() {
        show()
        choose(R.string.profile_custom)
        tap(R.string.ad_policy_manual)
        tap(R.string.oobe_word_filtering)
        tap(R.string.oobe_filter_explicit)
        tap(R.string.profile_episode)
        compose.runOnIdle {
            assertEquals(PlaybackProfile(AdPolicyMode.MARK_ONLY, true, explicit = true), active.profile)
        }
        choose(R.string.profile_custom)
        node(R.string.oobe_filter_explicit).assertExists()
    }

    @Test
    fun pendingChangeDoesNotFollowThePlayerIntoTheNextEpisode() {
        show(ReadinessBadge.NOT_PROCESSED)
        choose(R.string.oobe_preset_family)
        node(R.string.profile_unchecked).assertExists()
        compose.runOnIdle { active = active.copy(episodeId = "b") }
        node(R.string.profile_episode).assertDoesNotExist()
        choose(R.string.profile_original)
        node(R.string.profile_unchecked).assertDoesNotExist()
    }
}
