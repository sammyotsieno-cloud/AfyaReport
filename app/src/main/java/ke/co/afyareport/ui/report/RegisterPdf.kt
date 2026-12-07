package ke.co.afyareport.ui.report

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.compose.ui.text.style.TextAlign
import ke.co.afyareport.domain.KeySection
import ke.co.afyareport.ui.theme.GridColumn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

/** Everything needed to print a register: its columns as the screen shows them, the rows in the order shown, and its key. */
class RegisterPdfSpec(
    val moh: String,
    val title: String,
    val subtitle: String,
    val columns: List<GridColumn>,
    val frozen: Int,
    val rows: List<List<String>>,
    val fileName: String,
    val keys: List<KeySection> = emptyList(),
    /** Columns marked "+" exist only in the app. They are left off the printout unless this is true. */
    val includeAppOnly: Boolean = false
)

/** Prints any register as an A4 landscape PDF that follows the printed book. */
object RegisterPdf {
    private const val W = 842
    private const val H = 595
    private const val MX = 24f
    private const val TOP = 26f
    private const val SCALE = 0.70f
    private const val LINE = 9.5f
    private const val HEAD_LINE = 8.4f
    private const val KEY_LINE = 10.5f

    private class Col(val index: Int, val col: GridColumn, val width: Float)
    private class KeyDraw(val x: Float, val y: Float, val text: String, val bold: Boolean)

    fun write(context: Context, uri: Uri, spec: RegisterPdfSpec): Boolean {
        val doc = PdfDocument()
        return try {
            draw(doc, spec)
            context.contentResolver.openOutputStream(uri)?.use { doc.writeTo(it) } != null
        } catch (e: Exception) {
            false
        } finally {
            doc.close()
        }
    }

    private fun wrap(textIn: String, paint: Paint, width: Float, maxLines: Int): List<String> {
        if (textIn.isEmpty()) return emptyList()
        val lines = ArrayList<String>()
        var rest = textIn.replace('\n', ' ').trim()
        while (rest.isNotEmpty() && lines.size < maxLines) {
            val n = max(1, paint.breakText(rest, true, width, null))
            if (n >= rest.length) {
                lines += rest
                rest = ""
                break
            }
            var cut = rest.lastIndexOf(' ', n - 1)
            if (cut <= 0) cut = n
            lines += rest.substring(0, cut).trimEnd()
            rest = rest.substring(cut).trimStart()
        }
        if (rest.isNotEmpty() && lines.isNotEmpty()) {
            var t = lines.removeAt(lines.lastIndex)
            while (t.isNotEmpty() && paint.measureText("$t...") > width) t = t.dropLast(1)
            lines += "$t..."
        }
        return lines
    }

    private fun fit(s: String, paint: Paint, width: Float): String {
        if (paint.measureText(s) <= width) return s
        var t = s
        while (t.isNotEmpty() && paint.measureText("$t.") > width) t = t.dropLast(1)
        return "$t."
    }

