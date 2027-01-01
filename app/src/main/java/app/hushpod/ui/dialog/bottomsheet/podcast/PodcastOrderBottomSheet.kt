package app.hushpod.ui.dialog.bottomsheet.podcast

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.hushpod.R
import app.hushpod.api.db.dao.PodcastEpisodesOrder
import app.hushpod.api.db.dao.PodcastEpisodesOrderBy
import app.hushpod.ui.component.common.SheetOverscroll
import app.hushpod.ui.component.model.podcast.PodcastSearchFilterOrderBarState

private enum class OrderByItems(
    val icon: ImageVector,
    val label: Int,
    val orderBy: PodcastEpisodesOrderBy
) {
    DATE(
        icon = Icons.Rounded.AccessTime,
        label = R.string.orderby_date,
        orderBy = PodcastEpisodesOrderBy.DATE
    ),
    TITLE(
        icon = Icons.Rounded.SortByAlpha,
        label = R.string.orderby_title,
        orderBy = PodcastEpisodesOrderBy.TITLE
    ),
    DURATION(
        icon = Icons.Rounded.HourglassBottom,
        label = R.string.orderby_duration,
        orderBy = PodcastEpisodesOrderBy.DURATION
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PodcastOrderBottomSheet(
    state: PodcastSearchFilterOrderBarState,
    hasSeasons: Boolean,
    onDismiss: () -> Unit
) {
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismiss
    ) {
        SheetOverscroll {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
        ) {
            item(key = "sort_by") {
                Text(stringResource(R.string.common_order_by), style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
            }
            items(OrderByItems.entries.size) {
                val item = OrderByItems.entries[it]

                val isChecked = state.orderBy.value == item.orderBy

                SegmentedListItem(
                    checked = isChecked,
                    onCheckedChange = {
                        state.orderBy.value = item.orderBy
                    },

                    shapes = ListItemDefaults.segmentedShapes(
                        index = it,
                        count = OrderByItems.entries.size
                    ),

                    leadingContent = {
                        Icon(item.icon, stringResource(item.label))
                    },
                    trailingContent = {
                        Box(
                            Modifier.height(40.dp)
                        )

                        AnimatedVisibility(
                            visible = isChecked,
                            enter = app.hushpod.ui.theme.AppMotion.popIn(),
                            exit = app.hushpod.ui.theme.AppMotion.popOut()
                        ) {
                            IconButton(
                                onClick = {
                                    state.setOrder(
                                        when(state.order.value) {
                                            PodcastEpisodesOrder.ASCENDING -> PodcastEpisodesOrder.DESCENDING
                                            else -> PodcastEpisodesOrder.ASCENDING
                                        }
                                    )
                                }
                            ) {
                                AnimatedContent(
                                    transitionSpec = app.hushpod.ui.theme.AppMotion.contentSwap(),
                                    targetState = state.order.value
                                ) { order ->
                                    when(order) {
                                        PodcastEpisodesOrder.ASCENDING -> {
                                            Icon(
                                                Icons.Rounded.ArrowUpward,
                                                stringResource(R.string.common_ascending)
                                            )
                                        }

                                        PodcastEpisodesOrder.DESCENDING -> {
                                            Icon(
                                                Icons.Rounded.ArrowDownward,
                                                stringResource(R.string.common_descending)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                ) {
                    Text(stringResource(item.label))
                }
            }

            if (hasSeasons) {
                item(key = "group_by_season") {
                    SegmentedListItem(
                        checked = state.groupBySeason.value,
                        onCheckedChange = state::setGroupBySeason,
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                        trailingContent = { Switch(checked = state.groupBySeason.value, onCheckedChange = null) }
                    ) {
                        Text(stringResource(R.string.podcast_group_by_season))
                    }
                }
            }
            if (hasSeasons && state.groupBySeason.value) {
                item(key = "season_order") {
                    val seasonOrder = state.effectiveSeasonOrder
                    SegmentedListItem(
                        checked = state.seasonOrderOverride.value != null,
                        onCheckedChange = { state.toggleSeasonOrder() },
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                        leadingContent = {
                            Icon(
                                imageVector = when (seasonOrder) {
                                    PodcastEpisodesOrder.ASCENDING -> Icons.Rounded.ArrowUpward
                                    PodcastEpisodesOrder.DESCENDING -> Icons.Rounded.ArrowDownward
                                },
                                contentDescription = stringResource(R.string.podcast_season_order)
                            )
                        },
                        supportingContent = {
                            Text(
                                stringResource(
                                    when (seasonOrder) {
                                        PodcastEpisodesOrder.ASCENDING -> R.string.podcast_season_order_oldest
                                        PodcastEpisodesOrder.DESCENDING -> R.string.podcast_season_order_newest
                                    }
                                )
                            )
                        }
                    ) {
                        Text(stringResource(R.string.podcast_season_order))
                    }
                }
            }
        }
        }
    }
}