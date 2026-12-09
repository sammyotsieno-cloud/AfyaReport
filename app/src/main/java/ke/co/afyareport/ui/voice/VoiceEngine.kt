package ke.co.afyareport.ui.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import ke.co.afyareport.whisper.WhisperModel
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Offline speech engine: Whisper (TFLite), the same engine as WhisperGhost. It listens, finds each phrase by the
 * silence after it, and transcribes the phrase while it carries on listening. Nothing leaves the phone.
 */
object VoiceEngine {
    private const val RATE = 16000
    private const val FRAME = 320            // 20 ms
    private const val END_FRAMES = 45        // 0.9 s of quiet ends a phrase
    private const val MAX_SECONDS = 20
    private const val ENGLISH = 50259

    private var model: WhisperModel? = null
    private var generation = 0
    private var recorder: Thread? = null
    private var noise = 0.008f
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val junk = setOf("thank you", "thank you for watching", "thanks for watching", "you", "bye")

    interface Listener {
        fun onPartial(text: String)
        fun onFinal(text: String)
        fun onFailure(message: String)
        fun onTiming(ms: Long) {}
    }

    fun isReady(): Boolean = model != null

    /** Loads the installed engine. Call off the main thread. */
    @Synchronized
    fun load(context: Context) {
        if (model != null) return
        if (!EngineStore.isCurrent(context)) error("The voice engine is not installed.")
        val m = WhisperModel()
        m.load(EngineStore.modelFile(context).absolutePath, EngineStore.vocabFile(context).absolutePath)
        model = m
    }

    @Synchronized
    fun unload() {
        stop()
        model?.close()
        model = null
    }

    private fun clean(raw: String): String {
        val t = raw.trim()
        if (t.isEmpty()) return ""
        if (Regex("^[\\[(].*[\\])]$").matches(t)) return ""
        val key = t.lowercase().replace(Regex("[^a-z ]"), "").trim()
        return if (key in junk) "" else t
    }

    private fun toFloats(samples: ShortArray): FloatArray {
        val out = FloatArray(samples.size) { samples[it] / 32768f }
        var peak = 0f
        for (v in out) if (abs(v) > peak) peak = abs(v)
        if (peak > 0f) for (i in out.indices) out[i] /= peak
        return out
    }

    /** Starts listening. [vocabulary] is not used by Whisper, which hears anything. */
    @SuppressLint("MissingPermission")
    fun listen(@Suppress("UNUSED_PARAMETER") vocabulary: List<String>?, listener: Listener) {
        stop()
        val m = model
        if (m == null) {
            listener.onFailure("The voice model is not loaded yet.")
            return
        }
        val mine = ++generation

        fun submit(samples: ShortArray) {
            worker.execute {
                if (mine != generation) return@execute
                val started = System.currentTimeMillis()
                val text = try { clean(m.transcribe(toFloats(samples), ENGLISH)) } catch (e: Exception) { "" }
                val took = System.currentTimeMillis() - started
                main.post {
                    if (mine == generation) {
                        listener.onTiming(took)
                        listener.onFinal(text)
                    }
                }
            }
        }

        val thread = Thread {
            var rec: AudioRecord? = null
            try {
                val minBuf = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                rec = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, max(minBuf, RATE * 2)
                )
                if (rec.state != AudioRecord.STATE_INITIALIZED) {
                    main.post { if (mine == generation) listener.onFailure("The microphone could not start.") }
                    return@Thread
                }
                rec.startRecording()

                val frame = ShortArray(FRAME)
                val pre = ArrayDeque<ShortArray>()
                val cap = RATE * MAX_SECONDS
                val buf = ShortArray(cap)
                var len = 0
                var inSpeech = false
                var voiced = 0
                var silent = 0
                var speechFrames = 0

                while (mine == generation) {
                    val n = rec.read(frame, 0, FRAME)
                    if (n < 0) break
                    if (n == 0) continue
                    var sum = 0.0
                    for (i in 0 until n) {
                        val v = frame[i].toInt()
                        sum += v.toDouble() * v
                    }
                    val rms = (sqrt(sum / n) / 32768.0).toFloat()
                    val threshold = max(0.012f, noise * 3f)

                    if (!inSpeech) {
                        pre.addLast(frame.copyOf(n))
                        if (pre.size > 8) pre.removeFirst()
                        if (rms > threshold) voiced++ else {
                            voiced = 0
                            noise = noise * 0.97f + rms * 0.03f
                        }
                        if (voiced >= 3) {
                            inSpeech = true
                            silent = 0
                            speechFrames = voiced
                            len = 0
                            for (p in pre) {
                                System.arraycopy(p, 0, buf, len, p.size)
                                len += p.size
                            }
                            pre.clear()
                            main.post { if (mine == generation) listener.onPartial("...") }
                        }
                    } else {
                        System.arraycopy(frame, 0, buf, len, n)
                        len += n
                        if (rms > threshold * 0.7f) {
                            silent = 0
                            speechFrames++
                        } else silent++
                        if (silent >= END_FRAMES || len + FRAME > cap) {
                            val keep = max(FRAME, len - max(0, silent - 8) * FRAME)
                            if (speechFrames >= 10) {
                                submit(buf.copyOf(keep))
                            } else {
                                main.post { if (mine == generation) listener.onFinal("") }
                            }
                            inSpeech = false
                            voiced = 0
                            len = 0
                            silent = 0
                            speechFrames = 0
                        }
                    }
                }
            } catch (e: Exception) {
                main.post { if (mine == generation) listener.onFailure(e.message ?: "The microphone has a problem.") }
            } finally {
                runCatching { rec?.stop() }
                runCatching { rec?.release() }
            }
        }
        recorder = thread
        thread.start()
    }

    fun stop() {
        generation++
        recorder?.let { t ->
            if (t.isAlive && t !== Thread.currentThread()) runCatching { t.join(300) }
        }
        recorder = null
    }
}
