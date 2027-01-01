package app.hushpod

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import app.hushpod.api.db.AppDatabase
import app.hushpod.background.HushCastEngineBridge
import app.hushpod.playback.EpisodeAudioOverride
import app.hushpod.playback.PlaybackOrchestrator
import app.hushpod.playback.PlaybackProfile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpisodeProfileTest {
    @Test
    fun markingPlayedNearTheEndKeepsTheProfileUntilTheEpisodeChanges() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val bridge = HushCastEngineBridge
            val previous = bridge.episodeAudioOverrideFlow.value
            val active = EpisodeAudioOverride("episode", PlaybackProfile.Original)
            val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
            try {
                bridge.setEpisodeAudioOverride(active)
                PlaybackOrchestrator.onEpisodeCompletedGlobally(db, active.episodeId)
                assertEquals(active, bridge.episodeAudioOverrideFlow.value)
                bridge.clearEpisodeAudioOverrideIfDifferentEpisode(active.episodeId)
                assertEquals(active, bridge.episodeAudioOverrideFlow.value)
                bridge.clearEpisodeAudioOverrideIfDifferentEpisode("next")
                assertNull(bridge.episodeAudioOverrideFlow.value)
            } finally {
                bridge.setEpisodeAudioOverride(previous)
                db.close()
            }
        }
}
