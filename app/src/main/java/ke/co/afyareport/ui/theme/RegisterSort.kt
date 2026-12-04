package ke.co.afyareport.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/** The ways a register can be ordered. Used by every register that lists patients or visits. */
enum class RegisterSort(val label: String) {
    DATE_DESC("Date, newest first"),
    DATE_ASC("Date, oldest first"),
    NUMBER_ASC("Patient no., low to high"),
    NUMBER_DESC("Patient no., high to low")
}

/** Patient numbers compare as numbers when they are numbers (37 before 112). Blank numbers always go last. */
fun compareNumbers(a: String, b: String, descending: Boolean = false): Int {
    if (a.isBlank() || b.isBlank()) {
        return when {
            a.isBlank() && b.isBlank() -> 0
            a.isBlank() -> 1
            else -> -1
        }
    }
    val na = a.filter { it.isDigit() }.toLongOrNull()
    val nb = b.filter { it.isDigit() }.toLongOrNull()
    val c = if (na != null && nb != null && na != nb) na.compareTo(nb) else a.compareTo(b, ignoreCase = true)
    return if (descending) -c else c
}

@Composable
fun SortButton(current: RegisterSort, onChange: (RegisterSort) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { open = true }) { Text("Sort: ${current.label}") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            RegisterSort.entries.forEach { o ->
                DropdownMenuItem(text = { Text(o.label) }, onClick = { onChange(o); open = false })
            }
        }
    }
}