    private fun draw(doc: PdfDocument, spec: RegisterPdfSpec) {
        val ink = Color.rgb(24, 40, 36)
        val serif = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        val serifBold = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        val mono = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        val text = Paint().apply { isAntiAlias = true; textSize = 8f; color = ink; typeface = serif }
        val textBold = Paint(text).apply { typeface = serifBold }
        val textCenter = Paint(text).apply { textAlign = Paint.Align.CENTER }
        val textRight = Paint(text).apply { textAlign = Paint.Align.RIGHT }
        val headTitle = Paint(text).apply { textSize = 6.8f; typeface = serifBold; textAlign = Paint.Align.CENTER }
        val headLetter = Paint(text).apply { textSize = 7.5f; typeface = mono; textAlign = Paint.Align.CENTER }
        val titlePaint = Paint(text).apply { textSize = 12f; typeface = serifBold }
        val subPaint = Paint(text).apply { textSize = 8.5f }
        val small = Paint(text).apply { textSize = 7.5f; color = Color.rgb(90, 100, 96) }
        val smallRight = Paint(small).apply { textAlign = Paint.Align.RIGHT }
        val grid = Paint().apply { color = Color.rgb(150, 160, 156); strokeWidth = 0.4f }
        val strong = Paint().apply { color = ink; strokeWidth = 1.1f }
        val tint = Paint().apply { color = Color.rgb(226, 232, 222) }
        val zebra = Paint().apply { color = Color.rgb(243, 245, 240) }

        // Columns: identity columns repeat on every page, the rest are split into bands that fit the page.
        val cols = spec.columns.mapIndexedNotNull { i, c ->
            if (!spec.includeAppOnly && c.letter == "+") null else Col(i, c, c.width.value * SCALE)
        }
        val pinned = cols.take(spec.frozen.coerceIn(0, cols.size))
        val rest = cols.drop(pinned.size)
        val room = (W - 2 * MX) - pinned.sumOf { it.width.toDouble() }.toFloat()
        val bands = ArrayList<List<Col>>()
        var cur = ArrayList<Col>()
        var used = 0f
        for (c in rest) {
            if (cur.isNotEmpty() && used + c.width > room) {
                bands += cur
                cur = ArrayList()
                used = 0f
            }
            cur += c
            used += c.width
        }
        if (cur.isNotEmpty()) bands += cur
        if (bands.isEmpty()) bands += emptyList<Col>()

        // Row heights are worked out over all columns, so every band shows the same rows on its page.
        val rowLines = spec.rows.map { r ->
            max(1, cols.maxOfOrNull { c -> wrap(r.getOrElse(c.index) { "" }, text, c.width - 5f, 3).size } ?: 1)
        }
        val headLines = cols.maxOfOrNull { (if (it.col.letter.isNotBlank()) 1 else 0) + it.col.title.split('\n').size } ?: 1
        val headH = 6f + headLines * HEAD_LINE
        val tableTop = TOP + 34f
        val avail = (H - 34f) - (tableTop + headH)

        val chunks = ArrayList<IntRange>()
        if (spec.rows.isEmpty()) {
            chunks += 0 until 0
        } else {
            var start = 0
            var sum = 0f
            for (i in spec.rows.indices) {
                val h = 4f + rowLines[i] * LINE
                if (i > start && sum + h > avail) {
                    chunks += start until i
                    start = i
                    sum = 0f
                }
                sum += h
            }
            chunks += start until spec.rows.size
        }

        // The key, laid out in three columns on its own pages.
        val keyPages = ArrayList<List<KeyDraw>>()
        if (spec.keys.isNotEmpty()) {
            val gap = 16f
            val kw = (W - 2 * MX - 2 * gap) / 3
            val y0 = TOP + 40f
            val yMax = H - 40f
            var page = ArrayList<KeyDraw>()
            var colIdx = 0
            var y = y0
            for (sec in spec.keys) {
                val lines = sec.lines.flatMap { wrap(it, text, kw - 6f, 4) }
                val need = (1 + lines.size) * KEY_LINE + 6f
                if (y + need > yMax && y > y0) {
                    colIdx++
                    y = y0
                    if (colIdx == 3) {
                        keyPages += page
                        page = ArrayList()
                        colIdx = 0
                    }
                }
                val x = MX + colIdx * (kw + gap)
                page += KeyDraw(x, y + KEY_LINE, sec.title, true)
                y += KEY_LINE
                for (ln in lines) {
                    page += KeyDraw(x + 6f, y + KEY_LINE, ln, false)
                    y += KEY_LINE
                }
                y += 6f
            }
            if (page.isNotEmpty()) keyPages += page
        }

        val total = chunks.size * bands.size + keyPages.size
        val printed = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date())
        var pageNo = 0

