package app.hushpod.ui.hushcast

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hushpod.R
import app.hushpod.SettingsRepository
import app.hushpod.automute.dsp.AdAutoSkipScope
import app.hushpod.automute.dsp.AdSkipDefaults
import app.hushpod.automute.dsp.AdWindow
import app.hushpod.automute.dsp.SkipAwareSeekCalculator
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val categoryLabels =
    mapOf(
        "sponsor_ad" to R.string.skip_sponsors,
        "house_promo" to R.string.skip_promos,
        "membership_pitch" to R.string.skip_memberships,
        "boilerplate" to R.string.skip_intros,
    )

@Composable
internal fun AutomaticSkips(
    repository: SettingsRepository,
    origin: String = "",
    show: String = "",
    episode: List<AdWindow>? = null,
) {
    val scope = rememberCoroutineScope()
    val settings = repository.hushCast
    val minimum by settings.adAutoSkipScope.collectAsStateWithLifecycle(AdSkipDefaults.scope)
    val defaults by settings.adAutoSkipClasses.collectAsStateWithLifecycle(AdSkipDefaults.categories)
    val override by remember(origin) {
        if (origin.isBlank()) flowOf(null) else settings.podcastAutoSkipClasses(origin)
    }.collectAsStateWithLifecycle(null)
    AutomaticSkipControls(
        minimum = minimum,
        categories = override ?: defaults,
        show = show,
        episode = episode,
        thisShowOnly = override != null,
        onMinimum = { scope.launch { settings.setAdAutoSkipScope(it) } },
        onCategory = { category, enabled ->
            scope.launch { settings.setAutoSkipCategory(origin.takeIf { override != null }, category, enabled) }
        },
        onOverride =
            if (origin.isBlank()) {
                null
            } else {
                { enabled ->
                    scope.launch { settings.setPodcastAutoSkipClasses(origin, defaults.takeIf { enabled }) }
                }
            },
    )
}

@Composable
internal fun AutomaticSkipControls(
    minimum: AdAutoSkipScope,
    categories: Set<String>,
    onMinimum: (AdAutoSkipScope) -> Unit,
    onCategory: (String, Boolean) -> Unit,
    thisShowOnly: Boolean = false,
    onOverride: ((Boolean) -> Unit)? = null,
    show: String = "",
    episode: List<AdWindow>? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    // Preview while dragging. Only commit on release so a passing stop cannot seek the player.
    val stops = AdAutoSkipScope.entries
    val slider = remember(minimum) { SliderState(minimum.ordinal.toFloat(), stops.size - 2, 0f..stops.lastIndex.toFloat()) }
    val draft = stops[slider.value.roundToInt()]
    val title = stringResource(R.string.confidence_minimum)
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Column(Modifier.fillMaxWidth()) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.automatic_skips), style = type.titleMedium)
            Text(stringResource(R.string.skip_all_shows), color = colors.onSurfaceVariant, style = type.bodySmall)
        }
        Text(title, Modifier.padding(top = 12.dp), style = type.labelLarge)
        Slider(
            state = slider,
            onValueChange = { slider.value = it },
            onValueChangeFinished = {
                val choice = stops[slider.value.roundToInt()]
                if (choice != minimum) onMinimum(choice)
            },
            modifier =
                Modifier.fillMaxWidth().padding(horizontal = 12.dp).semantics {
                    contentDescription = title
                    stateDescription = "${draft.percent}%"
                },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (stop in stops) {
                val selected = stop == draft
                Text(
                    text = "${stop.percent}%",
                    modifier = Modifier.width(44.dp),
                    textAlign = TextAlign.Center,
                    style = type.bodySmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) colors.primary else colors.onSurfaceVariant,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.skip_more), style = type.labelLarge)
            Text(stringResource(R.string.skip_fewer), style = type.labelLarge)
        }
        Text(
            stringResource(if (categories.isEmpty()) R.string.skip_choose_categories else R.string.confidence_hint),
            Modifier.padding(vertical = 10.dp),
            color = colors.onSurfaceVariant,
            style = type.bodySmall,
        )
        HorizontalDivider()
        Disclosure(expanded, { expanded = !expanded }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (thisShowOnly) R.string.skip_show_categories else R.string.skip_categories),
                    Modifier.weight(1f),
                    style = type.titleSmall,
                )
                Text(
                    stringResource(R.string.skip_category_count, categoryLabels.keys.count { it in categories }, categoryLabels.size),
                    style = type.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        if (expanded) {
            if (onOverride != null) {
                CategorySwitch(stringResource(R.string.skip_this_show), thisShowOnly, onOverride)
                HorizontalDivider()
            }
            for ((key, label) in categoryLabels) {
                CategorySwitch(stringResource(label), key in categories) { onCategory(key, it) }
            }
        }
        if (episode != null) EpisodePreview(show, episode, draft, categories)
    }
}

@Composable
private fun CategorySwitch(
    label: String,
    checked: Boolean,
    change: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun Disclosure(
    expanded: Boolean,
    toggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = stringResource(if (expanded) R.string.playback_a11y_expanded else R.string.playback_a11y_collapsed)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = toggle)
            .semantics { stateDescription = state },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp), content = content)
        Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun EpisodePreview(
    show: String,
    episode: List<AdWindow>,
    minimum: AdAutoSkipScope,
    categories: Set<String>,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val skipped = episode.filter { minimum.includes(it, categories) }
    val ranges = skipped.map { SkipAwareSeekCalculator.SkipRange(it.startMs, it.endMs) }
    val duration = SkipAwareSeekCalculator.mergeRanges(ranges).sumOf { it.endMs - it.startMs }
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        shape = MaterialTheme.shapes.large,
        color = colors.secondaryContainer,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Disclosure(expanded, { expanded = !expanded }) {
                Text(
                    listOf(show, stringResource(R.string.skip_preview)).filter { it.isNotBlank() }.joinToString(" · "),
                    style = type.labelMedium,
                    color = colors.primary,
                )
                Text(
                    if (skipped.isEmpty()) {
                        stringResource(R.string.skip_none)
                    } else {
                        pluralStringResource(
                            R.plurals.skip_preview_count,
                            skipped.size,
                            skipped.size,
                            DateUtils.formatElapsedTime((duration + 500) / 1000),
                        )
                    },
                    style = type.titleSmall,
                )
            }
            if (expanded) {
                for (ad in episode) {
                    HorizontalDivider()
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(DateUtils.formatElapsedTime(ad.startMs / 1000), style = type.bodySmall)
                        Column(Modifier.weight(1f)) {
                            Text(categoryLabels[ad.adClass]?.let { stringResource(it) } ?: ad.label, style = type.bodySmall)
                            val score = "%.1f%%".format(LocalLocale.current.platformLocale, ad.confidence * 100)
                            Text(
                                if (ad.adClass in categories) score else stringResource(R.string.skip_category_off, score),
                                style = type.labelSmall,
                            )
                        }
                        val skip = minimum.includes(ad, categories)
                        Text(
                            stringResource(if (skip) R.string.oobe_mute_skip else R.string.skip_play),
                            style = type.labelMedium,
                            color = if (skip) colors.primary else colors.onSecondaryContainer,
                        )
                    }
                }
            }
        }
    }
}
