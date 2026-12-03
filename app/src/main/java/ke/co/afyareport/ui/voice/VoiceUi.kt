@file:OptIn(ExperimentalLayoutApi::class)

package ke.co.afyareport.ui.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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

/** Walks through a register's fields one at a time, filling each from speech. Every field stays editable by hand. */
class VoiceController(
    private val appContext: Context,
    private val fields: List<FieldSpec>,
    private val values: SnapshotStateMap<String, String>
) {
    var active by mutableStateOf(false)
        private set
    var loading by mutableStateOf(false)
        private set
    var index by mutableIntStateOf(0)
        private set
    var heard by mutableStateOf("")
        private set
    var message by mutableStateOf("")
        private set
    var notice by mutableStateOf("")
        private set

    private val history = ArrayDeque<Pair<String, String?>>()

    val current: FieldSpec? get() = fields.getOrNull(index)
    val total: Int get() = fields.size

    fun start(scope: CoroutineScope) {
        if (active || loading) return
        val firstEmpty = fields.indexOfFirst { values[it.id].isNullOrBlank() }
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
        return "$how, or say skip"
    }

    private fun listen() {
        val f = current
        if (f == null) {
            finish()
            return
        }
        heard = ""
        message = prompt(f)
        VoiceEngine.listen(VoiceParse.vocabulary(f), object : VoiceEngine.Listener {
            override fun onPartial(text: String) {
                heard = text.replace("[unk]", "").trim()
            }
            override fun onFinal(text: String) {
                handle(text)
            }
            override fun onFailure(message: String) {
                this@VoiceController.message = message
                active = false
            }
        })
    }

    private fun handle(text: String) {
        val t = VoiceParse.tokens(text)
        if (t.isEmpty()) {
            listen()
            return
        }
        heard = t.joinToString(" ")
        when (VoiceParse.command(t)) {
            "next", "skip" -> { advance(); return }
            "back" -> { back(); return }
            "clear" -> { current?.let { set(it, "") }; notice = "Cleared."; listen(); return }
            "repeat" -> { listen(); return }
            "stop" -> { stop(); return }
            "undo" -> { undo(); return }
        }
        val f = current ?: return
        val v = VoiceParse.value(f, t, LocalDate.now())
        if (v == null) {
            notice = "Not understood. Try again, or say skip."
            listen()
            return
        }
        set(f, v)
        notice = "Saved: ${f.label}"
        advance()
    }

    private fun set(f: FieldSpec, v: String) {
        history.addLast(f.id to values[f.id])
        if (history.size > 50) history.removeFirst()
        if (v.isEmpty()) values.remove(f.id) else values[f.id] = v
    }

    fun advance() {
        if (index + 1 >= fields.size) finish() else { index++; listen() }
    }

    fun back() {
        if (index > 0) index--
        listen()
    }

    fun undo() {
        val last = history.removeLastOrNull()
        if (last == null) {
            notice = "Nothing to undo."
            listen()
            return
        }
        val (id, old) = last
        if (old == null) values.remove(id) else values[id] = old
        index = fields.indexOfFirst { it.id == id }.coerceAtLeast(0)
        notice = "Undone."
        listen()
    }

    private fun finish() {
        VoiceEngine.stop()
        active = false
        message = "All fields done. Check the form, then save."
    }

    fun stop() {
        VoiceEngine.stop()
        active = false
    }
}

@Composable
fun rememberVoiceController(fields: List<FieldSpec>, values: SnapshotStateMap<String, String>): VoiceController {
    val context = LocalContext.current.applicationContext
    val controller = remember { VoiceController(context, fields, values) }
    DisposableEffect(controller) { onDispose { controller.stop() } }
    return controller
}

/** The Dictate bar. Put it in a Scaffold's bottomBar. */
@Composable
fun VoiceBar(c: VoiceController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = MaterialTheme.colorScheme
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) c.start(scope)
    }
    fun begin() {
        val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (ok) c.start(scope) else permission.launch(Manifest.permission.RECORD_AUDIO)
    }
    Surface(color = s.surfaceContainerLowest, shadowElevation = 8.dp) {
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!c.active) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("VOICE ENTRY", style = EyebrowStyle, color = s.onSurfaceVariant)
                        Text(
                            c.message.ifBlank { "Speak each field and it fills in. You can type any field yourself." },
                            style = MaterialTheme.typography.bodySmall,
                            color = s.onSurfaceVariant
                        )
                    }
                    Button(onClick = { begin() }, enabled = !c.loading) { Text("Dictate") }
                }
            } else {
                Text("FIELD ${c.index + 1} OF ${c.total}", style = EyebrowStyle, color = s.onSurfaceVariant)
                Text(c.current?.label.orEmpty(), style = MaterialTheme.typography.titleMedium)
                Text(c.message, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
                Text(c.heard.ifBlank { "..." }, style = HandStyle, color = s.secondary)
                if (c.notice.isNotBlank()) Text(c.notice, style = MaterialTheme.typography.bodySmall, color = s.primary)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { c.back() }, modifier = Modifier.weight(1f)) { Text("Back") }
                    OutlinedButton(onClick = { c.advance() }, modifier = Modifier.weight(1f)) { Text("Skip") }
                    OutlinedButton(onClick = { c.undo() }, modifier = Modifier.weight(1f)) { Text("Undo") }
                    Button(onClick = { c.stop() }, modifier = Modifier.weight(1f)) { Text("Stop") }
                }
            }
        }
    }
}
