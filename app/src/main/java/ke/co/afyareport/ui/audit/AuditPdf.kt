package ke.co.afyareport.ui.audit

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import ke.co.afyareport.domain.AuditResult
import ke.co.afyareport.domain.cleanAudit
import ke.co.afyareport.domain.Severity
import kotlin.math.max

object AuditPdf {
    private const val W = 842
    private const val H = 595
    private const val MX = 28f
    private const val TOP = 30f
    private const val BOTTOM = 30f

    /** style 0 normal, 1 title, 2 heading, 3 small data, 4 blank line */
    fun lines(r: AuditResult): List<Pair<Int, String>> {
        val o = ArrayList<Pair<Int, String>>()
        val err = r.findings.count { it.severity == Severity.ERROR }
        val warn = r.findings.count { it.severity == Severity.WARN }
        val info = r.findings.count { it.severity == Severity.INFO }
        o += 1 to "AfyaReport self audit"
        o += 0 to "Generated ${r.generated}. Report month audited: ${r.period}."
        o += 0 to "Findings: $err errors, $warn warnings, $info notes. Every item is listed with a patient number (or id), the visit date and the visit id."
        o += 4 to ""
        o += 2 to "1. Findings overview"
        r.findings.forEach { o += 0 to "[${it.severity}] ${it.code} ${it.title}: ${it.count}" }
        o += 4 to ""
        o += 2 to "2. Findings in detail"
        r.findings.forEach { f ->
            o += 4 to ""
            o += 2 to "[${f.severity}] ${f.code} ${f.title} (${f.count})"
            o += 0 to f.explain
            f.items.forEachIndexed { i, s -> o += 0 to "  ${i + 1}. ${cleanAudit(s)}" }
            if (f.count > f.items.size) o += 0 to "  ... and ${f.count - f.items.size} more not listed"
        }
        o += 4 to ""
        o += 2 to "3. Report reconciliation (report vs independent recount)"
        r.recon.forEach { o += 0 to "${if (it.ok) "OK  " else "DIFF"} ${it.line} | report ${it.report} | audit ${it.audit} | ${it.verdict}" }
        o += 4 to ""
        o += 2 to "4. The report as built (kind|label|male|female|total)"
        r.reportLines.forEach { o += 3 to it }
        o += 4 to ""
        o += 2 to "5. Facts"
        r.facts.forEach { o += 0 to it }
        o += 4 to ""
        o += 2 to "6. Months"
        r.monthTable.forEach { o += 0 to it }
        o += 4 to ""
        o += 2 to "7. How complete each field is"
        r.fillRates.forEach { o += 0 to it }
        o += 4 to ""
        o += 2 to "Appendix A. Patients (P|id|number|sex|age|created|270|visits|first|last)"
        r.appendixPatients.forEach { o += 3 to it }
        o += 4 to ""
        o += 2 to "Appendix B. Visits (V|id|patientId|number|date|age|sex|F/R|kg|cm|waist|BP|cond|status|RBS|FBS|HbA1c|dx|comp|tx|footScreen|footState|footRisk|footOutcome|TBscreen|TBstatus|NHIF|TCA|remarks)"
        r.appendixVisits.forEach { o += 3 to it }
        return o
    }

    private fun wrap(text: String, paint: Paint, width: Float): List<String> {
        val out = ArrayList<String>()
        var rest = text
        var first = true
        while (rest.isNotEmpty()) {
            val pad = if (first) "" else "    "
            val avail = width - paint.measureText(pad)
            val n = max(1, paint.breakText(rest, true, avail, null))
            if (n >= rest.length) { out += pad + rest; break }
            var cut = rest.lastIndexOf(' ', n - 1)
            if (cut <= 0) cut = n
            out += pad + rest.substring(0, cut).trimEnd()
            rest = rest.substring(cut).trimStart()
            first = false
        }
        if (out.isEmpty()) out += ""
        return out
    }

    fun write(context: Context, uri: Uri, r: AuditResult): Boolean = try {
        val mono = Typeface.MONOSPACE
        val bold = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        fun paint(style: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (style == 1 || style == 2) bold else mono
            textSize = when (style) { 1 -> 14f; 2 -> 8.6f; 3 -> 6.2f; else -> 7f }
        }
        val paints = (0..4).associateWith { paint(it) }
        class Item(val style: Int, val text: String, val y: Float)
        val pages = ArrayList<ArrayList<Item>>()
        var page = ArrayList<Item>()
        var y = TOP
        for ((style, text) in lines(r)) {
            val p = paints.getValue(style)
            val h = p.textSize * 1.32f
            if (style == 2 && y + h * 3 > H - BOTTOM) { pages += page; page = ArrayList(); y = TOP }
            for (w in wrap(text, p, W - 2 * MX)) {
                if (y + h > H - BOTTOM) { pages += page; page = ArrayList(); y = TOP }
                page += Item(style, w, y + p.textSize)
                y += h
            }
        }
        pages += page
        val doc = PdfDocument()
        val foot = paints.getValue(3)
        pages.forEachIndexed { i, items ->
            val pg = doc.startPage(PdfDocument.PageInfo.Builder(W, H, i + 1).create())
            items.forEach { pg.canvas.drawText(it.text, MX, it.y, paints.getValue(it.style)) }
            pg.canvas.drawText("AfyaReport self audit - ${r.generated} - page ${i + 1} of ${pages.size}", MX, H - 14f, foot)
            doc.finishPage(pg)
        }
        context.contentResolver.openOutputStream(uri)!!.use { doc.writeTo(it) }
        doc.close()
        true
    } catch (e: Exception) {
        false
    }
}
