package app.hushpod.playback

import android.content.Context
import android.os.Bundle
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.room.withTransaction
import app.hushpod.SettingsKeys
import app.hushpod.api.db.AppDatabase
import app.hushpod.api.db.model.ListModel
import app.hushpod.api.db.model.MediaMetadataExtra
import app.hushpod.api.db.model.PodcastEpisodeBundle
import app.hushpod.api.db.model.PodcastEpisodeDownloadState
import app.hushpod.api.db.model.PodcastModel
import app.hushpod.api.db.model.SystemLists
import app.hushpod.api.download.FeedTranscriptFetcher
import app.hushpod.automute.dsp.AdPolicyMode
import app.hushpod.automute.dsp.ReadinessBadge
import app.hushpod.automute.engine.HushCastPrefs
import app.hushpod.automute.pipeline.AutoMuteAnalyzer
import app.hushpod.automute.storage.AdSegmentEntity
import app.hushpod.automute.storage.AutoMuteDatabase
import app.hushpod.automute.worker.EpisodeAnalysisWorker
import app.hushpod.background.ActivePlaybackSource
import app.hushpod.background.PlaybackStatePrefs
import app.hushpod.manager.DownloadManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

data class ResolvedPlaybackPlaylist(
    val source: ActivePlaybackSource,
    val mediaItems: List<MediaItem>,
    val startIndex: Int,
    val startPositionMs: Long,
)

object PlaybackOrchestrator {
    const val COMMAND_TUNE_SOURCE = "app.hushpod.COMMAND_TUNE_SOURCE"

    /** Skip to the next item in a playlist. Returns a [SkipResult]. */
    const val COMMAND_SKIP_EPISODE = "app.hushpod.COMMAND_SKIP_EPISODE"

    /** Undo a skip by its [SkipResult.tokenId] ([EXTRA_TOKEN_ID]). */
    const val COMMAND_UNDO_SKIP = "app.hushpod.COMMAND_UNDO_SKIP"

    /** Mark the playing episode played and go on to the next one. Returns a [SkipResult]; undo with [COMMAND_UNDO_SKIP]. */
    const val COMMAND_MARK_PLAYED_AND_NEXT = "app.hushpod.COMMAND_MARK_PLAYED_AND_NEXT"
    const val EXTRA_TOKEN_ID = "token_id"

    const val EXTRA_SOURCE_RAW = "source_raw"
    const val EXTRA_AUTO_PLAY = "auto_play"
    internal const val RECENT_HISTORY_PER_SHOW = 18

