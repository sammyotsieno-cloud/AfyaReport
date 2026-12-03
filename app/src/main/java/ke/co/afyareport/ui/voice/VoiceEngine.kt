package ke.co.afyareport.ui.voice

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File

/** Offline speech engine (Vosk). The model is loaded once and shared. Nothing leaves the phone. */
object VoiceEngine {
    private const val ASSET_DIR = "vosk-model-en"
    private const val SAMPLE_RATE = 16000.0f

    private var model: Model? = null
    private var service: SpeechService? = null
    private var recognizer: Recognizer? = null
    private var generation = 0

    interface Listener {
        fun onPartial(text: String)
        fun onFinal(text: String)
        fun onFailure(message: String)
    }

    fun isReady(): Boolean = model != null

    /** Copies the model out of the app the first time, then loads it. Call off the main thread. */
    @Synchronized
    fun load(context: Context) {
        if (model != null) return
        val target = File(context.filesDir, "vosk-model")
        val marker = File(target, ".complete")
        if (!marker.exists()) {
            target.deleteRecursively()
            copyAssets(context, ASSET_DIR, target)
            marker.writeText("ok")
        }
        model = Model(target.absolutePath)
    }

    private fun copyAssets(context: Context, assetPath: String, dest: File) {
        val names = context.assets.list(assetPath) ?: emptyArray()
        if (names.isEmpty()) {
            dest.parentFile?.mkdirs()
            context.assets.open(assetPath).use { input -> dest.outputStream().use { input.copyTo(it) } }
        } else {
            dest.mkdirs()
            for (n in names) copyAssets(context, "$assetPath/$n", File(dest, n))
        }
    }

    private fun field(json: String?, key: String): String =
        json?.let { runCatching { JSONObject(it).optString(key) }.getOrNull() }.orEmpty()

    /** Starts listening. [vocabulary] limits what can be heard; null means anything. */
    fun listen(vocabulary: List<String>?, listener: Listener) {
        stop()
        val m = model
        if (m == null) {
            listener.onFailure("The voice model is not loaded yet.")
            return
        }
        val mine = ++generation
        try {
            val rec = if (vocabulary == null) Recognizer(m, SAMPLE_RATE)
            else Recognizer(m, SAMPLE_RATE, JSONArray().put(vocabulary.joinToString(" ")).put("[unk]").toString())
            recognizer = rec
            val svc = SpeechService(rec, SAMPLE_RATE)
            service = svc
            svc.startListening(object : RecognitionListener {
                override fun onPartialResult(hypothesis: String?) {
                    if (mine == generation) listener.onPartial(field(hypothesis, "partial"))
                }
                override fun onResult(hypothesis: String?) {
                    val t = field(hypothesis, "text")
                    if (mine == generation && t.isNotBlank()) listener.onFinal(t)
                }
                override fun onFinalResult(hypothesis: String?) {
                    val t = field(hypothesis, "text")
                    if (mine == generation && t.isNotBlank()) listener.onFinal(t)
                }
                override fun onError(exception: Exception?) {
                    if (mine == generation) listener.onFailure(exception?.message ?: "The microphone has a problem.")
                }
                override fun onTimeout() {}
            })
        } catch (e: Exception) {
            listener.onFailure(e.message ?: "The microphone could not start.")
        }
    }

    fun stop() {
        generation++
        service?.let { s ->
            runCatching { s.stop() }
            runCatching { s.shutdown() }
        }
        service = null
        recognizer?.let { r -> runCatching { r.close() } }
        recognizer = null
    }
}
