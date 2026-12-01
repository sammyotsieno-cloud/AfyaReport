package ke.co.afyareport.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

/**
 * Drop-in for material3.OutlinedTextField. The label is printed on the form; the value is
 * written in pen on a ruled baseline that turns green when you type and red on an error.
 */
@Composable
fun OutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    @Suppress("UNUSED_PARAMETER") shape: Shape? = null,
    @Suppress("UNUSED_PARAMETER") colors: TextFieldColors? = null
) {
    val s = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val lineColor = when {
        isError -> s.error
        focused -> s.primary
        else -> s.outline
    }
    Column(modifier) {
        if (label != null) {
            ProvideTextStyle(
                MaterialTheme.typography.labelLarge.copy(color = if (isError) s.error else s.onSurfaceVariant)
            ) { label() }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .drawBehind {
                    val w = (if (focused) 2.dp else 1.5.dp).toPx()
                    drawLine(lineColor, Offset(0f, size.height - w / 2), Offset(size.width, size.height - w / 2), w)
                }
                .padding(bottom = 3.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            if (leadingIcon != null) leadingIcon()
            Box(Modifier.weight(1f)) {
                if (value.isEmpty() && placeholder != null) {
                    ProvideTextStyle(HandStyle.copy(color = s.outline)) { placeholder() }
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    readOnly = readOnly,
                    textStyle = HandStyle.copy(color = if (enabled) s.secondary else s.onSurfaceVariant),
                    cursorBrush = SolidColor(s.primary),
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    singleLine = singleLine,
                    maxLines = maxLines,
                    minLines = minLines,
                    modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
                )
            }
            if (suffix != null) ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(color = s.onSurfaceVariant)) { suffix() }
            if (trailingIcon != null) trailingIcon()
        }
        if (supportingText != null) {
            ProvideTextStyle(
                MaterialTheme.typography.bodySmall.copy(color = if (isError) s.error else s.onSurfaceVariant)
            ) { supportingText() }
        }
    }
}

/** Drop-in for material3.FilterChip. A chosen option is circled in blue pen, slightly crooked. */
@Composable
fun FilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") shape: Shape? = null,
    @Suppress("UNUSED_PARAMETER") colors: Any? = null,
    @Suppress("UNUSED_PARAMETER") border: Any? = null,
    @Suppress("UNUSED_PARAMETER") elevation: Any? = null
) {
    val s = MaterialTheme.colorScheme
    val isSel = selected
    val pill = RoundedCornerShape(50)
    val ink = if (isSel) s.secondary else s.onSurface
    Row(
        modifier
            .heightIn(min = 44.dp)
            .rotate(if (isSel) -2f else 0f)
            .clip(pill)
            .background(if (isSel) s.secondaryContainer.copy(alpha = 0.5f) else s.surfaceContainerLowest)
            .border(if (isSel) 2.dp else 1.5.dp, if (isSel) s.secondary else s.outline, pill)
            .clickable(enabled = enabled, role = Role.Checkbox, onClick = onClick)
            .semantics { this.selected = isSel }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        leadingIcon?.invoke()
        ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(color = ink)) { label() }
        trailingIcon?.invoke()
    }
}
