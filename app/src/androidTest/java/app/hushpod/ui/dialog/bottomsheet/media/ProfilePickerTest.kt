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

    @Test
    fun requiresExplicitDurationAndSupportsClearingEachScope() {
        show()
        tap(R.string.oobe_preset_family)
        compose.runOnIdle { assertNull(active.scope) }
        tap(R.string.profile_episode)
        compose.runOnIdle {
            assertEquals(PlaybackProfile.Family, active.profile)
            assertEquals(ProfileScope.EPISODE, active.scope)
        }
        tap(R.string.profile_clear)
        tap(R.string.ads_and_promos)
        tap(R.string.profile_until_changed)
        compose.runOnIdle { assertEquals(ProfileScope.UNTIL_CHANGED, active.scope) }
        tap(R.string.profile_original)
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
        tap(R.string.profile_custom)
        tap(R.string.ad_policy_manual)
        tap(R.string.oobe_word_filtering)
        tap(R.string.oobe_filter_explicit)
        tap(R.string.profile_episode)
        compose.runOnIdle {
            assertEquals(PlaybackProfile(AdPolicyMode.MARK_ONLY, true, explicit = true), active.profile)
        }
        tap(R.string.profile_custom)
        node(R.string.oobe_filter_explicit).assertExists()
    }

    @Test
    fun pendingChangeDoesNotFollowThePlayerIntoTheNextEpisode() {
        show(ReadinessBadge.NOT_PROCESSED)
        tap(R.string.oobe_preset_family)
        node(R.string.profile_unchecked).assertExists()
        compose.runOnIdle { active = active.copy(episodeId = "b") }
        node(R.string.profile_episode).assertDoesNotExist()
        tap(R.string.profile_original)
        node(R.string.profile_unchecked).assertDoesNotExist()
    }
}
