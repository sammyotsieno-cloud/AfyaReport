package ke.co.afyareport.ui.report

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import ke.co.afyareport.domain.Report740
import ke.co.afyareport.domain.RowKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Writes the 740 as an A4 PDF through a file the user picks. Printed like a register page. */
object ReportPdf {
    private const val W = 595
    private const val H = 842
    private const val MARGIN = 36f
    private const val ROW = 15f
    private const val COL = 50f

    fun write(context: Context, uri: Uri, title: String, period: String, report: Report740): Boolean {
        val doc = PdfDocument()
        return try {
            val serif = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            val serifBold = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            val ink = Color.rgb(24, 40, 36)

            val text = Paint().apply { isAntiAlias = true; textSize = 9.5f; color = ink; typeface = serif }
            val bold = Paint(text).apply { typeface = serifBold }
            val white = Paint(bold).apply { color = Color.WHITE }
            val head = Paint(bold).apply { textSize = 13f }
            val small = Paint(text).apply { textSize = 8f; color = Color.rgb(90, 100, 96) }
            val smallRight = Paint(small).apply { textAlign = Paint.Align.RIGHT }
            val colHead = Paint(bold).apply { textSize = 8f; textAlign = Paint.Align.RIGHT }
            val colHeadLeft = Paint(bold).apply { textSize = 8f }
            val num = Paint(text).apply { typeface = Typeface.MONOSPACE; textAlign = Paint.Align.RIGHT }
            val numBold = Paint(num).apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }

            val tint = Paint().apply { color = Color.rgb(236, 238, 234) }
            val band = Paint().apply { color = ink }
            val hair = Paint().apply { color = Color.rgb(196, 202, 198); strokeWidth = 0.5f }
            val rule = Paint().apply { color = Color.rgb(110, 120, 116); strokeWidth = 0.7f }
            val strong = Paint().apply { color = ink; strokeWidth = 1.2f }

            val xTotal = W - MARGIN
            val xFemale = xTotal - COL
            val xMale = xFemale - COL
            val xLabelEnd = xMale - COL
            val pad = 6f
            val verticals = floatArrayOf(MARGIN, xLabelEnd, xMale, xFemale, xTotal)
            val printed = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date())

            var pageNo = 0
            var page: PdfDocument.Page? = null
            var y = 0f

            fun endPage() {
                page?.let {
                    it.canvas.drawText("AfyaReport  -  printed $printed", MARGIN, H - 20f, small)
                    it.canvas.drawText("Page $pageNo", W - MARGIN, H - 20f, smallRight)
                    doc.finishPage(it)
                }
            }

            fun startPage() {
                endPage()
                pageNo += 1
                val p = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
                page = p
                val c = p.canvas
                y = MARGIN + 8f
                c.drawText(title, MARGIN, y, head)
                y += 14f
                c.drawText(period, MARGIN, y, text)
                y += 8f
                c.drawLine(MARGIN, y, xTotal, y, strong)
                y += 2.5f
                c.drawLine(MARGIN, y, xTotal, y, strong)
                y += 8f
                val top = y
                c.drawRect(MARGIN, top, xTotal, top + ROW, tint)
                c.drawText("INDICATOR", MARGIN + 4f, top + 10.5f, colHeadLeft)
                c.drawText("MALE", xMale - pad, top + 10.5f, colHead)
                c.drawText("FEMALE", xFemale - pad, top + 10.5f, colHead)
                c.drawText("TOTAL", xTotal - pad, top + 10.5f, colHead)
                for (x in verticals) c.drawLine(x, top, x, top + ROW, rule)
                c.drawLine(MARGIN, top, xTotal, top, rule)
                c.drawLine(MARGIN, top + ROW, xTotal, top + ROW, rule)
                y = top + ROW + 11f
            }

            startPage()
            report.rows.forEach { r ->
                if (y > H - MARGIN - 22f) startPage()
                val c = page!!.canvas
                val top = y - 11f
                val bottom = top + ROW
                when (r.kind) {
                    RowKind.SECTION -> {
                        c.drawRect(MARGIN, top, xTotal, bottom, band)
                        c.drawText(r.label, MARGIN + 4f, y, white)
                    }
                    RowKind.SUBHEAD -> {
                        c.drawRect(MARGIN, top, xTotal, bottom, tint)
                        c.drawLine(MARGIN, top, MARGIN, bottom, rule)
                        c.drawLine(xTotal, top, xTotal, bottom, rule)
                        c.drawLine(MARGIN, bottom, xTotal, bottom, hair)
                        c.drawText(r.label, MARGIN + 4f, y, bold)
                    }
                    else -> {
                        val isTotal = r.kind == RowKind.LINE && r.label.startsWith("Total", ignoreCase = true)
                        if (isTotal) c.drawRect(MARGIN, top, xTotal, bottom, tint)
                        for (x in verticals) c.drawLine(x, top, x, bottom, rule)
                        c.drawLine(MARGIN, bottom, xTotal, bottom, hair)
                        if (isTotal) {
                            c.drawLine(MARGIN, top, xTotal, top, strong)
                            c.drawLine(MARGIN, top + 2.2f, xTotal, top + 2.2f, strong)
                        }
                        val labelPaint = if (isTotal) bold else text
                        val indent = if (r.kind == RowKind.BAND) 18f else 4f
                        val maxW = xLabelEnd - pad - MARGIN - indent
                        var label = r.label
                        val n = labelPaint.breakText(label, true, maxW, null)
                        if (n < label.length) label = label.substring(0, maxOf(0, n - 1)) + "..."
                        c.drawText(label, MARGIN + indent, y, labelPaint)
                        val numbers = if (isTotal) numBold else num
                        c.drawText(r.male, xMale - pad, y, numbers)
                        c.drawText(r.female, xFemale - pad, y, numbers)
                        c.drawText(r.total, xTotal - pad, y, numbers)
                    }
                }
                y += ROW
            }
            // Close the table, then the signature lines.
            page!!.canvas.drawLine(MARGIN, y - 11f, xTotal, y - 11f, strong)
            if (y > H - MARGIN - 80f) startPage()
            val c = page!!.canvas
            val sy = y + 34f
            c.drawLine(MARGIN, sy, xLabelEnd - 24f, sy, strong)
            c.drawText("Prepared by", MARGIN, sy + 11f, small)
            c.drawLine(xLabelEnd, sy, xTotal, sy, strong)
            c.drawText("Date", xLabelEnd, sy + 11f, small)

            endPage()
            context.contentResolver.openOutputStream(uri)?.use { doc.writeTo(it) } != null
        } catch (e: Exception) {
            false
        } finally {
            doc.close()
        }
    }
}
