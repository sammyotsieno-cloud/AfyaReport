package ke.co.afyareport.ui.visit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import ke.co.afyareport.domain.Dx
import ke.co.afyareport.ui.common.SingleChoice

/**
 * Key 3 as letter-code buttons. With one condition there is one picker. With both, or while the
 * condition is not yet chosen, there are two, one per category, and each holds a single letter.
 */
@Composable
fun DiagnosisPicker(label: String, condition: String, value: String, onChange: (String) -> Unit, error: String? = null) {
    val dm = Dx.dmPart(value)
    val htn = Dx.htnPart(value)
    when (condition) {
        "DM" -> SingleChoice(label, Dx.dmChoices, dm, { onChange(Dx.join(it, "")) }, error, showCode = true)
        "HTN" -> SingleChoice(label, Dx.htnChoices, htn, { onChange(Dx.join("", it)) }, error, showCode = true)
        else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SingleChoice("$label - diabetes, one only", Dx.dmChoices, dm, { onChange(Dx.join(it, htn)) }, error, showCode = true)
            SingleChoice("$label - hypertension, one only", Dx.htnChoices, htn, { onChange(Dx.join(dm, it)) }, null, showCode = true)
        }
    }
}
