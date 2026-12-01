package ke.co.afyareport.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A bound register page: square on the spine side, rounded on the open side. */
val RegisterShape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp)

/** Dashed tear-off line along the bottom edge. */
internal fun Modifier.dashedBottom(color: Color, thickness: Dp = 2.dp): Modifier = drawWithContent {
    drawContent()
    val y = size.height - thickness.toPx() / 2
    drawLine(
        color, Offset(0f, y), Offset(size.width, y), thickness.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx()))
    )
}

/** Register page with punch holes down the left and (optionally) ruled lines. Content starts right of the holes. */
@Composable
fun RegisterPage(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    ruled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val s = MaterialTheme.colorScheme
    val line = s.outlineVariant
    val hole = s.background
    val page: @Composable () -> Unit = {
        Column(
            Modifier
                .drawBehind {
                    if (ruled) {
                        val step = 36.dp.toPx()
                        var y = step
                        while (y < size.height) {
                            drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                            y += step
                        }
                    }
                    var cy = 22.dp.toPx()
                    while (cy < size.height - 10.dp.toPx()) {
                        drawCircle(hole, 6.5.dp.toPx(), Offset(20.dp.toPx(), cy))
                        cy += 70.dp.toPx()
                    }
                }
                .padding(start = 46.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
            content = content
        )
    }
    if (onClick != null) {
        Surface(
            onClick = onClick, modifier = modifier.fillMaxWidth(), shape = RegisterShape,
            color = s.surfaceContainerLowest, shadowElevation = 3.dp, border = BorderStroke(1.dp, line)
        ) { page() }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(), shape = RegisterShape,
            color = s.surfaceContainerLowest, shadowElevation = 3.dp, border = BorderStroke(1.dp, line)
        ) { page() }
    }
}

/** Round rubber date stamp, slightly tilted. */
@Composable
fun DateStamp(top: String, big: String, bottom: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme.primary
    Column(
        modifier
            .size(70.dp)
            .rotate(-9f)
            .drawBehind {
                drawCircle(c, size.minDimension / 2 - 1.25.dp.toPx(), style = Stroke(2.5.dp.toPx()))
                drawCircle(c, size.minDimension / 2 - 6.dp.toPx(), style = Stroke(1.dp.toPx()))
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(top, style = EyebrowStyle.copy(fontSize = 9.sp), color = c)
        Text(big, style = MaterialTheme.typography.titleLarge, color = c)
        Text(bottom, style = EyebrowStyle.copy(fontSize = 9.sp), color = c)
    }
}

/** Screen header: small printed caps, big slab title, optional stamp, dashed tear-off line. */
@Composable
fun RegisterHeader(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    stamp: (@Composable () -> Unit)? = null
) {
    Row(
        modifier
            .fillMaxWidth()
            .dashedBottom(MaterialTheme.colorScheme.outline)
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(eyebrow.uppercase(), style = EyebrowStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(title, style = MaterialTheme.typography.displaySmall)
        }
        if (stamp != null) stamp()
    }
}

/** "Visits ........ 145" tally line with a dotted leader. */
@Composable
fun LeaderRow(label: String, value: String, modifier: Modifier = Modifier) {
    val dot = MaterialTheme.colorScheme.outline
    Row(modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.Bottom) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier
                .weight(1f)
                .padding(bottom = 9.dp)
                .height(2.dp)
                .drawBehind {
                    drawLine(
                        dot, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 7.dp.toPx()))
                    )
                }
        )
        Spacer(Modifier.width(6.dp))
        Text(value, style = NumeralStyle.copy(fontSize = 20.sp))
    }
}

data class IndexTab(val route: String, val label: String, val icon: ImageVector)

/** Bottom bar drawn as register index tabs; the current tab stands taller and joins the page. */
@Composable
fun IndexTabBar(tabs: List<IndexTab>, current: String?, onSelect: (String) -> Unit) {
    val s = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .background(TabBar)
            .drawWithContent {
                drawContent()
                drawLine(s.primary, Offset(0f, 0f), Offset(size.width, 0f), 2.dp.toPx())
            }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            tabs.forEach { t ->
                val on = t.route == current
                Column(
                    Modifier
                        .weight(1f)
                        .height(if (on) 58.dp else 52.dp)
                        .clip(shape)
                        .background(if (on) s.surfaceContainerLowest else TabIdle)
                        .then(if (on) Modifier.border(2.dp, s.primary, shape) else Modifier)
                        .clickable(role = Role.Tab) { onSelect(t.route) }
                        .semantics { this.selected = on },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(t.icon, contentDescription = null, tint = if (on) s.primary else TabInk, modifier = Modifier.size(22.dp))
                    Text(
                        t.label, style = MaterialTheme.typography.labelMedium,
                        color = if (on) s.primary else TabInk, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}

/** One small cell per day of the month: filled where entries exist, outlined where nothing was entered. */
@Composable
fun DayStrip(days: Int, filled: Set<Int>, today: Int, modifier: Modifier = Modifier) {
    val s = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (d in 1..days) {
            val box = Modifier.weight(1f).height(22.dp)
            when {
                d in filled -> Box(box.background(s.primary, RoundedCornerShape(2.dp)))
                d <= today -> Box(box.border(1.5.dp, s.outline, RoundedCornerShape(2.dp)))
                else -> Box(box.border(1.dp, s.outlineVariant, RoundedCornerShape(2.dp)))
            }
        }
    }
}
