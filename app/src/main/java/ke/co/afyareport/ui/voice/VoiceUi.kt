@file:OptIn(ExperimentalLayoutApi::class)

package ke.co.afyareport.ui.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import ke.co.afyareport.domain.FieldKind
import ke.co.afyareport.domain.FieldSpec
import ke.co.afyareport.domain.VoiceParse
import ke.co.afyareport.ui.theme.Button
import ke.co.afyareport.ui.theme.EyebrowStyle
import ke.co.afyareport.ui.theme.HandStyle
import ke.co.afyareport.ui.theme.OutlinedButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * One thing that can be dictated: what kind of value it is, how to read it and how to write it.
 * Any form in the app can offer voice entry by handing over a list of these.
 */
class VoiceField(
    val spec: FieldSpec,
    val get: () -> String,
    val set: (String) -> Unit,
    val enabled: () -> Boolean = { true }
)

private fun setOrRemove(values: SnapshotStateMap<String, String>, id: String, v: String) {
    if (v.isEmpty()) values.remove(id) else values[id] = v
}

/** Adapter for forms built from a register's field list (they keep their values in a map). */
fun List<FieldSpec>.asVoiceFields(values: SnapshotStateMap<String, String>): List<VoiceField> =
    map { f -> VoiceField(f, { values[f.id].orEmpty() }, { v -> setOrRemove(values, f.id, v) }) }

class VoicePrefs(context: Context) {
    private val sp = context.getSharedPreferences("afyareport_voice", Context.MODE_PRIVATE)
    fun settleMs(): Int = sp.getInt("settle_ms", 1000)
    fun limited(): Boolean = sp.getBoolean("limited_words", true)
    fun setLimited(v: Boolean) {
        sp.edit().putBoolean("limited_words", v).apply()
    }
    fun setSettleMs(v: Int) {
        sp.edit().putInt("settle_ms", v).apply()
    }
}

