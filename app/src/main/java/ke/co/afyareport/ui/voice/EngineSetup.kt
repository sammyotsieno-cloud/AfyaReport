package ke.co.afyareport.ui.voice

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import ke.co.afyareport.ui.theme.Button
import ke.co.afyareport.ui.theme.OutlinedButton

/** One-time engine setup: download it, or use a model zip already on the phone. */
@Composable
fun EngineSetupButtons(c: VoiceController) {
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) c.importEngine(uri, scope)
    }
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Button(onClick = { c.downloadEngine(scope) }, enabled = !c.installing) { Text("Download engine") }
        OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !c.installing) { Text("Use a file") }
    }
}
