package ke.co.afyareport.ui.audit

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ke.co.afyareport.domain.AuditInput
import ke.co.afyareport.domain.AuditResult
import ke.co.afyareport.domain.Finding
import ke.co.afyareport.domain.Severity
import ke.co.afyareport.domain.auditRef
import ke.co.afyareport.domain.cleanAudit
import ke.co.afyareport.domain.runAudit
import ke.co.afyareport.ui.theme.AfyaTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

private val moveCodes = setOf("S08", "S01", "P06", "P07", "P08")

@Composable
fun AuditScreen(
    startMonth: YearMonth,
    load: suspend (YearMonth, Boolean) -> AuditInput,
    onBack: () -> Unit,
    onOpen: (String, String) -> Unit,
    onMoveVisit: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var month by remember { mutableStateOf(startMonth) }
    var pdfNames by remember { mutableStateOf(false) }
    var again by remember { mutableStateOf(0) }
    var result by remember { mutableStateOf<AuditResult?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(true) }
    var filter by remember { mutableStateOf<Severity?>(null) }
    var open by remember { mutableStateOf(setOf<String>()) }
    var notice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(month, again) {
        busy = true
        failure = null
        val r = withContext(Dispatchers.Default) { runCatching { runAudit(load(month, true)) } }
        result = r.getOrNull()
        failure = r.exceptionOrNull()?.let { it.javaClass.simpleName + ": " + (it.message ?: "") }
        busy = false
    }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri: Uri? ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                val r = if (pdfNames) result else runCatching { runAudit(load(month, false)) }.getOrNull()
                r != null && AuditPdf.write(context, uri, r)
            }
            notice = if (ok) "Audit PDF saved." else "The PDF could not be saved."
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { AfyaTopBar(title = "Self audit", onBack = onBack) }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { month = month.minusMonths(1) }) { Text("<") }
                Text("Report month $month", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = { month = month.plusMonths(1) }) { Text(">") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = pdfNames, onCheckedChange = { pdfNames = it })
                Text("  Put patient names in the PDF", style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = result != null && !busy, onClick = { saver.launch("AfyaReport-audit-${LocalDate.now()}.pdf") }) { Text("Export PDF") }
                OutlinedButton(onClick = { again++ }) { Text("Run again") }
            }
            notice?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            failure?.let { Text("The audit stopped: $it", color = MaterialTheme.colorScheme.error) }
            if (busy) CircularProgressIndicator()
            val r = result
            if (r != null && !busy) {
                val e = r.findings.count { it.severity == Severity.ERROR }
                val w = r.findings.count { it.severity == Severity.WARN }
                val i = r.findings.count { it.severity == Severity.INFO }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { filter = null }) { Text("All ${r.findings.size}", fontWeight = if (filter == null) FontWeight.Bold else FontWeight.Normal) }
                    TextButton(onClick = { filter = Severity.ERROR }) { Text("Errors $e", color = MaterialTheme.colorScheme.error, fontWeight = if (filter == Severity.ERROR) FontWeight.Bold else FontWeight.Normal) }
                    TextButton(onClick = { filter = Severity.WARN }) { Text("Warnings $w", fontWeight = if (filter == Severity.WARN) FontWeight.Bold else FontWeight.Normal) }
                    TextButton(onClick = { filter = Severity.INFO }) { Text("Notes $i", fontWeight = if (filter == Severity.INFO) FontWeight.Bold else FontWeight.Normal) }
                }
                val shown = r.findings.filter { filter == null || it.severity == filter }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        val bad = r.recon.count { !it.ok }
                        Text("Report check for ${r.period}: ${r.recon.size - bad} of ${r.recon.size} recounted lines agree.", style = MaterialTheme.typography.bodyMedium)
                    }
                    items(shown, key = { it.code }) { f ->
                        FindingCard(f, f.code in open, { open = if (f.code in open) open - f.code else open + f.code }, onOpen, onMoveVisit)
                    }
                }
            }
        }
    }
}

@Composable
private fun FindingCard(
    f: Finding,
    expanded: Boolean,
    toggle: () -> Unit,
    onOpen: (String, String) -> Unit,
    onMoveVisit: (String) -> Unit
) {
    val tone = when (f.severity) {
        Severity.ERROR -> MaterialTheme.colorScheme.error
        Severity.WARN -> Color(0xFF9A6200)
        Severity.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Column(Modifier.fillMaxWidth().clickable { toggle() }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${f.severity}  ${f.code}  (${f.count})", color = tone, fontWeight = FontWeight.Bold)
                Text(f.title, style = MaterialTheme.typography.bodyLarge)
            }
            if (expanded) {
                f.items.take(60).forEach { item ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            cleanAudit(item),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f).clickable { onOpen(f.code, item) }.padding(vertical = 8.dp)
                        )
                        if (f.code in moveCodes && auditRef(item).visit != null) {
                            TextButton(onClick = { onMoveVisit(item) }) { Text("Move") }
                        }
                    }
                }
                if (f.count > 60) Text("... ${f.count - 60} more are in the PDF", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