/** Walks through a list of fields one at a time and fills each from speech. Every field stays editable by hand. */
class VoiceController(
    private val appContext: Context,
    private val fields: List<VoiceField>,
    private val prefs: VoicePrefs
) {
    var active by mutableStateOf(false)
        private set
    var loading by mutableStateOf(false)
        private set
    var index by mutableIntStateOf(0)
        private set
    var heard by mutableStateOf("")
        private set
    var message by mutableStateOf(if (EngineStore.isCurrent(appContext)) "" else "The voice engine (about 110 MB) is downloaded once and kept when you update the app.")
        private set
    var notice by mutableStateOf("")
        private set
    var timing by mutableStateOf("")
        private set
    var settleMs by mutableIntStateOf(prefs.settleMs())
        private set
    var limited by mutableStateOf(prefs.limited())
        private set
    var engineReady by mutableStateOf(EngineStore.isCurrent(appContext))
        private set
    var installing by mutableStateOf(false)
        private set

    private val handler = Handler(Looper.getMainLooper())
    private val commit = Runnable { commitNow() }
    private var pending = ""
    private val history = ArrayDeque<Pair<Int, String>>()
    private val pauseSteps = listOf(400 to "Short", 1000 to "Normal", 2000 to "Long", 0 to "Manual")

    val current: VoiceField? get() = fields.getOrNull(index)
    val total: Int get() = fields.size
    val pauseLabel: String get() = pauseSteps.firstOrNull { it.first == settleMs }?.second ?: "Normal"

    fun cyclePause() {
        val i = pauseSteps.indexOfFirst { it.first == settleMs }
        settleMs = pauseSteps[(i + 1) % pauseSteps.size].first
        prefs.setSettleMs(settleMs)
        notice = if (settleMs == 0) "Manual: say next, or tap Next, to move on." else "Waits ${settleMs / 1000.0} s after you stop."
    }

    fun toggleLimited() {
        limited = !limited
        prefs.setLimited(limited)
        notice = if (limited) "Limited words: hears only what this field accepts." else "Free words: hears anything, so you see the raw engine."
        if (active) listen()
    }

    private fun installDone(error: Throwable?) {
        installing = false
        VoiceEngine.unload()
        engineReady = EngineStore.isCurrent(appContext)
        message = if (error == null) "Voice engine installed. Tap Dictate." else "Install failed: ${error.message ?: "unknown problem"}"
    }

    fun downloadEngine(scope: CoroutineScope) {
        if (installing) return
        installing = true
        message = "Downloading the voice engine..."
        scope.launch {
            val err = withContext(Dispatchers.IO) {
                runCatching {
                    EngineStore.download(appContext) { p -> handler.post { message = "Downloading the voice engine: $p%" } }
                }.exceptionOrNull()
            }
            installDone(err)
        }
    }

    fun importEngine(uri: Uri, scope: CoroutineScope) {
        if (installing) return
        installing = true
        message = "Unpacking the voice engine..."
        scope.launch {
            val err = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = appContext.contentResolver.openInputStream(uri) ?: error("That file could not be opened.")
                    stream.use { EngineStore.install(appContext, it) }
                }.exceptionOrNull()
            }
            installDone(err)
        }
    }

    fun start(scope: CoroutineScope) {
        if (active || loading) return
        if (!EngineStore.isCurrent(appContext)) {
            engineReady = false
            message = "Install the voice engine first."
            return
        }
        val firstEmpty = fields.indexOfFirst { it.enabled() && it.get().isBlank() }
        index = if (firstEmpty < 0) 0 else firstEmpty
        notice = ""
        if (VoiceEngine.isReady()) {
            begin()
            return
        }
        loading = true
        message = "Loading the voice model. The first time takes a few seconds."
        scope.launch {
            val ok = withContext(Dispatchers.Default) { runCatching { VoiceEngine.load(appContext) }.isSuccess }
            loading = false
            if (ok) begin() else message = "The voice model could not be loaded."
        }
    }

    private fun begin() {
        active = true
        listen()
    }

    private fun prompt(f: FieldSpec): String {
        val how = when (f.kind) {
            FieldKind.NUMBER -> "say a number"
            FieldKind.PHONE -> "say the digits"
            FieldKind.DATE -> "say a date, or today"
            FieldKind.YESNO -> "say yes or no"
            FieldKind.CHOICE -> "say one option"
            FieldKind.MULTI -> "say the options, or none"
            else -> when (f.id) {
                "patientNo" -> "say the digits and letters"
                "yearOfDiagnosis" -> "say a year, or how long ago"
                else -> "say it"
            }
        }
        return "$how, then pause. Say skip to leave it."
    }

    private fun listen() {
        handler.removeCallbacks(commit)
        pending = ""
        heard = ""
        val f = current
        if (f == null) {
            finish()
            return
        }
        message = prompt(f.spec)
        VoiceEngine.listen(if (limited) VoiceParse.vocabulary(f.spec) else null, object : VoiceEngine.Listener {
            override fun onPartial(text: String) {
                val p = text.replace("[unk]", "").trim()
                if (p.isNotEmpty()) {
                    handler.removeCallbacks(commit)
                    heard = (pending + " " + p).trim()
                }
            }
            override fun onFinal(text: String) {
                received(text)
            }
            override fun onTiming(ms: Long) {
                timing = "Transcribed in ${"%.1f".format(ms / 1000.0)} s"
            }
            override fun onFailure(message: String) {
                this@VoiceController.message = message
                active = false
            }
        })
    }

    /** Called each time the engine decides you have finished a phrase. Nothing is committed until you stay quiet long enough. */
    private fun received(text: String) {
        val t = VoiceParse.tokens(text)
        if (t.isEmpty()) {
            if (pending.isNotBlank() && settleMs > 0) {
                handler.removeCallbacks(commit)
                handler.postDelayed(commit, settleMs.toLong())
            }
            return
        }
        when (VoiceParse.command(t)) {
            null -> {
                pending = (pending + " " + t.joinToString(" ")).trim()
                heard = pending
                if (settleMs > 0) {
                    notice = ""
                    handler.removeCallbacks(commit)
                    handler.postDelayed(commit, settleMs.toLong())
                } else {
                    notice = "Say next, or tap Next, when it looks right."
                }
            }
            "next" -> commitNow()
            "skip" -> skip()
            "back" -> back()
            "clear" -> { current?.let { put(it, "") }; notice = "Cleared."; listen() }
            "repeat" -> listen()
            "stop" -> stop()
            "undo" -> undo()
            else -> {}
        }
    }

    /** Applies what has been heard and moves on. With nothing heard it simply moves on. */
    fun commitNow() {
        handler.removeCallbacks(commit)
        val text = pending
        pending = ""
        if (text.isBlank()) {
            advance()
            return
        }
        val f = current ?: return
        val v = VoiceParse.value(f.spec, VoiceParse.tokens(text), LocalDate.now())
        if (v == null) {
            notice = "Not understood. Say it again, or say skip."
            heard = ""
            return
        }
        put(f, v)
        notice = "Saved: ${f.spec.label}"
        advance()
    }

    private fun put(f: VoiceField, v: String) {
        history.addLast(fields.indexOf(f) to f.get())
        if (history.size > 50) history.removeFirst()
        f.set(v)
    }

    fun skip() {
        pending = ""
        advance()
    }

    fun advance() {
        handler.removeCallbacks(commit)
        pending = ""
        var next = index + 1
        while (next < fields.size && !fields[next].enabled()) next++
        if (next >= fields.size) finish() else { index = next; listen() }
    }

    fun back() {
        var prev = index - 1
        while (prev > 0 && !fields[prev].enabled()) prev--
        if (prev >= 0) index = prev
        listen()
    }

    fun undo() {
        val last = history.removeLastOrNull()
        if (last == null) {
            notice = "Nothing to undo."
            listen()
            return
        }
        fields.getOrNull(last.first)?.set(last.second)
        index = last.first.coerceAtLeast(0)
        notice = "Undone."
        listen()
    }

    private fun finish() {
        handler.removeCallbacks(commit)
        VoiceEngine.stop()
        active = false
        message = "All fields done. Check the form, then save."
    }

    fun stop() {
        handler.removeCallbacks(commit)
        pending = ""
        VoiceEngine.stop()
        active = false
    }
}

