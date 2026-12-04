package ke.co.afyareport.ui.voice

import android.content.Context
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * The voice engine's model. Raise VERSION (and change URL) only when the engine itself changes;
 * app updates leave the downloaded engine alone.
 */
object EngineConfig {
    const val VERSION = 1
    const val URL = "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"
}

object EngineStore {
    private fun root(c: Context) = File(c.filesDir, "engine")
    fun modelDir(c: Context) = File(root(c), "model")
    private fun versionFile(c: Context) = File(root(c), "version.txt")

    fun installedVersion(c: Context): Int = runCatching { versionFile(c).readText().trim().toInt() }.getOrDefault(0)
    fun isInstalled(c: Context): Boolean = modelDir(c).isDirectory && installedVersion(c) > 0

    /** True when the installed engine is the version this app expects. Also adopts the model from an earlier app version. */
    fun isCurrent(c: Context): Boolean {
        if (!isInstalled(c)) migrateLegacy(c)
        return isInstalled(c) && installedVersion(c) >= EngineConfig.VERSION
    }

    private fun migrateLegacy(c: Context) {
        val old = File(c.filesDir, "vosk-model")
        if (File(old, ".complete").exists()) {
            root(c).mkdirs()
            modelDir(c).deleteRecursively()
            if (old.renameTo(modelDir(c))) versionFile(c).writeText("1")
        }
    }

    /** Downloads the engine once. Call off the main thread. [onProgress] gets 0 to 100. */
    fun download(c: Context, onProgress: (Int) -> Unit) {
        val tmp = File(c.cacheDir, "engine.zip")
        val conn = URL(EngineConfig.URL).openConnection() as HttpURLConnection
        conn.connectTimeout = 20000
        conn.readTimeout = 30000
        try {
            if (conn.responseCode != 200) error("The download failed (code ${conn.responseCode}).")
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                tmp.outputStream().use { out ->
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
        try {
            tmp.inputStream().use { install(c, it) }
        } finally {
            tmp.delete()
        }
    }

    /** Unpacks a Vosk model zip (from a download or a file the user picked) and records its version. */
    fun install(c: Context, zip: InputStream) {
        val root = root(c)
        val staging = File(root, "staging")
        staging.deleteRecursively()
        staging.mkdirs()
        val stagePath = staging.canonicalPath + File.separator
        ZipInputStream(zip.buffered()).use { z ->
            var e = z.nextEntry
            while (e != null) {
                val out = File(staging, e.name)
                require(out.canonicalPath.startsWith(stagePath)) { "That file is not a safe model zip." }
                if (e.isDirectory) out.mkdirs() else {
                    out.parentFile?.mkdirs()
                    out.outputStream().use { z.copyTo(it) }
                }
                z.closeEntry()
                e = z.nextEntry
            }
        }
        val modelRoot = staging.walkTopDown().firstOrNull { it.isDirectory && File(it, "conf").isDirectory && File(it, "am").isDirectory }
            ?: error("That file is not a Vosk model.")
        modelDir(c).deleteRecursively()
        root.mkdirs()
        if (!modelRoot.renameTo(modelDir(c))) error("The engine could not be saved.")
        staging.deleteRecursively()
        versionFile(c).writeText(EngineConfig.VERSION.toString())
    }
}
