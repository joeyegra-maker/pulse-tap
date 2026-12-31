package com.joeygra.pulsetap.audio

import android.content.ContentUris
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.MediaStore
import com.joeygra.pulsetap.game.BeatDetector
import java.nio.ByteOrder
import kotlin.math.sqrt

/** One audio file on the phone. */
data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val uri: Uri
) {
    val durationLabel: String
        get() {
            val totalSec = (durationMs / 1000L).toInt()
            return "%d:%02d".format(totalSec / 60, totalSec % 60)
        }
}

object AudioRepository {
    private const val MIN_DURATION_MS = 15_000L
    private const val MAX_TRACKS = 300

    /** Reads music files from the phone. Needs the music read permission. */
    fun loadTracks(context: Context): List<Track> {
        val out = ArrayList<Track>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION
        )
        val selection = "${MediaStore.Audio.Media.DURATION} >= ?"
        val args = arrayOf(MIN_DURATION_MS.toString())
        val sort = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                args,
                sort
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                while (cursor.moveToNext() && out.size < MAX_TRACKS) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown song"
                    val artist = cursor.getString(artistCol)
                        ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown artist"
                    val duration = cursor.getLong(durCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    out.add(Track(id, title, artist, duration, uri))
                }
            }
        } catch (_: Throwable) {
            // Permission revoked or media store unavailable: return what we have.
        }
        return out
    }
}

/**
 * Decodes the start of an audio file to PCM and runs beat detection on it.
 * No network, no extra libraries: only MediaExtractor and MediaCodec.
 */
object BeatSource {
    private const val MAX_ANALYZE_MS = 360_000L // first 6 minutes are enough for one run
    private const val HOP_MS = 10

    /** Beat times in ms from the start of the song. Empty list if decoding failed. */
    fun beatTimes(context: Context, uri: Uri): List<Long> {
        return try {
            val energies = decodeEnergies(context, uri)
            if (energies.isEmpty()) emptyList() else BeatDetector.detect(energies)
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun decodeEnergies(context: Context, uri: Uri): DoubleArray {
        val extractor = MediaExtractor()
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return DoubleArray(0)
        var codec: MediaCodec? = null
        try {
            pfd.use { extractor.setDataSource(it.fileDescriptor) }
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    format = f
                    break
                }
            }
            if (trackIndex < 0 || format == null) return DoubleArray(0)
            extractor.selectTrack(trackIndex)

            var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            val mime = format.getString(MediaFormat.KEY_MIME)!!

            val dec = MediaCodec.createDecoderByType(mime)
            codec = dec
            dec.configure(format, null, null, 0)
            dec.start()

            val out = ArrayList<Double>()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var hopSamples = (sampleRate * HOP_MS / 1000).coerceAtLeast(1)
            var sumSquares = 0.0
            var count = 0
            var frameBuffer = ShortArray(0)

            while (!outputDone && !(inputDone && (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0)) {
                if (!inputDone) {
                    val inIdx = dec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = dec.getInputBuffer(inIdx)!!
                        val size = extractor.readSampleData(buf, 0)
                        if (size < 0) {
                            dec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            dec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                var outIdx = dec.dequeueOutputBuffer(info, 10_000)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val outFormat = dec.outputFormat
                    if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                    }
                    hopSamples = (sampleRate * HOP_MS / 1000).coerceAtLeast(1)
                    outIdx = dec.dequeueOutputBuffer(info, 10_000)
                }
                if (outIdx >= 0) {
                    if (info.size > 0) {
                        val buf = dec.getOutputBuffer(outIdx)!!
                        buf.order(ByteOrder.LITTLE_ENDIAN)
                        buf.position(info.offset)
                        buf.limit(info.offset + info.size)
                        val shorts = buf.asShortBuffer()
                        val n = shorts.remaining()
                        if (frameBuffer.size < n) frameBuffer = ShortArray(n)
                        shorts.get(frameBuffer, 0, n)
                        var i = 0
                        while (i + channels <= n) {
                            var mono = 0f
                            for (ch in 0 until channels) mono += frameBuffer[i + ch] / 32768f
                            mono /= channels
                            sumSquares += mono * mono
                            count++
                            if (count >= hopSamples) {
                                out.add(sqrt(sumSquares / count))
                                sumSquares = 0.0
                                count = 0
                            }
                            i += channels
                        }
                    }
                    dec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                }
                if (info.presentationTimeUs > MAX_ANALYZE_MS * 1000L) outputDone = true
            }
            return out.toDoubleArray()
        } finally {
            try {
                codec?.stop()
                codec?.release()
            } catch (_: Throwable) {
            }
            extractor.release()
        }
    }
}
