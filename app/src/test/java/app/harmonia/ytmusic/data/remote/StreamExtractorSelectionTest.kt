package app.harmonia.ytmusic.data.remote

import app.harmonia.ytmusic.data.model.AudioQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod

class StreamExtractorSelectionTest {

    private fun makeAudioStream(
        id: String,
        format: MediaFormat,
        bitrate: Int
    ): AudioStream {
        return AudioStream.Builder()
            .setId(id)
            .setContent("https://example.com/$id", true)
            .setMediaFormat(format)
            .setAverageBitrate(bitrate)
            .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
            .build()
    }

    @Test
    fun selectBestAudioStream_respectsQualityProfile() {
        val streams = listOf(
            makeAudioStream("m4a_low", MediaFormat.M4A, 48),
            makeAudioStream("m4a_mid", MediaFormat.M4A, 128),
            makeAudioStream("opus_low", MediaFormat.WEBMA_OPUS, 50),
            makeAudioStream("opus_high", MediaFormat.WEBMA_OPUS, 160)
        )

        val balanced = StreamExtractor.selectBestAudioStream(streams, AudioQuality.BALANCED)
        assertNotNull(balanced)
        assertEquals(MediaFormat.M4A, balanced!!.format)
        assertEquals(128, balanced.averageBitrate)

        val high = StreamExtractor.selectBestAudioStream(streams, AudioQuality.HIGH)
        assertNotNull(high)
        assertEquals(160, high!!.averageBitrate)

        val saver = StreamExtractor.selectBestAudioStream(streams, AudioQuality.DATA_SAVER)
        assertNotNull(saver)
        assertEquals(48, saver!!.averageBitrate)
    }

    @Test
    fun resolvedStreamTtl_detectsExpiryAfterThreeHours() {
        val now = 1_000_000_000L
        val stream = ResolvedAudioStream(
            videoId = "abc",
            url = "https://example.com/a",
            extension = "m4a",
            mimeType = "audio/mp4",
            bitrateKbps = 128,
            contentLengthBytes = 1024L,
            resolvedAtMs = now
        )
        assertFalse(stream.isExpired(now + 60_000L))
        assertTrue(stream.isExpired(now + 4L * 3600_000L))
    }
}