        fun footer(c: android.graphics.Canvas, note: String) {
            c.drawText("AfyaReport  -  printed $printed", MX, H - 16f, small)
            c.drawText("Page $pageNo of $total$note", W - MX, H - 16f, smallRight)
        }

        for (chunk in chunks) {
            for (band in bands) {
                pageNo++
                val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
                val c = page.canvas
                val here = pinned + band
                c.drawText(spec.title, MX, TOP + 11f, titlePaint)
                c.drawText(spec.subtitle, MX, TOP + 24f, subPaint)

                val xs = ArrayList<Float>()
                var x = MX
                for (col in here) {
                    xs += x
                    x += col.width
                }
                val right = x

                c.drawRect(MX, tableTop, right, tableTop + headH, tint)
                here.forEachIndexed { k, col ->
                    val cx = xs[k] + col.width / 2
                    var ty = tableTop + 8.5f
                    if (col.col.letter.isNotBlank()) {
                        c.drawText(col.col.letter, cx, ty, headLetter)
                        ty += HEAD_LINE
                    }
                    col.col.title.split('\n').forEach { line ->
                        c.drawText(fit(line, headTitle, col.width - 3f), cx, ty, headTitle)
                        ty += HEAD_LINE
                    }
                }

                var y = tableTop + headH
                for (i in chunk) {
                    val h = 4f + rowLines[i] * LINE
                    if (i % 2 == 1) c.drawRect(MX, y, right, y + h, zebra)
                    val row = spec.rows[i]
                    here.forEachIndexed { k, col ->
                        val lines = wrap(row.getOrElse(col.index) { "" }, text, col.width - 5f, 3)
                        lines.forEachIndexed { li, ln ->
                            val ty = y + 3f + (li + 1) * LINE - 2.3f
                            when (col.col.align) {
                                TextAlign.Center -> c.drawText(ln, xs[k] + col.width / 2, ty, textCenter)
                                TextAlign.End -> c.drawText(ln, xs[k] + col.width - 2.5f, ty, textRight)
                                else -> c.drawText(ln, xs[k] + 2.5f, ty, text)
                            }
                        }
                    }
                    c.drawLine(MX, y + h, right, y + h, grid)
                    y += h
                }
                if (spec.rows.isEmpty()) {
                    c.drawText("No entries.", MX + 6f, y + 14f, text)
                    y += 22f
                }

                // Grid lines, the double rule under the headings, and the outer frame.
                for (k in xs.indices) c.drawLine(xs[k], tableTop, xs[k], y, grid)
                if (pinned.isNotEmpty() && band.isNotEmpty()) c.drawLine(xs[pinned.size], tableTop, xs[pinned.size], y, strong)
                c.drawLine(right, tableTop, right, y, strong)
                c.drawLine(MX, tableTop, MX, y, strong)
                c.drawLine(MX, tableTop, right, tableTop, strong)
                c.drawLine(MX, tableTop + headH, right, tableTop + headH, strong)
                c.drawLine(MX, tableTop + headH - 2.6f, right, tableTop + headH - 2.6f, strong)
                c.drawLine(MX, y, right, y, strong)

                val note = if (bands.size > 1 && band.isNotEmpty()) {
                    " - columns ${band.first().col.letter} to ${band.last().col.letter}" +
                        (if (pinned.isNotEmpty()) " (${pinned.first().col.letter} to ${pinned.last().col.letter} on every page)" else "")
                } else ""
                footer(c, note)
                doc.finishPage(page)
            }
        }

        for (items in keyPages) {
            pageNo++
            val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            val c = page.canvas
            c.drawText("Key - ${spec.moh}", MX, TOP + 11f, titlePaint)
            c.drawText("As printed under the register", MX, TOP + 24f, subPaint)
            for (k in items) c.drawText(k.text, k.x, k.y, if (k.bold) textBold else text)
            footer(c, "")
            doc.finishPage(page)
        }
    }
}
