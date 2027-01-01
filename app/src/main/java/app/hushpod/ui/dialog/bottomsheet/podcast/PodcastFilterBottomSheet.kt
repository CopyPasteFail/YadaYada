package app.hushpod.ui.dialog.bottomsheet.podcast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.hushpod.R
import app.hushpod.api.db.dao.EpisodeFilters
import app.hushpod.api.db.dao.EpisodePlayback
import app.hushpod.ui.component.common.SheetOverscroll
import app.hushpod.ui.component.model.podcast.PodcastSearchFilterOrderBarState

private val EpisodePlayback.label
    get() = when (this) {
        EpisodePlayback.UNPLAYED -> R.string.episodes_unplayed
        EpisodePlayback.IN_PROGRESS -> R.string.episodes_in_progress
        EpisodePlayback.PLAYED -> R.string.common_state_played
    }

@Composable
internal fun filterSummary(filters: EpisodeFilters): String {
    val statuses = EpisodePlayback.entries.filter { it in filters.playback }.map { stringResource(it.label) }
    return listOfNotNull(
        when (statuses.size) {
            1 -> statuses.first()
            2 -> stringResource(R.string.episodes_either, statuses[0], statuses[1])
            else -> null
        },
        filters.downloaded?.let { stringResource(if (it) R.string.filter_downloaded else R.string.filter_downloaded_inverted) },
        filters.favorite?.let { stringResource(if (it) R.string.filter_favorite else R.string.filter_favorite_inverted) },
        filters.new?.let { stringResource(if (it) R.string.filter_new else R.string.filter_new_inverted) }
    ).joinToString(" · ")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PodcastFilterBottomSheet(
    state: PodcastSearchFilterOrderBarState,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf(state.filters) }
    ModalBottomSheet(
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        onDismissRequest = onDismiss
    ) {
        SheetOverscroll {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.episodes_filter_title),
                        Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(onClick = { draft = EpisodeFilters() }, enabled = draft != EpisodeFilters()) {
                        Text(stringResource(R.string.episodes_reset))
                    }
                }
                Column {
                    FilterHeading(R.string.route_settings_playback)
                    Text(
                        stringResource(R.string.episodes_match_any),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        maxItemsInEachRow = 2
                    ) {
                        for (status in listOf(null) + EpisodePlayback.entries) {
                            ToggleButton(
                                checked = if (status == null) draft.playback.isEmpty() else status in draft.playback,
                                onCheckedChange = {
                                    draft = if (status == null) draft.copy(playback = emptySet()) else draft.toggle(status)
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text(stringResource(status?.label ?: R.string.topic_all), textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
                FilterGroup(R.string.filter_downloaded, draft.downloaded) {
                    draft = draft.copy(downloaded = it)
                }
                FilterGroup(R.string.filter_favorite, draft.favorite) {
                    draft = draft.copy(favorite = it)
                }
                FilterGroup(R.string.filter_new, draft.new) {
                    draft = draft.copy(new = it)
                }
            }
        }
        Button(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            onClick = {
                state.filters = draft
                onDismiss()
            }
        ) {
            Text(stringResource(R.string.episodes_apply))
        }
    }
}

@Composable
private fun FilterHeading(label: Int) {
    Text(stringResource(label), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
}

@Composable
private fun FilterGroup(title: Int, selection: Boolean?, onSelect: (Boolean?) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        maxItemsInEachRow = if (LocalDensity.current.fontScale > 1.3f) 1 else 2,
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        FilterHeading(title)
        val group = stringResource(title)
        FlowRow(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (choice in listOf(null, true, false)) {
                ToggleButton(
                    checked = selection == choice,
                    onCheckedChange = { onSelect(choice) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.semantics {
                        role = Role.RadioButton
                        contentDescription = group
                    }
                ) {
                    val label = when (choice) {
                        null -> R.string.episodes_any
                        true -> R.string.common_action_yes
                        false -> R.string.episodes_no
                    }
                    Text(stringResource(label))
                }
            }
        }
    }
}
