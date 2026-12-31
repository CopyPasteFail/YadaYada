package app.hushpod.backup

import android.app.backup.BackupAgentHelper
import android.app.backup.FullBackupDataOutput
import android.content.Context
import androidx.room.withTransaction
import app.hushpod.SettingsRepository
import app.hushpod.api.db.AppDatabase
import app.hushpod.api.db.model.ListModel
import app.hushpod.api.db.model.PodcastEpisodeModel
import app.hushpod.api.db.model.PodcastHistoryModel
import app.hushpod.api.db.model.PodcastModel
import app.hushpod.api.db.model.QueueItemModel
import app.hushpod.automute.dsp.AdAutoSkipScope
import app.hushpod.automute.dsp.AdPolicyMode
import app.hushpod.automute.engine.DownloadAnalysisMethod
import app.hushpod.automute.engine.HushCastPrefs
import app.hushpod.automute.engine.WhisperModelTier
import app.hushpod.automute.matcher.FilterSettings
import app.hushpod.automute.matcher.ProfanityLevel
import app.hushpod.automute.storage.AutoMuteDatabase
import app.hushpod.automute.storage.PodcastAdPolicyEntity
import app.hushpod.manager.DatabaseManager
import app.hushpod.scanner.HushStationSharePayload
import app.hushpod.scanner.StationPortabilityManager
import app.hushpod.utils.sha256
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.URI

private const val MAX_BYTES = 23 * 1024 * 1024

internal fun publicFeed(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    return uri.scheme.equals("https", true) && !uri.host.isNullOrBlank() &&
        uri.userInfo == null && uri.query == null && uri.fragment == null &&
        !StationPortabilityManager.isPrivateFeedUrl(url)
}

internal fun PodcastModel.portable() = !StationPortabilityManager.isPrivatePodcast(this) && publicFeed(fetchFeedUrl())

@Serializable
internal data class Progress(
    val position: Int,
    val played: Boolean,
    val updated: Long,
)

@Serializable
internal data class Membership(
    val list: Int,
    val position: Int,
    val episode: String? = null,
)

@Serializable
internal data class Show(
    val feed: String,
    val title: String,
    val download: Boolean,
    val notify: Boolean,
    val speed: Float,
    val ads: String?,
    val classes: Set<String>?,
    val mute: Boolean?,
    val disabled: Boolean,
    val skipStart: Int,
    val skipEnd: Int,
    val progress: MutableMap<String, Progress> = mutableMapOf(),
    val queue: MutableMap<String, Int> = mutableMapOf(),
    val memberships: MutableList<Membership> = mutableListOf(),
)

@Serializable
private data class Visit(
    val feedIndex: Int,
    val key: String,
    val timestamp: Long,
)

@Serializable
private data class Playlist(
    val id: Int,
    val name: String,
    val description: String,
    val system: Boolean,
)

@Serializable
private data class Snapshot(
    val version: Int,
    val shows: List<Show>,
    val lists: List<Playlist>,
    val stations: List<HushStationSharePayload>,
    val history: List<Visit>,
    val speed: Float,
    val ads: AdPolicyMode,
    val scope: AdAutoSkipScope,
    val classes: Set<String>,
    val mute: Boolean,
    val tier: WhisperModelTier,
    val charging: Boolean,
    val method: DownloadAnalysisMethod,
    val profanity: ProfanityLevel,
    val explicit: Boolean,
    val religious: Boolean,
)

@Serializable
private data class Pending(
    val show: Show,
    val visits: List<Visit>,
)

private fun Context.pending(origin: String) = File(noBackupFilesDir, "restore-${origin.sha256()}.json")

// GUIDs can themselves contain signed audio URLs. Keep only the digest.
internal fun episodeKey(
    guid: String,
    id: String,
) = guid.ifBlank { id }.sha256()

private fun PodcastEpisodeModel.key() = episodeKey(guid, id)

