package app.hushpod.ui.dialog.bottomsheet.media

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.hushpod.R
import app.hushpod.automute.dsp.AdPolicyMode
import app.hushpod.automute.dsp.MuteActionMode
import app.hushpod.automute.dsp.ReadinessBadge
import app.hushpod.playback.PlaybackProfile
import app.hushpod.playback.ProfileScope
import app.hushpod.playback.ResolvedAudioPolicy
import app.hushpod.ui.hushcast.AdPolicyChoices
import app.hushpod.ui.route.oobe.WordFilterDetails

private enum class Preset(
    @param:StringRes val label: Int,
    @param:StringRes val detail: Int,
    val profile: PlaybackProfile?,
) {
    ORIGINAL(R.string.profile_original, R.string.profile_original_detail, PlaybackProfile.Original),
    ADS(R.string.ads_and_promos, R.string.profile_ads_detail, PlaybackProfile.AdsAndPromos),
    TONE(R.string.oobe_preset_tone_down, R.string.profile_tone_detail, PlaybackProfile.ToneItDown),
    FAMILY(R.string.oobe_preset_family, R.string.profile_family_detail, PlaybackProfile.Family),
    CUSTOM(R.string.profile_custom, R.string.profile_custom_detail, null),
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
    defaultStyle: MuteActionMode = MuteActionMode.HARD_SILENCE,
    onApply: (ProfileScope, PlaybackProfile?) -> Unit,
) {
    val effective =
        if (policy.wordMutingEnabled &&
            policy.profile.muteStyle == null
        ) {
            policy.profile.copy(muteStyle = defaultStyle)
        } else {
            policy.profile
        }
    val current = Preset.entries.firstOrNull { it.profile == effective } ?: Preset.CUSTOM
    var expanded by remember(policy.episodeId, policy.profile, policy.scope) { mutableStateOf(false) }
    var pending by remember(policy.episodeId, policy.profile, policy.scope) { mutableStateOf<Preset?>(null) }
    var custom by remember(policy.episodeId, policy.profile, policy.scope) { mutableStateOf(policy.profile.copy(muteStyle = null)) }
    val selection = pending ?: current
    val profile = selection.profile ?: custom
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (pending == null) {
            val state = stringResource(if (expanded) R.string.playback_a11y_expanded else R.string.playback_a11y_collapsed)
            Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceContainerHigh) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { expanded = !expanded }
                        .semantics { stateDescription = state }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Shield, null, tint = colors.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(current.label), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(scopeLabel(policy.scope)),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = colors.primary)
                }
            }
            if (expanded) {
                for (choice in Preset.entries) {
                    val active = choice == current
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (active) colors.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent,
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) {
                                    pending = choice
                                    expanded = false
                                }.semantics { selected = active }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(choice.label), style = MaterialTheme.typography.titleSmall)
                                Text(stringResource(choice.detail), style = MaterialTheme.typography.bodySmall)
                            }
                            if (active) Icon(Icons.Rounded.Check, null)
                        }
                    }
                }
            }
        } else {
            Text(stringResource(selection.label), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(selection.detail), style = MaterialTheme.typography.bodySmall)
        }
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
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ProfileScope.entries.forEach { duration ->
                    if (duration != ProfileScope.PODCAST || canSaveForPodcast) {
                        FilledTonalButton(modifier = Modifier.fillMaxWidth(), onClick = {
                            pending = null
                            onApply(duration, PlaybackProfile.from(profile.adPolicy, profile.muteWords, profile.filters, profile.muteStyle))
                        }) {
                            Text(stringResource(scopeLabel(duration)))
                        }
                    }
                }
                TextButton(modifier = Modifier.fillMaxWidth(), onClick = {
                    pending = null
                    custom = policy.profile.copy(muteStyle = null)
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
