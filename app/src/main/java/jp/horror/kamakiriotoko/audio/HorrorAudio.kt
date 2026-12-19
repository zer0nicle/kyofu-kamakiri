package jp.horror.kamakiriotoko.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

/**
 * Procedural horror cues. Every hardware call is wrapped so audio failures never crash the app.
 */
class HorrorAudio {
    @Volatile
    var muted: Boolean = false

    @Volatile
    private var released = false

    @Volatile
    private var heartbeatLevel: Float = 0f

    private var heartbeatThread: Thread? = null
    private var tone: ToneGenerator? = null

    fun start() {
        safe {
            if (heartbeatThread?.isAlive == true) return@safe
            heartbeatThread = thread(name = "kamakiri-heartbeat", isDaemon = true) {
                heartbeatLoop()
            }
        }
    }

    fun setHeartbeat(level: Float) {
        heartbeatLevel = level.coerceIn(0f, 1f)
    }

    fun playAlert() = playCue(kind = Cue.ALERT)

    fun playClear() = playCue(kind = Cue.CLEAR)

    fun playCaught() = playCue(kind = Cue.CAUGHT)

    fun playHide() = playCue(kind = Cue.HIDE)

    fun release() {
        released = true
        heartbeatLevel = 0f
        safe { tone?.release() }
        tone = null
    }

    private fun heartbeatLoop() {
        val sampleRate = 22050
        var track: AudioTrack? = null
        try {
            track = buildTrack(sampleRate, sampleRate / 2)
            track.play()
            val buffer = ShortArray(sampleRate / 10)
            var phase = 0.0
            while (!released) {
                val level = if (muted) 0f else heartbeatLevel
                if (level < 0.04f) {
                    Thread.sleep(80)
                    continue
                }
                val bpm = 58.0 + level * 52.0
                val period = sampleRate * 60.0 / bpm
                for (i in buffer.indices) {
                    val t = phase + i
                    val beatPos = t % period
                    val thump = envelope(beatPos, 0.0, sampleRate * 0.09) * 0.9 +
                        envelope(beatPos, sampleRate * 0.16, sampleRate * 0.08) * 0.55
                    val sample = (sin(2.0 * PI * 52.0 * t / sampleRate) * thump * level * 0.55)
                    buffer[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                }
                phase += buffer.size
                track.write(buffer, 0, buffer.size)
            }
        } catch (_: Throwable) {
            // Hardware/audio focus issues must never take down the game.
        } finally {
            safe {
                track?.pause()
                track?.flush()
                track?.release()
            }
        }
    }

    private fun playCue(kind: Cue) {
        if (muted || released) return
        thread(name = "kamakiri-cue", isDaemon = true) {
            try {
                val sampleRate = 22050
                val samples = synthesize(kind, sampleRate)
                val track = buildTrack(sampleRate, samples.size)
                track.play()
                track.write(samples, 0, samples.size)
                Thread.sleep((samples.size * 1000L / sampleRate) + 40)
                track.stop()
                track.release()
            } catch (_: Throwable) {
                fallbackTone(kind)
            }
        }
    }

    private fun fallbackTone(kind: Cue) {
        safe {
            val generator = tone ?: ToneGenerator(AudioManager.STREAM_MUSIC, 60).also { tone = it }
            val toneType = when (kind) {
                Cue.ALERT -> ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD
                Cue.CLEAR -> ToneGenerator.TONE_PROP_ACK
                Cue.CAUGHT -> ToneGenerator.TONE_CDMA_ABBR_ALERT
                Cue.HIDE -> ToneGenerator.TONE_PROP_BEEP
            }
            generator.startTone(toneType, 180)
        }
    }

    private fun synthesize(kind: Cue, sampleRate: Int): ShortArray {
        val duration = when (kind) {
            Cue.ALERT -> 0.28
            Cue.CLEAR -> 0.85
            Cue.CAUGHT -> 0.55
            Cue.HIDE -> 0.16
        }
        val n = (sampleRate * duration).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val env = (1.0 - t / duration).coerceIn(0.0, 1.0)
            val value = when (kind) {
                Cue.ALERT -> sin(2 * PI * 740 * t) * env * 0.35 + sin(2 * PI * 180 * t) * env * 0.2
                Cue.CLEAR -> {
                    val freq = if (t < 0.28) 392.0 else if (t < 0.55) 523.25 else 659.25
                    sin(2 * PI * freq * t) * env * 0.32
                }
                Cue.CAUGHT -> sin(2 * PI * (140 - t * 80) * t) * env * 0.45
                Cue.HIDE -> sin(2 * PI * 220 * t) * env * 0.22
            }
            out[i] = (value * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun buildTrack(sampleRate: Int, bufferSamples: Int): AudioTrack {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(bufferSamples * 2)
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun envelope(pos: Double, start: Double, length: Double): Double {
        val x = pos - start
        if (x < 0.0 || x > length) return 0.0
        val n = x / length
        return sin(PI * n)
    }

    private inline fun safe(block: () -> Unit) {
        try {
            block()
        } catch (_: Throwable) {
        }
    }

    private enum class Cue { ALERT, CLEAR, CAUGHT, HIDE }
}