private suspend fun Context.snapshot(db: AppDatabase): Snapshot {
    val settings = SettingsRepository(this)
    val prefs = settings.hushCast
    val policy = AutoMuteDatabase.getInstance(this).dao()
    val subscriptions =
        db
            .podcastSubscriptions()
            .allSortedByLastUpdate()
            .filter { it.podcast.portable() }
            .distinctBy { it.podcast.fetchFeedUrl() }
    val shows =
        subscriptions.associate { (subscription, podcast) ->
            val origin = podcast.origin
            origin to
                Show(
                    podcast.fetchFeedUrl(),
                    podcast.fetchTitle(),
                    subscription.enableAutoDownload,
                    subscription.enableNotifications,
                    settings.behavior.podcastPlaybackSpeed(origin).first(),
                    policy.getPodcastAdPolicy(origin)?.policyMode,
                    prefs.podcastAutoSkipClasses(origin).first(),
                    prefs.podcastWordMuting(origin).first(),
                    prefs.isPodcastDisableAutoProcess(origin),
                    podcast.skipBeginning,
                    podcast.skipEnding,
                )
        }
    for ((state, episode) in db.podcastEpisodePlayStates().allSync()) {
        shows[episode.origin]?.progress?.put(episode.key(), Progress(state.state, state.played, state.lastUpdate))
    }
    val positions = db.playbackQueue().getQueueSync().associate { it.episodeId to it.position }
    for (batch in positions.keys.chunked(500)) {
        for ((episode) in db.podcastEpisodes().getByIds(batch)) {
            shows[episode.origin]?.queue?.put(episode.key(), positions.getValue(episode.id))
        }
    }
    val lists =
        db.lists().getAllListsSync().filter { it.deletedAt == null }.map { list ->
            for (item in db.listItems().getAllSync(list.id)) {
                val origin = item.episode?.origin ?: item.podcast?.origin ?: continue
                shows[origin]?.memberships?.add(Membership(list.id, item.listItem.position, item.episode?.key()))
            }
            Playlist(list.id, list.name, list.description, list.isSystemList)
        }
    val indices = shows.keys.withIndex().associate { it.value to it.index }
    val visits =
        db.podcastHistory().get().first().mapNotNull { (history, episode) ->
            indices[episode.origin]?.let { Visit(it, episode.key(), history.timestamp) }
        }
    val podcasts = subscriptions.associate { it.podcast.origin to it.podcast.copy(link = "", imageUrl = "", podcastGuid = "") }
    val stations =
        db.stations().getActiveStationsSync().map {
            StationPortabilityManager.exportStation(it, podcasts).payload
        }
    val filters = HushCastPrefs.getFilterSettings(this)
    return Snapshot(
        1,
        shows.values.toList(),
        lists,
        stations,
        visits,
        settings.behavior.playerPlaybackSpeed.first(),
        prefs.adPolicyMode.first(),
        prefs.adAutoSkipScope.first(),
        prefs.adAutoSkipClasses.first(),
        prefs.wordMutingEnabled.first(),
        HushCastPrefs.getWhisperModelTier(this),
        HushCastPrefs.isAnalyzeOnlyWhileCharging(this),
        HushCastPrefs.getAutoDownloadMethod(this),
        filters.profanity,
        filters.explicit,
        filters.religious,
    )
}

private suspend fun Context.restore(
    db: AppDatabase,
    data: Snapshot,
) {
    if (data.version != 1 || db.podcastSubscriptions().allSortedByLastUpdate().isNotEmpty()) return
    if (data.shows.any { !publicFeed(it.feed) }) return
    val settings = SettingsRepository(this)
    val prefs = settings.hushCast
    settings.behavior.setPlayerPlaybackSpeed(data.speed)
    prefs.setAdPolicyMode(data.ads)
    prefs.setAdAutoSkipScope(data.scope)
    prefs.setAdAutoSkipClasses(data.classes)
    prefs.setWordMutingEnabled(data.mute)
    HushCastPrefs.setWhisperModelTier(this, data.tier)
    HushCastPrefs.setAnalyzeOnlyWhileCharging(this, data.charging)
    HushCastPrefs.setAutoDownloadMethod(this, data.method)
    HushCastPrefs.setFilterSettings(this, FilterSettings(data.profanity, data.explicit, data.religious))
    val policy = AutoMuteDatabase.getInstance(this).dao()
    val visits = data.history.groupBy { it.feedIndex }
    val feeds = data.shows.map { it.feed }.toSet()
    db.withTransaction {
        val lists =
            data.lists.associate {
                it.id to if (it.system) it.id else db.lists().create(ListModel(name = it.name, description = it.description)).toInt()
            }
        for ((index, show) in data.shows.withIndex()) {
            val url = show.feed
            db.podcasts().insertAll(
                PodcastModel(
                    url,
                    "",
                    show.title,
                    "",
                    "",
                    "",
                    0,
                    "",
                    0L,
                    skipBeginning = show.skipStart,
                    skipEnding = show.skipEnd,
                ),
            )
            db.podcastSubscriptions().subscribe(url)
            settings.behavior.setPodcastPlaybackSpeed(url, show.speed)
            prefs.setPodcastWordMuting(url, show.mute)
            prefs.setPodcastAutoSkipClasses(url, show.classes)
            prefs.setPodcastDisableAutoProcess(url, show.disabled)
            show.ads?.let { policy.upsertPodcastAdPolicy(PodcastAdPolicyEntity(url, it)) }
            val items = show.memberships.map { it.copy(list = lists.getValue(it.list)) }.toMutableList()
            pending(url).writeText(Json.encodeToString(Pending(show.copy(memberships = items), visits[index].orEmpty())))
        }
        data.stations.forEachIndexed { index, station ->
            val members = station.shows.associateBy { it.feedUrl }.filterKeys { it in feeds }
            val (model, shows) =
                StationPortabilityManager
                    .toStationEntities(station, members.keys.toList(), index, matchedDtosByOrigin = members)
            db.stations().saveStationWithShows(model, shows)
        }
    }
}

