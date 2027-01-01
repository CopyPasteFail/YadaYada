package app.hushpod.ui.dialog.bottomsheet.media

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.hushpod.R
import app.hushpod.automute.dsp.AdPolicyMode
import app.hushpod.automute.dsp.ReadinessBadge
import app.hushpod.playback.PlaybackProfile
import app.hushpod.playback.ProfileScope
import app.hushpod.playback.ResolvedAudioPolicy
import app.hushpod.ui.hushcast.AdPolicyChoices
import app.hushpod.ui.hushcast.FilterChoices
import app.hushpod.ui.route.oobe.WordFilterDetails

private enum class Preset(
    @param:StringRes val label: Int,
    val profile: PlaybackProfile?,
) {
    ORIGINAL(R.string.profile_original, PlaybackProfile.Original),
    ADS(R.string.ads_and_promos, PlaybackProfile.AdsAndPromos),
    BALANCED(R.string.oobe_preset_balanced, PlaybackProfile.Balanced),
    FAMILY(R.string.oobe_preset_family, PlaybackProfile.Family),
    CUSTOM(R.string.profile_custom, null),
}

@StringRes
private fun scopeLabel(scope: ProfileScope?): Int =
    when (scope) {
        ProfileScope.EPISODE -> R.string.profile_episode
        ProfileScope.UNTIL_CHANGED -> R.string.profile_until_changed
        ProfileScope.PODCAST -> R.string.profile_podcast
        null -> R.string.profile_default
    }

@Composable
internal fun ProfilePicker(
    policy: ResolvedAudioPolicy,
    badge: ReadinessBadge,
    canSaveForPodcast: Boolean,
    onApply: (ProfileScope, PlaybackProfile?) -> Unit,
) {
    val current = Preset.entries.firstOrNull { it.profile == policy.profile } ?: Preset.CUSTOM
    var pending by remember(policy.episodeId, policy.profile, policy.scope) { mutableStateOf<Preset?>(null) }
    var custom by remember(policy.episodeId, policy.profile) { mutableStateOf(policy.profile) }
    val selection = pending ?: current
    val profile = selection.profile ?: custom
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.profile_active, stringResource(current.label), stringResource(scopeLabel(policy.scope))),
            style = MaterialTheme.typography.titleMedium,
        )
        FilterChoices(Preset.entries, selection, { pending = it }) { it.label }
        if (pending == Preset.CUSTOM) {
            Text(stringResource(R.string.oobe_filter_ads), style = MaterialTheme.typography.titleMedium)
            AdPolicyChoices(custom.adPolicy) { custom = custom.copy(adPolicy = it) }
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .toggleable(custom.muteWords, role = Role.Switch) { custom = custom.copy(muteWords = it) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.oobe_word_filtering), Modifier.weight(1f))
                Switch(checked = custom.muteWords, onCheckedChange = null)
            }
            if (custom.muteWords) {
                WordFilterDetails(custom.filters) { custom = PlaybackProfile.from(custom.adPolicy, true, it) }
            }
        }
        if (badge != ReadinessBadge.READY &&
            (profile.adPolicy != AdPolicyMode.OFF || (profile.muteWords && badge != ReadinessBadge.WORD_MUTE_READY))
        ) {
            Text(
                stringResource(R.string.profile_unchecked),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (pending != null) {
            Text(stringResource(R.string.profile_apply, stringResource(selection.label)), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProfileScope.entries.forEach { duration ->
                    if (duration != ProfileScope.PODCAST || canSaveForPodcast) {
                        FilledTonalButton(onClick = {
                            pending = null
                            onApply(duration, PlaybackProfile.from(profile.adPolicy, profile.muteWords, profile.filters))
                        }) {
                            Text(stringResource(scopeLabel(duration)))
                        }
                    }
                }
                TextButton(onClick = {
                    pending = null
                    custom = policy.profile
                }) { Text(stringResource(android.R.string.cancel)) }
            }
        } else {
            policy.scope?.let { active ->
                TextButton(onClick = { onApply(active, null) }) {
                    Text(stringResource(if (active == ProfileScope.PODCAST) R.string.profile_clear_podcast else R.string.profile_clear))
                }
            }
        }
    }
}
