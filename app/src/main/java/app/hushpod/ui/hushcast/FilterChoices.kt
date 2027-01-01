package app.hushpod.ui.hushcast

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.hushpod.R
import app.hushpod.automute.dsp.AdAutoSkipScope
import app.hushpod.automute.dsp.AdPolicyMode

@StringRes
internal fun adPolicyLabel(mode: AdPolicyMode): Int =
    when (mode) {
        AdPolicyMode.AUTO_SKIP -> R.string.ad_policy_auto
        AdPolicyMode.MARK_ONLY -> R.string.ad_policy_manual
        AdPolicyMode.OFF -> R.string.oobe_level_off
    }

@Composable
internal fun AdPolicyChoices(
    selected: AdPolicyMode,
    onSelect: (AdPolicyMode) -> Unit,
) {
    FilterChoices(AdPolicyMode.entries, selected, onSelect, ::adPolicyLabel)
    val description =
        when (selected) {
            AdPolicyMode.AUTO_SKIP -> R.string.oobe_filter_ads_body
            AdPolicyMode.MARK_ONLY -> R.string.ad_policy_manual_body
            AdPolicyMode.OFF -> R.string.ad_policy_off_body
        }
    Text(
        text = stringResource(description),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun AdConfidenceChoices(
    selected: AdAutoSkipScope,
    onSelect: (AdAutoSkipScope) -> Unit,
) {
    FilterChoices(AdAutoSkipScope.entries, selected, onSelect) {
        when (it) {
            AdAutoSkipScope.HIGH_CONFIDENCE_ONLY -> R.string.confidence_high
            AdAutoSkipScope.MODERATE_AND_HIGH -> R.string.confidence_likely
            AdAutoSkipScope.ALL_DETECTED -> R.string.confidence_all
        }
    }
}

@Composable
internal fun <T> FilterChoices(
    options: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    label: (T) -> Int,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { option ->
            ToggleButton(
                checked = option == selected,
                onCheckedChange = { onSelect(option) },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.semantics { role = Role.RadioButton },
            ) {
                Text(stringResource(label(option)))
            }
        }
    }
}