// A restored subscription starts with notifications and downloads off until its first refresh.
internal suspend fun restoreAfterRefresh(
    context: Context,
    db: AppDatabase,
    origin: String,
) {
    val file = context.pending(origin)
    if (!file.isFile) return
    val (show, visits) = Json.decodeFromString<Pending>(file.readText())
    val episodes =
        db
            .podcastEpisodes()
            .allSync(origin)
            .map { it.episode }
            .groupBy { it.key() }

    fun match(key: String) = episodes[key]?.singleOrNull()?.id
    db.withTransaction {
        for ((key, state) in show.progress) {
            val id = match(key) ?: continue
            db.podcastEpisodePlayStates().initStateIgnore(id)
            db.podcastEpisodePlayStates().set(id, state.position, state.played, state.updated)
        }
        db.playbackQueue().insertAll(show.queue.mapNotNull { (key, position) -> match(key)?.let { QueueItemModel(it, position) } })
        for (visit in visits) {
            val id = match(visit.key) ?: continue
            db.podcastHistory().insert(PodcastHistoryModel(0, origin, id, visit.timestamp))
        }
        for ((list, position, key) in show.memberships) {
            val id = if (key == null) origin else match(key) ?: continue
            db.listItems().addListItemAndRefreshItemCount(list, id, key == null, position)
        }
        db.podcastEpisodes().markAllSeenByOrigin(origin)
        if (show.download) db.podcastSubscriptions().enableAutoDownload(origin)
        if (show.notify) db.podcastSubscriptions().enableNotifications(origin)
    }
    file.delete()
}

class LibraryBackupAgent : BackupAgentHelper() {
    private val snapshotFile get() = File(filesDir, "library-v1.json")

    override fun onFullBackup(data: FullBackupDataOutput) {
        val snapshot = runBlocking(Dispatchers.IO) { snapshot(DatabaseManager.build(this@LibraryBackupAgent)) }
        val limit = if (data.quota > 0) minOf(data.quota, MAX_BYTES.toLong()) else MAX_BYTES.toLong()
        try {
            var count = snapshot.history.size
            while (true) {
                snapshotFile.writeText(Json.encodeToString(snapshot.copy(history = snapshot.history.take(count))))
                if (snapshotFile.length() < limit) break
                check(count > 0) { "Library exceeds backup quota" }
                count /= 2
            }
            fullBackupFile(snapshotFile, data)
        } finally {
            snapshotFile.delete()
        }
    }

    override fun onRestoreFinished() {
        try {
            if (snapshotFile.length() in 1L..MAX_BYTES.toLong()) {
                val data = Json.decodeFromString<Snapshot>(snapshotFile.readText())
                runBlocking(Dispatchers.IO) {
                    this@LibraryBackupAgent.restore(DatabaseManager.build(this@LibraryBackupAgent), data)
                }
            }
        } finally {
            snapshotFile.delete()
        }
    }
}
