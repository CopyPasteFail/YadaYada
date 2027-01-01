package app.hushpod.ui.component.model.podcast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.hushpod.R
import app.hushpod.api.db.dao.EpisodeFilters
import app.hushpod.api.db.dao.PodcastEpisodesOrder
import app.hushpod.api.db.dao.PodcastEpisodesOrderBy
import app.hushpod.ui.dialog.bottomsheet.podcast.PodcastFilterBottomSheet
import app.hushpod.ui.dialog.bottomsheet.podcast.PodcastOrderBottomSheet
import app.hushpod.ui.dialog.bottomsheet.podcast.filterSummary

class PodcastSearchFilterOrderBarState(
    isSerial: Boolean = false,
    defaults: app.hushpod.EpisodeListDefaults = app.hushpod.EpisodeListDefaults()
) {

    /**
     * The show is `itunes:type` "serial": read oldest first, grouped by season when it has
     * seasons (unless the user turned off serial defaults in Settings).  It can become true after
     * the page opened, when a refresh brings the metadata.
     */
    var isSerial by mutableStateOf(isSerial)
        private set

    private var defaults by mutableStateOf(defaults)

    val defaultOrder: PodcastEpisodesOrder
        get() = if (isSerial && defaults.serialDefaults) {
            PodcastEpisodesOrder.ASCENDING
        } else {
            defaults.order
        }

    val searchQuery = mutableStateOf("")
    var searching by mutableStateOf(false)

    var filters by mutableStateOf(EpisodeFilters())
    val hasFilters get() = filters != EpisodeFilters()

    fun showAllEpisodes() {
        searching = false
        searchQuery.value = ""
        filters = EpisodeFilters()
    }

    val orderBy = mutableStateOf(PodcastEpisodesOrderBy.DATE)
    val order = mutableStateOf(defaultOrder)
    val groupBySeason = mutableStateOf(false)
    val seasonOrderOverride = mutableStateOf<PodcastEpisodesOrder?>(null)

    private var defaultGroupBySeason by mutableStateOf(false)
    private var groupBySeasonChanged = false
    private var orderChanged = false
    private var hasSeasons = false

    val effectiveSeasonOrder: PodcastEpisodesOrder
        get() = seasonOrderOverride.value ?: when (defaults.seasonOrder) {
            app.hushpod.api.db.dao.SeasonOrder.DESCENDING -> PodcastEpisodesOrder.DESCENDING
            app.hushpod.api.db.dao.SeasonOrder.ASCENDING -> PodcastEpisodesOrder.ASCENDING
            app.hushpod.api.db.dao.SeasonOrder.MATCH_EPISODE -> order.value
        }

    fun setOrder(newOrder: PodcastEpisodesOrder) {
        orderChanged = true
        order.value = newOrder
    }

    fun toggleSeasonOrder() {
        val next = when (effectiveSeasonOrder) {
            PodcastEpisodesOrder.ASCENDING -> PodcastEpisodesOrder.DESCENDING
            PodcastEpisodesOrder.DESCENDING -> PodcastEpisodesOrder.ASCENDING
        }
        seasonOrderOverride.value = next
    }

    /** The "Group by season" setting.  After this, the automatic default leaves grouping alone. */
    fun setGroupBySeason(enabled: Boolean) {
        groupBySeasonChanged = true
        groupBySeason.value = enabled
    }

    /** Apply updated global defaults from Settings without overriding user choices in this session. */
    fun applyDefaults(newDefaults: app.hushpod.EpisodeListDefaults) {
        val prevDefaultOrder = defaultOrder
        defaults = newDefaults
        if (!orderChanged && orderBy.value == PodcastEpisodesOrderBy.DATE && order.value == prevDefaultOrder) {
            order.value = defaultOrder
        }
        if (hasSeasons) {
            val shouldGroup = newDefaults.groupBySeason || (isSerial && newDefaults.serialDefaults)
            defaultGroupBySeason = shouldGroup
            if (!groupBySeasonChanged) groupBySeason.value = shouldGroup
        }
    }

    /** The show turned out to be serial: oldest first, unless the order was already changed or serial defaults are off. */
    fun applySerialDefault() {
        if (isSerial) return
        val prevDefaultOrder = defaultOrder
        val orderUnchanged = !orderChanged &&
            orderBy.value == PodcastEpisodesOrderBy.DATE &&
            order.value == prevDefaultOrder
        isSerial = true
        if (orderUnchanged && defaults.serialDefaults) {
            order.value = PodcastEpisodesOrder.ASCENDING
        }
    }

    /** A show with seasons (serial or global group-by-season default): group by season, unless the user already chose. */
    fun applySeasonGroupingDefault() {
        hasSeasons = true
        val shouldGroup = defaults.groupBySeason || (isSerial && defaults.serialDefaults)
        defaultGroupBySeason = shouldGroup
        if (!groupBySeasonChanged) groupBySeason.value = shouldGroup
    }

    val hasCustomOrder: Boolean
        get() = orderBy.value != PodcastEpisodesOrderBy.DATE ||
            order.value != defaultOrder || groupBySeason.value != defaultGroupBySeason ||
            (groupBySeason.value && seasonOrderOverride.value != null)
}

