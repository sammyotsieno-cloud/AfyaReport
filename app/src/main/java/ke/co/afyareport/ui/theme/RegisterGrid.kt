package ke.co.afyareport.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class GridColumn(val title: String, val width: Dp, val align: TextAlign = TextAlign.Start, val letter: String = "")

private val HeaderHeight = 92.dp
private val RowHeight = 44.dp

/**
 * A register page: printed column headings, handwritten cells, ruled grid.
 * The first [frozen] columns stay in view while the rest scroll sideways together.
 */
@Composable
fun RegisterGrid(
    columns: List<GridColumn>,
    rows: List<List<String>>,
    modifier: Modifier = Modifier,
    frozen: Int = 0,
    emptyText: String = "Nothing recorded yet.",
    onRowClick: ((Int) -> Unit)? = null
) {
    val s = MaterialTheme.colorScheme
    val hScroll = rememberScrollState()
    val pinned = frozen.coerceIn(0, columns.size)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(4.dp),
        color = s.surfaceContainerLowest,
        shadowElevation = 2.dp,
        border = BorderStroke(1.5.dp, s.outline)
    ) {
        Column(Modifier.fillMaxSize()) {
            GridLine(
                columns, pinned, hScroll, HeaderHeight,
                Modifier
                    .background(s.surfaceVariant)
                    .drawBehind {
                        val y = size.height
                        drawLine(s.onSurface, Offset(0f, y - 1.dp.toPx()), Offset(size.width, y - 1.dp.toPx()), 1.5.dp.toPx())
                        drawLine(s.onSurface, Offset(0f, y - 4.5.dp.toPx()), Offset(size.width, y - 4.5.dp.toPx()), 1.5.dp.toPx())
                    }
            ) { i, c ->
                GridCell(
                    c.width, if (c.letter.isBlank()) c.title else c.letter + "\n" + c.title,
                    MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, lineHeight = 13.sp),
                    s.onSurface, TextAlign.Center, s.outline, i == pinned - 1, 7
                )
            }
            if (rows.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(emptyText, style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant)
                }
            } else {
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    itemsIndexed(rows) { idx, row ->
                        GridLine(
                            columns, pinned, hScroll, RowHeight,
                            if (onRowClick != null) Modifier.clickable { onRowClick(idx) } else Modifier
                        ) { i, c ->
                            GridCell(
                                c.width, row.getOrElse(i) { "" },
                                HandStyle.copy(fontSize = 19.sp, lineHeight = 20.sp),
                                s.secondary, c.align, s.outlineVariant, i == pinned - 1, 2
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GridLine(
    columns: List<GridColumn>,
    pinned: Int,
    hScroll: ScrollState,
    height: Dp,
    modifier: Modifier,
    cell: @Composable (Int, GridColumn) -> Unit
) {
    Row(modifier.fillMaxWidth().height(height)) {
        Row {
            for (i in 0 until pinned) cell(i, columns[i])
        }
        Row(Modifier.weight(1f).horizontalScroll(hScroll)) {
            for (i in pinned until columns.size) cell(i, columns[i])
        }
    }
}

@Composable
private fun GridCell(
    width: Dp,
    text: String,
    style: TextStyle,
    color: Color,
    align: TextAlign,
    line: Color,
    strongRight: Boolean,
    maxLines: Int
) {
    val strong = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .width(width)
            .fillMaxHeight()
            .drawBehind {
                val w = (if (strongRight) 2.dp else 1.dp).toPx()
                drawLine(if (strongRight) strong else line, Offset(size.width - w / 2, 0f), Offset(size.width - w / 2, size.height), w)
                drawLine(line, Offset(0f, size.height - 0.5.dp.toPx()), Offset(size.width, size.height - 0.5.dp.toPx()), 1.dp.toPx())
            }
            .padding(horizontal = 6.dp),
        contentAlignment = when (align) {
            TextAlign.Center -> Alignment.Center
            TextAlign.End -> Alignment.CenterEnd
            else -> Alignment.CenterStart
        }
    ) {
        Text(text, style = style, color = color, textAlign = align, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}