    internal suspend fun loadEpisodesByOriginBatched(
        db: AppDatabase,
        origins: Collection<String>,
        extraEpisodeIds: Collection<String> = emptyList(),
        downloadedOnly: Boolean = false,
    ): Map<String, List<PodcastEpisodeBundle>> {
        val cleanOrigins = origins.filter { it.isNotBlank() }.distinct()
        val episodesByOrigin = HashMap<String, MutableList<PodcastEpisodeBundle>>(cleanOrigins.size)
        for (chunk in cleanOrigins.chunked(250)) {
            val rows =
                if (downloadedOnly) {
                    db.podcastEpisodes().getDownloadedUnplayedByOriginsLight(
                        chunk,
                        PodcastEpisodeDownloadState.DOWNLOADED.value,
                    )
                } else {
                    db.podcastEpisodes().getUnplayedByOriginsLight(chunk)
                }
            for (bundle in rows) {
                episodesByOrigin.getOrPut(bundle.episode.origin) { ArrayList() }.add(bundle)
            }
        }
        val cleanIds = extraEpisodeIds.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isNotEmpty()) {
            val existingIds = episodesByOrigin.values.flatten().mapTo(HashSet()) { it.episode.id }
            val missingIds = cleanIds.filter { it !in existingIds }
            for (chunk in missingIds.chunked(250)) {
                for (bundle in db.podcastEpisodes().getByIds(chunk)) {
                    episodesByOrigin.getOrPut(bundle.episode.origin) { ArrayList() }.add(bundle)
                }
            }
        }
        return episodesByOrigin
    }

    internal suspend fun loadRecentHistoryByOrigin(
        db: AppDatabase,
        origins: Collection<String>,
        perOriginLimit: Int = RECENT_HISTORY_PER_SHOW,
    ): Map<String, List<app.hushpod.api.db.model.PodcastEpisodeModel>> {
        val clean = origins.filter { it.isNotBlank() }.distinct()
        val out = HashMap<String, List<app.hushpod.api.db.model.PodcastEpisodeModel>>(clean.size)
        for (origin in clean) {
            out[origin] = db.podcastEpisodes().getRecentScheduleLight(origin, perOriginLimit)
        }
        return out
    }

    /**
     * Resolves a playlist's items in order:
     * - Episode items (`isPodcast == false`) play in list order.
     * - Podcast items (`isPodcast == true`) resolve to that show's next eligible episode via [ShowTypeClassifier].
     */
    suspend fun resolvePlaylistBundles(
        db: AppDatabase,
        listId: Int,
        specificStartEpisodeId: String? = null,
    ): List<PodcastEpisodeBundle> =
        withContext(Dispatchers.IO) {
            val smartFilterBundles: List<PodcastEpisodeBundle>? =
                when (listId) {
                    SystemLists.DOWNLOADS.id -> db.podcastEpisodes().getDownloadedUnplayedSync()
                    SystemLists.CONTINUE_PLAYING.id -> db.podcastEpisodes().getContinuePlayingSync()
                    SystemLists.NEW_EPISODES.id -> db.podcastEpisodes().getNewEpisodesUnplayedSync()
                    else -> null
                }
            if (smartFilterBundles != null) {
                if (specificStartEpisodeId != null && smartFilterBundles.none { it.episode.id == specificStartEpisodeId }) {
                    val specific = db.podcastEpisodes().getByIds(listOf(specificStartEpisodeId)).firstOrNull()
                    if (specific != null) return@withContext listOf(specific) + smartFilterBundles
                }
                return@withContext smartFilterBundles
            }

            val listItems = db.listItems().getAllSync(listId)
            if (listItems.isEmpty()) return@withContext emptyList()

            val directEpIds =
                listItems
                    .mapNotNull { item ->
                        if (!item.listItem.isPodcast) item.listItem.contentId else null
                    }.distinct()
            val directById =
                if (directEpIds.isNotEmpty()) {
                    directEpIds.chunked(250).flatMap { db.podcastEpisodes().getByIds(it) }.associateBy { it.episode.id }
                } else {
                    emptyMap()
                }

            val showOrigins =
                listItems
                    .mapNotNull { item ->
                        if (item.listItem.isPodcast) item.listItem.contentId else null
                    }.distinct()
            val episodesByOrigin =
                if (showOrigins.isNotEmpty()) {
                    loadEpisodesByOriginBatched(db, showOrigins)
                } else {
                    emptyMap()
                }
            val historyByOrigin = if (showOrigins.isNotEmpty()) loadRecentHistoryByOrigin(db, showOrigins) else emptyMap()
            val podcastsByOrigin =
                if (showOrigins.isNotEmpty()) {
                    db
                        .podcasts()
                        .allSync()
                        .filter { it.origin in showOrigins }
                        .associateBy { it.origin }
                } else {
                    emptyMap()
                }

            val nowMs = System.currentTimeMillis()
            val usedIds = HashSet<String>()
            val out = ArrayList<PodcastEpisodeBundle>(listItems.size)

            for (item in listItems) {
                if (!item.listItem.isPodcast) {
                    val b = directById[item.listItem.contentId] ?: continue
                    if (b.playState?.played != true || b.episode.id == specificStartEpisodeId) {
                        if (usedIds.add(b.episode.id)) out += b
                    }
                } else {
                    val origin = item.listItem.contentId
                    val pod = podcastsByOrigin[origin] ?: continue
                    val raw =
                        episodesByOrigin[origin]
                            .orEmpty()
                            .filter { it.playState?.played != true && !ShowTypeClassifier.isTrailerOrPromo(it.episode) }
                    if (raw.isEmpty()) continue
                    val unplayedEps = raw.map { it.episode }
                    val seenIds = unplayedEps.mapTo(HashSet()) { it.id }
                    val scheduleEps = unplayedEps + historyByOrigin[origin].orEmpty().filter { seenIds.add(it.id) }
                    val classified = ShowTypeClassifier.classify(pod, scheduleEps, nowMs)
                    val nextBundle =
                        when (classified.type) {
                            ResolvedShowType.SERIAL -> {
                                raw
                                    .sortedWith(
                                        compareBy<PodcastEpisodeBundle> { it.episode.season == null }
                                            .thenBy { it.episode.season ?: Int.MAX_VALUE }
                                            .thenBy { it.episode.episodeNumber == null }
                                            .thenBy { it.episode.episodeNumber ?: Int.MAX_VALUE }
                                            .thenBy { it.episode.pubDateMs },
                                    ).firstOrNull { it.episode.id !in usedIds }
                            }

                            ResolvedShowType.NEWS -> {
                                raw.maxByOrNull { it.episode.pubDateMs }?.takeIf { b ->
                                    val ageOk =
                                        !classified.isAutoClassified ||
                                            (nowMs - b.episode.pubDateMs <= ShowTypeClassifier.AUTO_NEWS_MAX_AGE_MS)
                                    ageOk && b.episode.id !in usedIds
                                }
                            }

                            ResolvedShowType.EPISODIC -> {
                                raw
                                    .sortedByDescending { it.episode.pubDateMs }
                                    .firstOrNull { it.episode.id !in usedIds }
                            }
                        }
                    if (nextBundle != null && usedIds.add(nextBundle.episode.id)) {
                        out += nextBundle
                    }
                }
            }
            out
        }

    /**
     * The Up Next episode you were partway through when you switched to a playlist. It lives only
     * in last_playing (the saved queue holds what comes AFTER it). Null while Up Next itself is playing.
     */
    suspend fun savedUpNextInProgressId(
        context: Context,
        db: AppDatabase,
    ): String? =
        withContext(Dispatchers.IO) {
            if (PlaybackStatePrefs.isUpNextActive(context)) return@withContext null
            val id = PlaybackStatePrefs.loadLastPlayingEpisodeId(context)?.takeIf { it.isNotBlank() } ?: return@withContext null
            val bundle = db.podcastEpisodes().getByIds(listOf(id)).firstOrNull() ?: return@withContext null
            if (bundle.playState?.played == true) null else id
        }

    suspend fun saveOutgoingPlayerState(
        @Suppress("UNUSED_PARAMETER") context: Context,
        db: AppDatabase,
        outgoingSource: ActivePlaybackSource,
        currentEpisodeId: String?,
        currentPositionMs: Long,
        durationMs: Long,
        playbackState: Int,
    ) = withContext(Dispatchers.IO) {
        if (currentEpisodeId.isNullOrBlank()) return@withContext
        val isFinished =
            playbackState == Player.STATE_ENDED ||
                (durationMs > 1000L && (durationMs - currentPositionMs) < 90_000L)

        if (!isFinished && currentPositionMs > 0L) {
            val sec = (currentPositionMs / 1000L).toInt().coerceAtLeast(1)
            db.podcastEpisodePlayStates().initStateIgnore(currentEpisodeId)
            db.podcastEpisodePlayStates().saveState(currentEpisodeId, sec)
        }

        when (outgoingSource) {
            is ActivePlaybackSource.Playlist -> {
                db.lists().setResumeEpisodeId(
                    id = outgoingSource.listId,
                    episodeId = if (isFinished) null else currentEpisodeId,
                )
            }

            is ActivePlaybackSource.UpNext -> {
                Unit
            }
        }
    }

    suspend fun buildPlaylistForSource(
        context: Context,
        db: AppDatabase,
        targetSource: ActivePlaybackSource,
        specificStartEpisodeId: String? = null,
    ): ResolvedPlaybackPlaylist? =
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            when (targetSource) {
                is ActivePlaybackSource.UpNext -> {
                    val queued = db.playbackQueue().getQueueSync()
                    val rawLastId = specificStartEpisodeId ?: PlaybackStatePrefs.loadLastPlayingEpisodeId(appCtx)
                    val queueIds = queued.map { it.episodeId }
                    val allIds =
                        buildList {
                            if (!rawLastId.isNullOrBlank()) add(rawLastId)
                            queueIds.forEach { if (it != rawLastId) add(it) }
                        }
                    if (allIds.isEmpty()) return@withContext null
                    val byId = allIds.chunked(250).flatMap { db.podcastEpisodes().getByIds(it) }.associateBy { it.episode.id }

                    val validLastId =
                        if (specificStartEpisodeId != null) {
                            specificStartEpisodeId
                        } else {
                            rawLastId?.takeIf { id ->
                                val b = byId[id]
                                b != null && b.playState?.played != true
                            }
                        }
                    val orderedIds =
                        buildList {
                            if (!validLastId.isNullOrBlank()) add(validLastId)
                            queueIds.forEach { if (it != validLastId) add(it) }
                        }
                    val orderedBundles = orderedIds.mapNotNull { byId[it] }
                    if (orderedBundles.isEmpty()) return@withContext null

                    val first = orderedBundles.first()
                    val startPosMs = if (first.playState?.played == true) 0L else ((first.playState?.state ?: 0) * 1000L).coerceAtLeast(0L)
                    ResolvedPlaybackPlaylist(
                        source = ActivePlaybackSource.UpNext,
                        mediaItems =
                            orderedBundles.map {
                                it.createMediaItem(appCtx, activeSource = ActivePlaybackSource.UpNext.raw).withResumeFromState(it)
                            },
                        startIndex = 0,
                        startPositionMs = startPosMs,
                    )
                }

                is ActivePlaybackSource.Playlist -> {
                    val listModel = db.lists().getSync(targetSource.listId) ?: return@withContext null
                    val episodeBundles = resolvePlaylistBundles(db, targetSource.listId, specificStartEpisodeId)
                    if (episodeBundles.isEmpty()) return@withContext null

                    val anchorId = specificStartEpisodeId ?: listModel.resumeEpisodeId
                    val startIdx =
                        anchorId?.let { id ->
                            episodeBundles.indexOfFirst { it.episode.id == id }.takeIf { it >= 0 }
                        } ?: 0

                    val paged = episodeBundles.drop(startIdx).take(50)
                    if (paged.isEmpty()) return@withContext null
                    val first = paged.first()
                    db.lists().setResumeEpisodeId(listModel.id, first.episode.id)
                    val startPosMs = if (first.playState?.played == true) 0L else ((first.playState?.state ?: 0) * 1000L).coerceAtLeast(0L)
                    ResolvedPlaybackPlaylist(
                        source = targetSource,
                        mediaItems =
                            paged.map {
                                it.createMediaItem(appCtx, activeSource = targetSource.raw).withResumeFromState(it)
                            },
                        startIndex = 0,
                        startPositionMs = startPosMs,
                    )
                }
            }
        }

    suspend fun kickOffUrgentCleanAudio(
        context: Context,
        db: AppDatabase,
        bundle: PodcastEpisodeBundle,
        actionMode: app.hushpod.automute.dsp.MuteActionMode,
    ) {
        val localFile = bundle.episode.craftDownloadFile(context, createDir = false)
        val isDownloaded =
            bundle.download?.state == PodcastEpisodeDownloadState.DOWNLOADED.value &&
                localFile.exists() && localFile.length() > 0L
        if (!isDownloaded) {
            runCatching {
                // The listener asked for playback now, so this is not a background auto-download:
                // it follows the user's own download network setting.
                DownloadManager.downloadEpisode(
                    context = context,
                    db = db,
                    episodeId = bundle.episode.id,
                    auto = false,
                )
            }
            return
        }
        val autoMuteDao = AutoMuteDatabase.getInstance(context).dao()
        val status = autoMuteDao.getStatus(bundle.episode.id)
        if (status?.badge == ReadinessBadge.READY.name || status?.badge == ReadinessBadge.ANALYZING.name) return
        // The user cancelled this episode's analysis recently (F1): tuning to it doesn't restart it.
        if (EpisodeAnalysisWorker.isHeldByUserCancel(status)) return
        runCatching {
            val feedTranscript = FeedTranscriptFetcher.fetchBestForAnalysis(bundle.episode)
            EpisodeAnalysisWorker.enqueueAnalyzeNow(
                context = context,
                episodeId = bundle.episode.id,
                audioPath = localFile.absolutePath,
                actionMode = actionMode,
                episodeTitle = bundle.episode.title,
                feedTranscriptRaw = feedTranscript?.raw,
                feedTranscriptMime = feedTranscript?.mime ?: bundle.episode.transcriptType,
            )
        }
    }

    suspend fun onEpisodeCompletedGlobally(
        db: AppDatabase,
        episodeId: String,
    ) = withContext(Dispatchers.IO) {
        db.withTransaction {
            db.playbackQueue().remove(episodeId)
            db.lists().clearResumeForCompletedEpisode(episodeId)
            db.listItems().removeCompletedEpisodeFromAutoRemoveLists(episodeId)
        }
        LineupRefreshBus.invalidate()
    }

    private fun MediaItem.withResumeFromState(bundle: PodcastEpisodeBundle): MediaItem {
        val resumeMs = if (bundle.playState?.played == true) 0L else ((bundle.playState?.state ?: 0) * 1000L).coerceAtLeast(0L)
        if (resumeMs <= 0L) return this
        val extras =
            Bundle(mediaMetadata.extras ?: Bundle()).apply {
                putLong(MediaMetadataExtra.RESUME_AT.name, resumeMs)
            }
        return buildUpon()
            .setMediaMetadata(mediaMetadata.buildUpon().setExtras(extras).build())
            .build()
    }
}
