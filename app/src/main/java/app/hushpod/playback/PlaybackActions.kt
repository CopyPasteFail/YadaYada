package app.hushpod.playback

import android.os.Bundle
import androidx.media3.common.MediaItem
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Refresh upcoming playlist items when feeds or play states change. */
object LineupRefreshBus {
    private val _events = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<Unit> = _events.asSharedFlow()

    fun invalidate() {
        _events.tryEmit(Unit)
    }
}

/**
 * Everything needed to put a skipped episode back exactly where it was: same item, same position,
 * same play/pause state. Lives in the service; the UI only holds [id].
 */
internal data class SkipUndoToken(
    val id: String,
    val episodeId: String,
    val title: String,
    val sourceRaw: String,
    val isPlaylist: Boolean,
    val mediaItem: MediaItem,
    val positionMs: Long,
    val wasPlaying: Boolean,
    /** Marked played rather than skipped: Undo also makes it unplayed again. */
    val markedPlayed: Boolean = false,
    /** Where it sat in Up Next before "Mark played" took it out, to put it back on Undo. */
    val upNextIndex: Int? = null,
    /** (playlist id, position) of the auto-remove playlists "Mark played" took it out of. */
    val autoRemoveSpots: List<Pair<Int, Int>> = emptyList()
)

/** What the UI gets back from a skip: enough to show "Skipped · Undo" and to undo it. */
data class SkipResult(
    val tokenId: String,
    val episodeId: String,
    val title: String,
    val isPlaylist: Boolean,
) {
    fun toBundle(): Bundle = Bundle().apply {
        putString(KEY_TOKEN, tokenId)
        putString(KEY_EPISODE, episodeId)
        putString(KEY_TITLE, title)
        putBoolean(KEY_IS_PLAYLIST, isPlaylist)
    }

    companion object {
        private const val KEY_TOKEN = "skip_token"
        private const val KEY_EPISODE = "skip_episode"
        private const val KEY_TITLE = "skip_title"
        private const val KEY_IS_PLAYLIST = "skip_is_playlist"

        fun fromBundle(b: Bundle?): SkipResult? {
            val token = b?.getString(KEY_TOKEN) ?: return null
            return SkipResult(
                tokenId = token,
                episodeId = b.getString(KEY_EPISODE).orEmpty(),
                title = b.getString(KEY_TITLE).orEmpty(),
                isPlaylist = b.getBoolean(KEY_IS_PLAYLIST, false),
            )
        }
    }
}
