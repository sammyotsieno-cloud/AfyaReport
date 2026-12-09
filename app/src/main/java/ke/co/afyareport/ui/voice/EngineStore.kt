package ke.co.afyareport.ui.voice

import android.content.Context
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * The voice engine's model. Raise VERSION (and change URL) only when the engine itself changes;
 * app updates leave the downloaded engine alone.
 */
object EngineConfig {
    const val VERSION = 2
    const val URL = "https://huggingface.co/Sammykwena/whisper_tflite_models/resolve/main/whisper-base.TOP_WORLD.tflite"
    const val MIN_BYTES = 50_000_000L
}

object EngineStore {
    private fun root(c: Context) = File(c.filesDir, "engine-whisper")
    fun modelFile(c: Context) = File(root(c), "model.tflite")
    fun vocabFile(c: Context) = File(root(c), "vocab.bin")
    private fun versionFile(c: Context) = File(root(c), "version.txt")

    fun installedVersion(c: Context): Int = runCatching { versionFile(c).readText().trim().toInt() }.getOrDefault(0)

    /** True when the installed engine is the version this app expects. Also removes the old speech engine's files. */
    fun isCurrent(c: Context): Boolean {
        listOf("engine", "vosk-model").forEach { n ->
            val f = File(c.filesDir, n)
            if (f.exists()) runCatching { f.deleteRecursively() }
        }
        val ok = modelFile(c).length() >= EngineConfig.MIN_BYTES && installedVersion(c) >= EngineConfig.VERSION
        if (ok) runCatching { ensureVocab(c) }
        return ok && vocabFile(c).exists()
    }

    /** The small vocabulary file ships inside the app and is copied next to the model. */
    private fun ensureVocab(c: Context) {
        val v = vocabFile(c)
        if (v.exists() && v.length() > 100_000) return
        root(c).mkdirs()
        c.assets.open("filters_vocab_multilingual.bin").use { input -> v.outputStream().use { input.copyTo(it) } }
    }

    private fun finish(c: Context, part: File) {
        if (part.length() < EngineConfig.MIN_BYTES) {
            part.delete()
            error("That is too small to be the Whisper base model.")
        }
        modelFile(c).delete()
        if (!part.renameTo(modelFile(c))) error("The engine could not be saved.")
        ensureVocab(c)
        versionFile(c).writeText(EngineConfig.VERSION.toString())
    }

    /** Downloads the engine once. Call off the main thread. [onProgress] gets 0 to 100. */
    fun download(c: Context, onProgress: (Int) -> Unit) {
        root(c).mkdirs()
        val part = File(root(c), "model.part")
        part.delete()
        val conn = URL(EngineConfig.URL).openConnection() as HttpURLConnection
        conn.connectTimeout = 20000
        conn.readTimeout = 30000
        try {
            if (conn.responseCode != 200) error("The download failed (code ${conn.responseCode}).")
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var last = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val p = (done * 100 / total).toInt()
                            if (p != last) { last = p; onProgress(p) }
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        finish(c, part)
    }

    /** Installs the model from a file the user picked. */
    fun install(c: Context, input: InputStream) {
        root(c).mkdirs()
        val part = File(root(c), "model.part")
        part.delete()
        input.use { i -> part.outputStream().use { o -> i.copyTo(o) } }
        finish(c, part)
    }
}
