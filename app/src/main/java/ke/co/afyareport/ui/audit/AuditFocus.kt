package ke.co.afyareport.ui.audit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What the daily register should point at when it was opened from the audit. */
object AuditFocus {
    var visitId by mutableStateOf(0L)
    var columns by mutableStateOf<Set<String>>(emptySet())
    var hint by mutableStateOf("")

    fun set(visit: Long, cols: List<String>, text: String) {
        visitId = visit
        columns = cols.toSet()
        hint = text
    }

    fun clear() {
        visitId = 0L
        columns = emptySet()
        hint = ""
    }
}
