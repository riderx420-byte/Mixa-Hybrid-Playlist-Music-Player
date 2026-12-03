package com.example.player

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Lock-free, zero-allocation real-time PCM audio energy analyzer driven directly by ExoPlayer's
 * pass-through [TeeAudioProcessor]. Works across local files, YouTube Opus/AAC, FLAC, Hi-Res
 * 24-bit/192kHz float PCM, and live radio with zero Android permissions and zero audio degradation.
 */
object AudioReactiveTelemetry {
    @Volatile
    var rmsLevel: Float = 0f
        private set

    @Volatile
    var bassEnergy: Float = 0f
        private set

    @Volatile
    var trebleEnergy: Float = 0f
        private set

    @Volatile
    var beatPulse: Float = 0f
        private set

    @Volatile
    var lastSampleElapsedMs: Long = 0L
        private set

    private var lowPassState: Float = 0f
    private var slowBassBaseline: Float = 0.08f

    fun pushPcmBuffer(
        buffer: ByteBuffer,
        encoding: Int,
        channelCount: Int,
        sampleRateHz: Int
    ) {
        val channels = channelCount.coerceAtLeast(1)
        val bytesPerSample = when (encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT -> 3
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
            else -> return
        }
        val frameSize = bytesPerSample * channels
        val remaining = buffer.remaining()
        if (remaining < frameSize) return

        val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val totalFrames = remaining / frameSize
        val targetSamples = 96
        val strideFrames = (totalFrames / targetSamples).coerceAtLeast(1)
        val startPos = dup.position()

        // 1-pole low-pass coefficient tuned around ~190 Hz for warm sub/bass separation
        val effectiveRate = (sampleRateHz.coerceAtLeast(8000).toFloat() / strideFrames.toFloat())
            .coerceAtLeast(600f)
        val lpAlpha = (1200f / (effectiveRate + 1200f)).coerceIn(0.06f, 0.52f)

        var sumSq = 0.0
        var bassSumSq = 0.0
        var trebleSumSq = 0.0
        var count = 0
        var lp = lowPassState

        var frame = 0
        while (frame < totalFrames && count < targetSamples) {
            val offset = startPos + frame * frameSize
            val sample = readMonoSample(dup, offset, encoding, channels, bytesPerSample)
            lp += lpAlpha * (sample - lp)
            val high = sample - lp

            sumSq += (sample * sample).toDouble()
            bassSumSq += (lp * lp).toDouble()
            trebleSumSq += (high * high).toDouble()

            count++
            frame += strideFrames
        }

        if (count == 0) return
        lowPassState = lp.coerceIn(-1f, 1f)

        val rawRms = sqrt(sumSq / count).toFloat()
        val rawBass = sqrt(bassSumSq / count).toFloat()
        val rawTreble = sqrt(trebleSumSq / count).toFloat()

        // Perceptual soft-knee compression into [0f, 1f]
        val normLevel = sqrt((rawRms * 2.4f).coerceIn(0f, 1f))
        val normBass = sqrt((rawBass * 2.9f).coerceIn(0f, 1f))
        val normTreble = sqrt((rawTreble * 3.1f).coerceIn(0f, 1f))

        // Track slow bass baseline to isolate musical transients / kick drums
        slowBassBaseline = slowBassBaseline * 0.90f + normBass * 0.10f
        val onset = ((normBass - slowBassBaseline * 1.08f) * 3.4f).coerceIn(0f, 1f)

        // Smooth attack / release so visual background lights feel organic, never jittery
        rmsLevel = rmsLevel * 0.58f + normLevel * 0.42f
        bassEnergy = bassEnergy * 0.52f + normBass * 0.48f
        trebleEnergy = trebleEnergy * 0.62f + normTreble * 0.38f
        beatPulse = maxOf(beatPulse * 0.72f, onset)
        lastSampleElapsedMs = SystemClock.elapsedRealtime()
    }

    fun reset() {
        rmsLevel = 0f
        bassEnergy = 0f
        trebleEnergy = 0f
        beatPulse = 0f
        lowPassState = 0f
        slowBassBaseline = 0.08f
        lastSampleElapsedMs = 0L
    }

    private fun readMonoSample(
        buf: ByteBuffer,
        offset: Int,
        encoding: Int,
        channels: Int,
        bytesPerSample: Int
    ): Float {
        // Sample first two channels (L + R) for fast stereo-to-mono fold
        val tapChannels = channels.coerceAtMost(2)
        var acc = 0f
        for (ch in 0 until tapChannels) {
            val pos = offset + ch * bytesPerSample
            acc += when (encoding) {
                C.ENCODING_PCM_16BIT -> buf.getShort(pos).toFloat() / 32768f
                C.ENCODING_PCM_FLOAT -> {
                    val sample = buf.getFloat(pos)
                    if (sample.isFinite()) sample.coerceIn(-1f, 1f) else 0f
                }
                C.ENCODING_PCM_24BIT -> {
                    val b0 = buf.get(pos).toInt() and 0xFF
                    val b1 = buf.get(pos + 1).toInt() and 0xFF
                    val b2 = buf.get(pos + 2).toInt()
                    val signed24 = (b2 shl 16) or (b1 shl 8) or b0
                    signed24.toFloat() / 8388608f
                }
                C.ENCODING_PCM_32BIT -> buf.getInt(pos).toFloat() / 2147483648f
                else -> 0f
            }
        }
        val mono = acc / tapChannels.toFloat()
        return if (!mono.isFinite() || abs(mono) < 1e-6f) 0f else mono.coerceIn(-1f, 1f)
    }
}

@OptIn(UnstableApi::class)
class AudioReactiveBufferSink : TeeAudioProcessor.AudioBufferSink {
    @Volatile
    private var sampleRateHz: Int = 48_000

    @Volatile
    private var channelCount: Int = 2

    @Volatile
    private var encoding: Int = C.ENCODING_PCM_16BIT

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        this.sampleRateHz = sampleRateHz
        this.channelCount = channelCount
        this.encoding = encoding
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        AudioReactiveTelemetry.pushPcmBuffer(
            buffer = buffer,
            encoding = encoding,
            channelCount = channelCount,
            sampleRateHz = sampleRateHz
        )
    }
}
