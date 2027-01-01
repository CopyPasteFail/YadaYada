package app.hushpod.automute

import androidx.test.platform.app.InstrumentationRegistry
import app.hushpod.automute.engine.AudioDecoder
import app.hushpod.automute.engine.PcmBuffer
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class RawPcmDecoderTest {
    @Test
    fun fullAndPartialWavDecodesPreserve16BitSamples() {
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val wav = File.createTempFile("pcm", ".wav", cache)
        try {
            // One second of 16 kHz mono PCM at a known level.
            val data = ByteBuffer.allocate(44 + 32_000).order(ByteOrder.LITTLE_ENDIAN)
            data.put("RIFF".toByteArray()).putInt(36 + 32_000).put("WAVEfmt ".toByteArray())
            data
                .putInt(16)
                .putShort(1)
                .putShort(1)
                .putInt(16_000)
                .putInt(32_000)
                .putShort(2)
                .putShort(16)
            data.put("data".toByteArray()).putInt(32_000)
            repeat(16_000) { data.putShort(8192) }
            wav.writeBytes(data.array())

            PcmBuffer(16_000).use { pcm ->
                AudioDecoder.decode(wav.path, pcm16k = pcm)
                assertEquals(1.0, pcm.durationSeconds, 0.001)
                assertEquals(0.25f, pcm.rms(0.1, 0.9), 0.001f)
            }
            AudioDecoder.decodeRange(wav.path, 0.25, 0.75).use { pcm ->
                assertEquals(0.5, pcm.durationSeconds, 0.001)
                assertEquals(0.25f, pcm.rms(0.1, 0.4), 0.001f)
            }
        } finally {
            wav.delete()
        }
    }
}
