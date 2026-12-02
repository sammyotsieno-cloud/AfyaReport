package ke.co.afyareport.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import ke.co.afyareport.domain.KeySection
import ke.co.afyareport.ui.theme.Card
import ke.co.afyareport.ui.theme.EyebrowStyle

/** The printed key of a register, every section in order. */
@Composable
fun KeyBookCard(sections: List<KeySection>, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth()) {
        Column(
            Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("KEY", style = EyebrowStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            sections.forEach { s ->
                Column {
                    Text(s.title, style = MaterialTheme.typography.labelLarge, textDecoration = TextDecoration.Underline)
                    s.lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}
