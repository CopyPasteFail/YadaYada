package app.hushpod.ui.route.oobe

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.hushpod.R
import app.hushpod.api.apple.ApplePodcastClient
import app.hushpod.ui.dialog.CountryCodeSelectorDialog
import app.hushpod.ui.helper.LocalSettingsRepository
import app.hushpod.ui.vm.discover.Topics
import app.hushpod.utils.getCountryCode
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun SetupShowPicker(
    directory: ApplePodcastClient,
    selected: List<SetupShow>,
    onToggle: (SetupShow) -> Unit,
    onImport: () -> Unit,
    enabled: Boolean,
    permissions: LazyListScope.() -> Unit,
) {
    val context = LocalContext.current
    val settings = LocalSettingsRepository.current
    val defaultCountry = remember { getCountryCode(context) }
    val country by remember { settings.behavior.getDiscoverCountryCode(defaultCountry) }.collectAsState(null)
    val disabled by settings.privacy.disableApplePodcastsApi.collectAsState(null)
    val scope = rememberCoroutineScope()
    var chooseCountry by remember { mutableStateOf(false) }
    if (chooseCountry) {
        CountryCodeSelectorDialog(
            value = country ?: defaultCountry,
            onValueChange = { code ->
                chooseCountry = false
                scope.launch { settings.behavior.setDiscoverCountryCode(code) }
            },
            onDismiss = { chooseCountry = false },
        )
    }

    ShowPickerContent(
        country = country,
        disabled = disabled,
        selected = selected,
        onToggle = onToggle,
        onImport = onImport,
        onCountry = { chooseCountry = true },
        enabled = enabled,
        load = { region, topic, term ->
            val results =
                if (term.isEmpty()) {
                    directory.topPodcasts.load(region, genre = topic.genre)
                } else {
                    directory.search.search(term, region)
                }
            results.mapNotNull { it.setupShow(region) }.distinctBy { it.id }
        },
        permissions = permissions,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShowPickerContent(
    country: String?,
    disabled: Boolean?,
    selected: List<SetupShow>,
    onToggle: (SetupShow) -> Unit,
    onImport: () -> Unit,
    onCountry: () -> Unit,
    enabled: Boolean,
    load: suspend (String, Topics, String) -> List<SetupShow>,
    permissions: LazyListScope.() -> Unit,
) {
    val keyboardOpen = WindowInsets.isImeVisible
    val focus = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf<Topics?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    val charts = remember(country, disabled) { mutableStateMapOf<Topics, List<SetupShow>>() }
    val scroll = rememberLazyListState()
    var reviewing by rememberSaveable { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    val term = query.trim()
    val review = reviewing && selected.isNotEmpty()
    val isAddress = term.contains("://") || term.contains('@') || term.startsWith("www.", ignoreCase = true)
    val browse = !review && term.isEmpty() && topic == null && disabled == false
    val current = topic ?: Topics.ALL

    fun goBack() {
        focus.clearFocus()
        when {
            review -> reviewing = false
            query.isNotEmpty() -> query = ""
            else -> topic = null
        }
    }
    BackHandler(enabled && (review || query.isNotEmpty() || topic != null)) { goBack() }
    LaunchedEffect(topic, term, review, country) { scroll.scrollToItem(0) }

    suspend fun chart(
        region: String,
        category: Topics,
    ): List<SetupShow> = charts[category] ?: load(region, category, "").also { charts[category] = it }
    var results by remember(country, topic, term, retry, disabled) { mutableStateOf<List<SetupShow>?>(null) }
    var failed by remember(country, topic, term, retry, disabled) { mutableStateOf(false) }

    LaunchedEffect(country, disabled, topic, term, retry) {
        if (country == null || disabled != false || isAddress) return@LaunchedEffect
        if (term.isNotEmpty()) delay(500)
        try {
            results = if (term.isEmpty()) chart(country, current) else load(country, current, term)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }

    val shows =
        when {
            review -> selected
            disabled == true || (failed && term.isEmpty()) -> starterShows
            else -> results.orEmpty()
        }
    LazyColumn(
        state = scroll,
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            if (!keyboardOpen) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.oobe_shows_title),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f).oobeHeading(),
                    )
                    if (disabled == false && country != null) {
                        val changeCountry = stringResource(R.string.common_action_select_country_code)
                        TextButton(
                            onClick = onCountry,
                            enabled = enabled,
                            modifier = Modifier.semantics { contentDescription = changeCountry },
                        ) { Text(country) }
                    }
                }
            }
            if (disabled == false) {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        reviewing = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.shows_search)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon =
                        if (query.isEmpty()) {
                            null
                        } else {
                            {
                                IconButton(onClick = {
                                    query = ""
                                    reviewing = false
                                    focus.clearFocus()
                                }) {
                                    Icon(Icons.Rounded.Clear, stringResource(android.R.string.cancel))
                                }
                            }
                        },
                    singleLine = true,
                    enabled = enabled,
                    shape = RoundedCornerShape(20.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                )
            }
            if (!keyboardOpen) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onImport, enabled = enabled) {
                        Icon(Icons.Rounded.FileOpen, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.oobe_import_opml))
                    }
                    if (disabled == false && term.isEmpty() && !review) {
                        Box {
                            TextButton(onClick = { menuOpen = true }) {
                                Text(stringResource(R.string.shows_categories))
                                Icon(Icons.Rounded.ExpandMore, null)
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                Topics.entries.forEach { choice ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(choice.title)) },
                                        onClick = {
                                            menuOpen = false
                                            topic = choice
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (!keyboardOpen && (selected.isNotEmpty() || (topic != null && !review && term.isEmpty()))) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (topic != null && !review && term.isEmpty()) {
                        FilterChip(
                            selected = true,
                            onClick = { topic = null },
                            label = { Text(stringResource(current.title)) },
                            trailingIcon = { Icon(Icons.Rounded.Clear, stringResource(android.R.string.cancel), Modifier.size(18.dp)) },
                        )
                    }
                    if (selected.isNotEmpty()) {
                        FilterChip(
                            selected = review,
                            onClick = {
                                reviewing = !review
                                focus.clearFocus()
                            },
                            label = { Text(stringResource(R.string.shows_selected, selected.size)) },
                        )
                    }
                }
            }
            if (review) {
                Text(stringResource(R.string.oobe_shows_body), style = MaterialTheme.typography.bodySmall)
            } else {
                when {
                    disabled == true -> {
                        Text(stringResource(R.string.oobe_starter_title))
                    }

                    isAddress -> {
                        Text(stringResource(R.string.shows_query_hint))
                    }

                    failed -> {
                        Text(stringResource(R.string.shows_load_error))
                        TextButton(onClick = { retry++ }) { Text(stringResource(R.string.common_action_retry)) }
                        if (term.isEmpty()) Text(stringResource(R.string.oobe_starter_title))
                    }

                    results == null -> {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }

                    shows.isEmpty() -> {
                        Text(stringResource(R.string.route_podcast_search_empty_title))
                    }
                }
            }
        }
        if (browse && country != null && !failed && shows.isNotEmpty()) {
            items(listOf(Topics.ALL, Topics.NEWS, Topics.TECHNOLOGY), key = { it.name }) { category ->
                val entries = charts[category]
                LaunchedEffect(country, category) {
                    if (entries == null) {
                        try {
                            chart(country, category)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // A missing secondary chart must not hide a working directory.
                        }
                    }
                }
                if (!entries.isNullOrEmpty()) {
                    ChartRow(category, entries, selected, enabled, onToggle, onExpand = { topic = category })
                }
            }
        } else {
            items(shows, key = { it.id }) { show ->
                val checked = selected.any { it.id == show.id }
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .toggleable(checked, enabled = enabled, role = Role.Checkbox) {
                                focus.clearFocus()
                                if (review && selected.size == 1) reviewing = false
                                onToggle(show)
                            }.padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (show.artwork.startsWith("https://")) {
                        AsyncImage(show.artwork, null, Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(show.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(show.author, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Checkbox(checked, onCheckedChange = null)
                }
            }
        }
        if (!review && disabled == false && !failed && shows.isNotEmpty()) {
            item { Text(stringResource(R.string.badge_powered_by_apple_podcasts), style = MaterialTheme.typography.labelSmall) }
        }
        if (term.isEmpty() && !review && topic == null && !keyboardOpen) permissions()
    }
}

private val Topics.title get() = if (this == Topics.ALL) R.string.shows_popular else label

@Composable
private fun ChartRow(
    topic: Topics,
    shows: List<SetupShow>,
    selected: List<SetupShow>,
    enabled: Boolean,
    onToggle: (SetupShow) -> Unit,
    onExpand: () -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(topic.title), Modifier.weight(1f).oobeHeading(), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onExpand) { Text(stringResource(R.string.shows_more)) }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(shows.take(8), key = { it.id }) { show ->
                val checked = selected.any { it.id == show.id }
                Column(
                    Modifier
                        .width(88.dp)
                        .toggleable(checked, enabled = enabled, role = Role.Checkbox) { onToggle(show) },
                ) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp))) {
                        AsyncImage(show.artwork.takeIf { it.startsWith("https://") }, null, Modifier.fillMaxSize())
                        if (checked) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                                color = MaterialTheme.colorScheme.surface,
                            ) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Text(
                        show.title,
                        Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(show.author, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