@Composable
fun rememberVoiceController(fields: List<VoiceField>): VoiceController {
    val context = LocalContext.current.applicationContext
    val controller = remember { VoiceController(context, fields, VoicePrefs(context)) }
    DisposableEffect(controller) { onDispose { controller.stop() } }
    return controller
}

/** The Dictate bar. Put it in any Scaffold's bottomBar. */
@Composable
fun VoiceBar(c: VoiceController, bottomInset: Boolean = true) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = MaterialTheme.colorScheme
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val hidden = WindowInsets.isImeVisible && !c.active
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) c.start(scope)
    }
    fun begin() {
        keyboard?.hide()
        focus.clearFocus()
        val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (ok) c.start(scope) else permission.launch(Manifest.permission.RECORD_AUDIO)
    }
    if (hidden) return
    Surface(color = s.surfaceContainerLowest, shadowElevation = 8.dp) {
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        if (bottomInset) WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom else WindowInsetsSides.Horizontal
                    )
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (!c.active) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("VOICE ENTRY", style = EyebrowStyle, color = s.onSurfaceVariant)
                        Text(
                            c.message.ifBlank { "Speak each field and it fills in. You can type any field yourself." },
                            style = MaterialTheme.typography.bodySmall,
                            color = s.onSurfaceVariant
                        )
                    }
                    if (c.engineReady) {
                        Button(onClick = { begin() }, enabled = !c.loading) { Text("Dictate") }
                    } else {
                        EngineSetupButtons(c)
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("FIELD ${c.index + 1} OF ${c.total}", style = EyebrowStyle, color = s.onSurfaceVariant)
                    Row {
                        
                        TextButton(onClick = { c.cyclePause() }) { Text("Pause: ${c.pauseLabel}") }
                    }
                }
                Text(c.current?.spec?.label.orEmpty(), style = MaterialTheme.typography.titleMedium)
                Text(c.message, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
                Text(c.heard.ifBlank { "..." }, style = HandStyle, color = s.secondary)
                if (c.notice.isNotBlank()) Text(c.notice, style = MaterialTheme.typography.bodySmall, color = s.primary)
                if (c.timing.isNotBlank()) Text(c.timing, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { c.back() }, modifier = Modifier.weight(1f)) { Text("Back") }
                    OutlinedButton(onClick = { c.undo() }, modifier = Modifier.weight(1f)) { Text("Undo") }
                    Button(onClick = { c.commitNow() }, modifier = Modifier.weight(1f)) { Text("Next") }
                    OutlinedButton(onClick = { c.stop() }, modifier = Modifier.weight(1f)) { Text("Stop") }
                }
            }
        }
    }
}
