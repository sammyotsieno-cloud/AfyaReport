package ke.co.afyareport.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ke.co.afyareport.domain.reportToolList
import ke.co.afyareport.ui.theme.DateStamp
import ke.co.afyareport.ui.theme.MarginCard
import ke.co.afyareport.ui.theme.RegisterHeader
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** The reporting tools currently in the app. */
@Composable
fun ReportsScreen(onOpen: (String) -> Unit) {
    val today = remember { LocalDate.now() }
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            RegisterHeader(
                eyebrow = "Monthly returns",
                title = "Reporting",
                stamp = {
                    DateStamp(
                        "REPORT",
                        today.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(),
                        today.year.toString()
                    )
                }
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "Reports are worked out from what you have recorded. Pick one to open it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                reportToolList.forEach { t ->
                    MarginCard(onClick = { onOpen(t.route) }) {
                        Text(t.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            t.about,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
