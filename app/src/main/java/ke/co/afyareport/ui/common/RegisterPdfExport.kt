package ke.co.afyareport.ui.common

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import ke.co.afyareport.ui.report.RegisterPdf
import ke.co.afyareport.ui.report.RegisterPdfSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Gives a register its PDF export. Call the returned function with the register's [RegisterPdfSpec]:
 * the phone asks where to save the file, then the PDF is written and [onResult] gets a short message.
 */
@Composable
fun rememberRegisterPdfExport(onResult: (String) -> Unit): (RegisterPdfSpec) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<RegisterPdfSpec?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val spec = pending
        pending = null
        if (uri != null && spec != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { RegisterPdf.write(context, uri, spec) }
                onResult(if (ok) "PDF saved." else "The PDF could not be saved.")
            }
        }
    }
    return { spec ->
        pending = spec
        launcher.launch(spec.fileName)
    }
}
