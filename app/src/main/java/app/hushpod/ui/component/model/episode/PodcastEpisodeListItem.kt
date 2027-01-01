package app.hushpod.ui.component.model.episode

import app.hushpod.ui.theme.expressiveMenuShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Timelapse
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hushpod.automute.dsp.ReadinessBadge
import app.hushpod.automute.storage.AutoMuteDatabase
import app.hushpod.R
import app.hushpod.api.db.model.PodcastEpisodeBundle
import app.hushpod.api.db.model.PodcastEpisodeDownloadState
import app.hushpod.api.download.DownloadTracker
import app.hushpod.manager.DownloadManager
import app.hushpod.ui.dialog.ShimmerAsyncImage
import app.hushpod.ui.formatPubDate
import kotlinx.coroutines.launch
import app.hushpod.ui.theme.Typography
import app.hushpod.ui.vm.MediaPlayerViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
@Composable
fun PodcastEpisodeListItem(
    modifier: Modifier = Modifier,
    bundle: PodcastEpisodeBundle,
    overlineText: String = LocalContext.current.let { ctx ->
        remember(bundle.episode.pubDate) {
            formatPubDate(ctx, bundle.episode.pubDate)
        }
    },
    titleText: String = bundle.episode.title,
    descriptionText: String = bundle.episode.description,
    leadingContent: @Composable (() -> Unit)? = null,
    supportingContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable () -> Unit = { },
    index: Int = 0,
    count: Int = 0,
    isSelected: Boolean = false,
    showArtwork: Boolean = true,
    /** S7: from the list's one Set of queued ids.  Null looks it up here. */
    inQueue: Boolean? = null,
    /** S7: pass the list's player view model so each row doesn't look it up. */
    playerVm: MediaPlayerViewModel? = null,
    onLongClick: (() -> Unit)? = null,
    onBeforePlay: (suspend () -> Unit)? = null,
    colors: ListItemColors = ListItemDefaults.segmentedColors(),
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val db = app.hushpod.ui.helper.LocalDatabase.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val playerVm = playerVm ?: viewModel<MediaPlayerViewModel>()
    val autoMuteDb = remember(context) { AutoMuteDatabase.getInstance(context) }
    val analysisStatus by remember(bundle.episode.id, autoMuteDb) {
        autoMuteDb.statusMapFlow
            .map { it[bundle.episode.id] }
            .distinctUntilChanged()
    }.collectAsState(initial = null)
    val downloadProgress by remember(bundle.episode.id) {
        DownloadTracker.progress
            .map { it[bundle.episode.id] }
            .distinctUntilChanged()
    }.collectAsState(initial = null)
    val readinessBadge = remember(analysisStatus?.badge) {
        runCatching {
            analysisStatus?.badge?.let { ReadinessBadge.valueOf(it) }
        }.getOrNull() ?: ReadinessBadge.NOT_PROCESSED
    }

    val isPlayed = bundle.playState?.played == true
    val durationSec = bundle.episode.duration
    val progressSec = bundle.playState?.state ?: 0
    val hasProgress = !isPlayed && progressSec > 0
    val progressFraction = if (hasProgress && durationSec > 0) {
        (progressSec.toFloat() / durationSec.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val durationLabel = remember(durationSec, progressSec, isPlayed) {
        formatPocketCastsDuration(
            durationSec = durationSec,
            progressSec = progressSec,
            isPlayed = isPlayed
        )
    }

    val formattedDuration = if (hasProgress && durationLabel.isNotEmpty()) {
        stringResource(R.string.format_play_time_left, durationLabel)
    } else durationLabel

    // Item 2: a download waiting in the "Download removed · Undo" window already looks removed.
    val removalPending = bundle.episode.id in app.hushpod.ui.component.common.swipeable.PendingDownloadDeletes.hiddenIds
    val isDownloaded = !removalPending && bundle.download?.state == PodcastEpisodeDownloadState.DOWNLOADED.value
    val isDownloading = !removalPending && bundle.download?.state == PodcastEpisodeDownloadState.DOWNLOADING.value
    val isFailed = !removalPending && bundle.download?.state == PodcastEpisodeDownloadState.FAILED.value
    val isProcessed = readinessBadge == ReadinessBadge.READY || readinessBadge == ReadinessBadge.WORD_MUTE_READY
    val isAnalyzing = readinessBadge == ReadinessBadge.ANALYZING
    val isInQueue = inQueue ?: playerVm.queue.contains(bundle.episode.id)
    // S7: derived per row, so play/pause elsewhere only recomposes the row it concerns.
    val isCurrentlyEpisode by remember(playerVm, bundle.episode.id) {
        androidx.compose.runtime.derivedStateOf { playerVm.metadataEpisodeId == bundle.episode.id }
    }
    val isActivelyPlaying by remember(playerVm, bundle.episode.id) {
        androidx.compose.runtime.derivedStateOf {
            playerVm.metadataEpisodeId == bundle.episode.id && playerVm.isPlaying
        }
    }

    val shape = episodeRowShape(index = index, count = count)

    // D1: one spoken summary of the row's state, e.g. "Played, downloaded, Yada Yada ready".
    val stateSummary = episodeRowStateDescription(
        isPlayed = isPlayed,
        hasProgress = hasProgress,
        isInQueue = isInQueue,
        isDownloaded = isDownloaded,
        isDownloading = isDownloading,
        downloadFailed = isFailed,
        isProcessed = isProcessed,
        isAnalyzing = isAnalyzing,
        isPlayingNow = isActivelyPlaying
    )
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        colors.containerColor
    }

    var showContextMenu by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    val clickModifier = if (onLongClick != null) {
        Modifier
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Select episode") {
                        onLongClick()
                        true
                    },
                    CustomAccessibilityAction("Play next") {
                        playerVm.playNext(context, bundle)
                        true
                    },
                    CustomAccessibilityAction("Play last") {
                        playerVm.enqueue(context, bundle)
                        true
                    }
                )
            }
    } else {
        Modifier
            .combinedClickable(
                onClick = onClick,
                onLongClick = { showContextMenu = true }
            )
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Play next") {
                        playerVm.playNext(context, bundle)
                        true
                    },
                    CustomAccessibilityAction("Play last") {
                        playerVm.enqueue(context, bundle)
                        true
                    }
                )
            }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        androidx.compose.material3.DropdownMenu(
            shape = expressiveMenuShape,
            expanded = showContextMenu,
            onDismissRequest = { showContextMenu = false }
        ) {
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("Play next") },
                onClick = {
                    showContextMenu = false
                    playerVm.playNext(context, bundle)
                }
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("Play last") },
                onClick = {
                    showContextMenu = false
                    playerVm.enqueue(context, bundle)
                }
            )
            if (!isDownloaded && !isDownloading) {
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text("Download") },
                    onClick = {
                        showContextMenu = false
                        scope.launch {
                            DownloadManager.downloadEpisode(context, db, bundle.episode.id)
                        }
                    }
                )
            }
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(if (isPlayed) "Mark as unplayed" else "Mark as played") },
                onClick = {
                    showContextMenu = false
                    scope.launch {
                        db.podcastEpisodePlayStates().savePlayed(bundle.episode.id, !isPlayed)
                        if (!isPlayed) {
                            playerVm.removeEpisodeFromPlaybackAndQueue(bundle.episode.id)
                        }
                    }
                }
            )
        }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(clickModifier)
            .semantics {
                stateDescription = stateSummary
                if (onLongClick != null) selected = isSelected
            },
        shape = shape,
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isSelected) {
                Box(
                    modifier = Modifier.size(52.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            } else if (leadingContent != null) {
                leadingContent()
            } else if (showArtwork) {
                ShimmerAsyncImage(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    model = bundle.episode.imageUrl,
                    contentScale = ContentScale.Crop,
                    contentDescription = stringResource(R.string.common_cover_image),
                    targetSizePx = 128
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                FlowRow(
                    itemVerticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (bundle.episode.new && !isPlayed) {
                        Text(
                            text = stringResource(R.string.common_new_uppercase),
                            style = Typography.labelSmallEmphasized,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
                    val epTypeLabel = when (bundle.episode.episodeType) {
                        "trailer" -> stringResource(R.string.episode_type_trailer).uppercase(locale)
                        "bonus" -> stringResource(R.string.episode_type_bonus).uppercase(locale)
                        else -> null
                    }
                    if (epTypeLabel != null) {
                        Text(
                            text = epTypeLabel,
                            style = Typography.labelSmallEmphasized,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    val episodeNumberLabel = bundle.episode.episodeNumber?.takeIf { it > 0 }?.let {
                        stringResource(R.string.episode_number_short, it)
                    }
                    val formattedOverline = buildString {
                        episodeNumberLabel?.let { append(it).append(" · ") }
                        append(overlineText)
                    }

                    Text(
                        text = formattedOverline.uppercase(locale),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (formattedDuration.isNotEmpty()) {
                        Text(
                            text = formattedDuration,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isInQueue) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                            contentDescription = "In Up Next",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (isProcessed) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Yada Yada ready",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (bundle.episode.explicit) {
                        app.hushpod.ui.component.model.podcast.ExplicitBadge()
                    }
                }

                Text(
                    text = titleText,
                    maxLines = if (showArtwork) 2 else 3,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isPlayed) FontWeight.Normal else FontWeight.SemiBold,
                    color = if (isPlayed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    EpisodeStatus(isPlayed, hasProgress, isActivelyPlaying, isDownloaded)
                    when {
                        isDownloading -> {
                            val progress = downloadProgress
                            val text = when {
                                progress != null && progress.totalBytes > 0 -> stringResource(R.string.episodes_download_percent, progress.percent)
                                !progress?.sourceLabel.isNullOrBlank() -> progress.sourceLabel
                                else -> stringResource(R.string.common_downloading)
                            }
                            StatusLabel(text, highlighted = true)
                        }
                        isAnalyzing -> {
                            StatusLabel(
                                stringResource(R.string.episodes_processing_percent, analysisStatus?.progressPercent ?: 0),
                                highlighted = true
                            )
                        }
                        isFailed -> {
                            Surface(
                                onClick = {
                                    scope.launch {
                                        DownloadManager.downloadEpisode(context, db, bundle.episode.id)
                                    }
                                },
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.common_action_retry),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                    trailingContent()
                }

                supportingContent?.invoke()
            }

            // Right: circular play/pause/replay button with progress ring
            Box(
                modifier = Modifier.size(38.dp),
                contentAlignment = Alignment.Center
            ) {
                if (hasProgress && durationSec > 0 && !isActivelyPlaying) {
                    CircularProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier.size(38.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
                Surface(
                    onClick = {
                        if (!isCurrentlyEpisode) {
                            if (onBeforePlay != null) {
                                scope.launch {
                                    onBeforePlay()
                                    playerVm.play(context, bundle)
                                }
                            } else {
                                playerVm.play(context, bundle)
                            }
                        } else if (playerVm.isPlaying) {
                            playerVm.pause()
                        } else if (playerVm.canResumeCurrentEpisode) {
                            playerVm.play()
                        } else {
                            if (onBeforePlay != null) {
                                scope.launch {
                                    onBeforePlay()
                                    playerVm.play(context, bundle)
                                }
                            } else {
                                playerVm.play(context, bundle)
                            }
                        }
                    },
                    shape = if (isActivelyPlaying) RoundedCornerShape(10.dp) else CircleShape,
                    color = when {
                        isActivelyPlaying -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.primaryContainer
                    },
                    border = if (!hasProgress || durationSec <= 0 || isActivelyPlaying) {
                        BorderStroke(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else null,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                isActivelyPlaying -> Icons.Rounded.Pause
                                isPlayed -> Icons.Rounded.Replay
                                else -> Icons.Rounded.PlayArrow
                            },
                            contentDescription = when {
                                isActivelyPlaying -> "Pause"
                                isPlayed -> "Replay"
                                else -> "Play"
                            },
                            tint = when {
                                isActivelyPlaying -> MaterialTheme.colorScheme.onPrimary
                                else -> MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
internal fun EpisodeStatus(isPlayed: Boolean, hasProgress: Boolean, isPlaying: Boolean, isDownloaded: Boolean) {
    when {
        isPlaying -> StatusLabel(stringResource(R.string.episodes_playing), Icons.Rounded.PlayArrow, highlighted = true)
        isPlayed -> StatusLabel(stringResource(R.string.common_state_played), Icons.Rounded.CheckCircle)
        hasProgress -> StatusLabel(stringResource(R.string.episodes_in_progress), Icons.Rounded.Timelapse, highlighted = true)
        else -> StatusLabel(stringResource(R.string.episodes_unplayed))
    }
    if (isDownloaded) {
        StatusLabel(stringResource(R.string.common_downloaded), Icons.Rounded.DownloadForOffline, highlighted = true)
    }
}

@Composable
private fun StatusLabel(text: String, icon: ImageVector? = null, highlighted: Boolean = false) {
    val color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(15.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

/**
 * The row's outline: one rounded card when it's alone, otherwise its slot in the segmented
 * group.  M11: swipe rows pass the same shape to [app.hushpod.ui.component.common.swipeable.SwipeableItem]
 * so the action tray behind the row has matching corners.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun episodeRowShape(index: Int, count: Int): androidx.compose.ui.graphics.Shape =
    if (count <= 1) {
        RoundedCornerShape(16.dp)
    } else {
        ListItemDefaults.segmentedShapes(index = index, count = count).shape
    }

/** D1: what TalkBack says about an episode row's state, most important first. */
fun episodeRowStateDescription(
    isPlayed: Boolean,
    hasProgress: Boolean,
    isInQueue: Boolean,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    downloadFailed: Boolean,
    isProcessed: Boolean,
    isAnalyzing: Boolean,
    isPlayingNow: Boolean
): String {
    val parts = ArrayList<String>(5)
    when {
        isPlayingNow -> parts += "Playing"
        isPlayed -> parts += "Played"
        hasProgress -> parts += "In progress"
        else -> parts += "Unplayed"
    }
    if (isInQueue) parts += "in Up Next"
    when {
        isDownloading -> parts += "downloading"
        downloadFailed -> parts += "download failed"
        isDownloaded -> parts += "downloaded"
    }
    when {
        isAnalyzing -> parts += "Yada Yada processing"
        isProcessed -> parts += "Yada Yada ready"
    }
    return parts.joinToString(", ")
}

private fun formatPocketCastsDuration(
    durationSec: Int,
    progressSec: Int,
    isPlayed: Boolean
): String {
    if (durationSec <= 0) return ""
    val remainingSec = if (!isPlayed && progressSec > 0) {
        (durationSec - progressSec).coerceAtLeast(60)
    } else {
        durationSec
    }
    val totalMin = (remainingSec / 60).coerceAtLeast(1)
    val hours = totalMin / 60
    val mins = totalMin % 60
    return when {
        hours > 0 && mins > 0 -> "${hours}h ${mins}m"
        hours > 0 -> "${hours}h"
        else -> "${mins}m"
    }
}