@Composable
fun PodcastSearchFilterOrderBar(
    modifier: Modifier = Modifier,
    state: PodcastSearchFilterOrderBarState,
    hasSeasons: Boolean
) {
    var filtering by remember { mutableStateOf(false) }
    var sorting by remember { mutableStateOf(false) }
    var requestFocus by remember { mutableStateOf(false) }
    var query by state.searchQuery
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    val colors = MaterialTheme.colorScheme

    Column(modifier) {
        Surface(shape = RoundedCornerShape(24.dp), color = colors.surface) {
            Row(
                Modifier.fillMaxWidth().padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EpisodeAction(Modifier.weight(1f), Icons.Rounded.Search, stringResource(R.string.common_search), state.searching) {
                    state.searching = true
                    requestFocus = true
                }
                EpisodeAction(Modifier.weight(1f), Icons.Rounded.FilterAlt, stringResource(R.string.common_filter), state.hasFilters) {
                    focus.clearFocus()
                    filtering = true
                }
                EpisodeAction(Modifier.weight(1f), Icons.AutoMirrored.Rounded.Sort, stringResource(R.string.episodes_sort), state.hasCustomOrder) {
                    focus.clearFocus()
                    sorting = true
                }
            }
        }
        if (state.searching) {
            TextField(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).focusRequester(requester).clip(CircleShape),
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.episodes_search)) },
                trailingIcon = {
                    IconButton(onClick = {
                        query = ""
                        state.searching = false
                        focus.clearFocus()
                    }) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.episodes_clear_search))
                    }
                },
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() })
            )
            LaunchedEffect(requestFocus) {
                if (requestFocus) {
                    requester.requestFocus()
                    requestFocus = false
                }
            }
        }
        if (state.hasFilters) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = filterSummary(state.filters),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { state.filters = EpisodeFilters() }) {
                    Text(stringResource(R.string.episodes_clear))
                }
            }
        }
    }

    if (filtering) PodcastFilterBottomSheet(state) { filtering = false }
    if (sorting) PodcastOrderBottomSheet(state, hasSeasons) { sorting = false }
}

@Composable
private fun EpisodeAction(
    modifier: Modifier,
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.semantics { selected = active },
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (active) colors.primary else colors.surface,
        contentColor = if (active) colors.onPrimary else colors.primary
    ) {
        FlowRow(
            Modifier.heightIn(min = 48.dp).padding(horizontal = 4.dp, vertical = 4.dp),
            maxItemsInEachRow = if (LocalDensity.current.fontScale > 1.3f) 1 else 2,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.Center,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}
