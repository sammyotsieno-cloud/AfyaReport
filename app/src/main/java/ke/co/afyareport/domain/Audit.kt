package ke.co.afyareport.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs

enum class Severity { ERROR, WARN, INFO }

class AuditPatient(val id: Long, val number: String, val name: String, val sex: String, val age: Int?, val createdDay: Long)

class AuditVisit(
    val id: Long, val patientId: Long, val date: Long, val age: Int?, val sex: String, val mark: Int?,
    val weight: Double?, val height: Double?, val waist: Double?, val sys: Int?, val dia: Int?,
    val condition: String, val status: String, val rbs: Double?, val fbs: Double?, val hba1c: Double?,
    val dx: String, val comp: String, val tx: String,
    val footScreen: String, val footState: String, val footRisk: String, val riskFactors: String, val footOutcome: String,
    val tbScreen: String, val tbStatus: String, val nhif: String, val remarks: String
)

class AuditRow(val kind: String, val label: String, val male: String, val female: String, val total: String, val members: List<Long> = emptyList())

class AuditInput(
    val patients: List<AuditPatient>,
    val visits: List<AuditVisit>,
    val entries: Map<Long, Map<String, String>>,
    val tca: Map<Long, Long>,
    val today: LocalDate,
    val period: YearMonth,
    val includeNames: Boolean,
    val appFacts: List<Pair<String, String>>,
    val report: (Long, Long) -> List<AuditRow>
)

class Finding(val code: String, val severity: Severity, val title: String, val explain: String, val items: List<String>, val count: Int)

class ReconRow(val line: String, val report: String, val audit: String, val verdict: String, val ok: Boolean)

class AuditResult(
    val generated: String,
    val period: String,
    val findings: List<Finding>,
    val facts: List<String>,
    val monthTable: List<String>,
    val fillRates: List<String>,
    val recon: List<ReconRow>,
    val reportLines: List<String>,
    val appendixPatients: List<String>,
    val appendixVisits: List<String>
)

private class Rule(val code: String, val sev: Severity, val title: String, val explain: String)

private val RULES = listOf(
    Rule("P01", Severity.INFO, "Patients with no patient number", "Allowed, but such patients can only be recognised by name, age, sex and diagnosis."),
    Rule("P02", Severity.WARN, "Patients with neither number nor name", "They can never be recognised again, so a repeat visit creates a new patient."),
    Rule("P03", Severity.WARN, "Patient numbers one character apart (or two swapped)", "Often one patient entered twice with a typing slip."),
    Rule("P04", Severity.WARN, "Same name words and sex under different records", "Possible duplicate persons. Check whether they are one patient."),
    Rule("P05", Severity.INFO, "Patients with no visit at all", "Enrolled but never seen in the daily register."),
    Rule("P06", Severity.WARN, "Sex differs between visits of one patient", "Impossible for one person: one entry is wrong or two patients are merged."),
    Rule("P07", Severity.WARN, "Age does not follow the dates between visits", "Age should grow by about the years between two visits (tolerance 2 years)."),
    Rule("P08", Severity.WARN, "Patient record sex differs from the visits", "Permanent register and daily register disagree."),
    Rule("P09", Severity.WARN, "Very similar names (possibly the same person)", "Names that differ by a letter or two, same sex. Compare the ages and the paper before merging."),
    Rule("V01", Severity.ERROR, "Visit dated in the future", "The visit date is after today."),
    Rule("V02", Severity.ERROR, "Visit dated before 2015", "Almost certainly a wrong year."),
    Rule("V03", Severity.WARN, "Age missing", "Needed for the age bands of the 740."),
    Rule("V04", Severity.ERROR, "Age impossible", "Below 0 or above 120."),
    Rule("V05", Severity.WARN, "Sex missing", "Needed for the male/female columns."),
    Rule("V06", Severity.WARN, "Condition missing", "The 740 cannot place the visit under diabetes, hypertension or both."),
    Rule("V07", Severity.WARN, "Key 2 status missing", "The 740 splits new from known by this field."),
    Rule("V08", Severity.WARN, "Diagnosis (Key 3) missing", "Patients without a diagnosis fall out of the 740 age bands."),
    Rule("V09", Severity.ERROR, "Diagnosis does not fit the condition", "Diabetes visit with e/f, or hypertension visit with a-d."),
    Rule("V10", Severity.WARN, "Condition BOTH but only one kind of diagnosis", "A co-morbid visit should carry a diabetes and a hypertension diagnosis."),
    Rule("V11", Severity.ERROR, "Blood pressure impossible or incomplete", "Systolic not above diastolic, outside 60-270 / 30-170, or only one number."),
    Rule("V12", Severity.WARN, "Hypertension visit without a blood pressure", "BP is the core measurement of a hypertension visit."),
    Rule("V13", Severity.WARN, "Weight, height or waist implausible", "Weight 2-250 kg, height 40-230 cm, waist 30-200 cm expected."),
    Rule("V14", Severity.INFO, "Height missing", "BMI cannot be worked out without height."),
    Rule("V15", Severity.WARN, "Blood sugar outside 1.5-30 mmol/L", "Probably a decimal or typing slip."),
    Rule("V16", Severity.ERROR, "HbA1c impossible (below 3 or above 20)", "Cannot be a real result."),
    Rule("V17", Severity.WARN, "HbA1c above 15", "Possible but rare. Check against the paper."),
    Rule("V18", Severity.INFO, "Diabetic visit with no sugar and no HbA1c", "No glucose information at all."),
    Rule("V19", Severity.WARN, "Treatment (Key 5) missing", "The treatment lines of the 740 miss this patient."),
    Rule("V20", Severity.WARN, "Hypertension-only patient on diabetes treatment", "Treatment b, c or d on a visit with no diabetes."),
    Rule("V21", Severity.WARN, "Diabetes-only patient on an antihypertensive", "Treatment e on a visit with no hypertension."),
    Rule("V22", Severity.WARN, "Foot fields filled on a non-diabetic visit", "Foot screening applies to diabetes only."),
    Rule("V23", Severity.WARN, "Diabetic visit with foot screening not recorded", "Lowers the foot screening count of the 740."),
    Rule("V24", Severity.WARN, "Footcare outcome without a diabetic foot", "An outcome needs a new or known diabetic foot."),
    Rule("V25", Severity.WARN, "Foot risk factors filled but risk is not high", "Risk factors were recorded but Key 6 is not B."),
    Rule("V26", Severity.WARN, "TB status without TB screening", "A TB result exists but screening is not Y."),
    Rule("V27", Severity.INFO, "TB screening not recorded", "Lowers the TB screening count of the 740."),
    Rule("V28", Severity.INFO, "NHIF not recorded", "Lowers the NHIF count of the 740."),
    Rule("V29", Severity.WARN, "Complication code invalid", "Expected a letter a-h or j-o followed by 1 (new) or 2 (pre-existing)."),
    Rule("V30", Severity.WARN, "A 'new' complication recorded again for the same patient", "Should be 'pre-existing' after the first time."),
    Rule("V31", Severity.WARN, "Nearly empty visit", "Four or fewer core fields filled."),
    Rule("S01", Severity.WARN, "Same patient twice on one day", "Duplicate entry or two different people merged."),
    Rule("S02", Severity.INFO, "Patients seen two or more times in a month", "Listed so each can be checked against F/R marks."),
    Rule("S03", Severity.WARN, "Marked F but the patient has an earlier visit", "F means the patient's first contact with the clinic, so only their earliest visit can carry it."),
    Rule("S05", Severity.INFO, "F/R mark not recorded", "Visit for the month is blank."),
    Rule("S06", Severity.WARN, "'Newly diagnosed' recorded in more than one month", "Inflates the newly diagnosed lines of the 740."),
    Rule("S07", Severity.WARN, "'Newly diagnosed' after 'previously known'", "Status moved backwards."),
    Rule("S08", Severity.WARN, "Condition changed between visits", "Diabetes, hypertension or both differs from the earlier visit."),
    Rule("S09", Severity.INFO, "Diagnosis changed between visits", "Check the new letter is intended."),
    Rule("S10", Severity.INFO, "TCA date passed with no later visit", "Possible defaulter. The days overdue are shown."),
    Rule("S11", Severity.INFO, "Not seen for more than 90 days", "Last visit is over 90 days ago."),
    Rule("S12", Severity.WARN, "Height changed by more than 3 cm", "Adult height should not change."),
    Rule("S13", Severity.WARN, "Weight changed by more than 15 kg within 60 days", "Likely a typing slip."),
    Rule("S14", Severity.INFO, "Newly diagnosed but marked R", "A new diagnosis is usually made at the first contact. Check the F/R mark and the status."),
    Rule("R01", Severity.INFO, "Patients with visits but no permanent register entry", "Not yet enrolled on the MOH 270."),
    Rule("R02", Severity.WARN, "Enrolment date after the first visit", "Enrolment cannot be later than the first visit."),
    Rule("R03", Severity.WARN, "Date of birth does not match visit age", "More than 2 years apart."),
    Rule("R04", Severity.WARN, "Enrolment diagnosis does not match the visits", "The 270 says diabetes (or hypertension) but no visit shows it."),
    Rule("R05", Severity.WARN, "Phone number format unusual", "Expected 07xx, 01xx or +254 followed by 8 digits."),
    Rule("R06", Severity.INFO, "Phone number shared by several patients", "Normal for families, odd otherwise."),
    Rule("R07", Severity.WARN, "Year of diagnosis impossible", "In the future or before the birth year."),
    Rule("R08", Severity.WARN, "NHIF differs between the 270 and the latest visit", "The two registers disagree.")
)

private fun nearSame(a: String, b: String): Boolean {
    if (a == b) return false
    val la = a.length
    val lb = b.length
    if (abs(la - lb) > 1) return false
    if (la == lb) {
        var diff = 0
        var first = -1
        for (i in 0 until la) if (a[i] != b[i]) { diff++; if (first < 0) first = i }
        if (diff == 1) return true
        return diff == 2 && first + 1 < la && a[first] == b[first + 1] && a[first + 1] == b[first]
    }
    val s = if (la < lb) a else b
    val l = if (la < lb) b else a
    var i = 0
    while (i < s.length && s[i] == l[i]) i++
    return s.substring(i) == l.substring(i + 1)
}

fun runAudit(inp: AuditInput): AuditResult {
    val todayDay = inp.today.toEpochDay()
    val pById = inp.patients.associateBy { it.id }
    val vByP = inp.visits.groupBy { it.patientId }
    val hits = LinkedHashMap<String, MutableList<String>>()
    fun flag(code: String, text: String) { hits.getOrPut(code) { ArrayList() }.add(text) }
    fun day(d: Long): String = LocalDate.ofEpochDay(d).toString()
    fun ym(d: Long): YearMonth = YearMonth.from(LocalDate.ofEpochDay(d))
    fun who(p: AuditPatient?): String {
        if (p == null) return "unknown"
        val n = p.number.ifBlank { "id${p.id}" }
        val tag = "<<p${p.id}>>"
        return if (inp.includeNames && p.name.isNotBlank()) "$tag$n ${p.name}" else "$tag$n"
    }
    fun vl(v: AuditVisit) = "<<v${v.id}>>${who(pById[v.patientId])} ${day(v.date)} (visit ${v.id})"
    fun parts(s: String) = s.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    val order = compareBy<AuditVisit>({ it.date }, { it.id })
    val dmL = setOf("a", "b", "c", "d")
    val htnL = setOf("e", "f")

    // ---------- patients ----------
    for (p in inp.patients) {
        val nv = vByP[p.id]?.size ?: 0
        if (p.number.isBlank()) flag("P01", "${who(p)}: $nv visits")
        if (p.number.isBlank() && p.name.isBlank()) flag("P02", "id${p.id}: $nv visits")
        if (nv == 0) flag("P05", "${who(p)} (record created ${day(p.createdDay)})")
    }
    val numbered = inp.patients.filter { it.number.length >= 3 }
    for (i in numbered.indices) for (j in i + 1 until numbered.size) {
        if (nearSame(numbered[i].number.lowercase(), numbered[j].number.lowercase())) flag("P03", "${who(numbered[i])} ~ ${who(numbered[j])}")
    }
    fun nameKey(n: String) = n.lowercase().replace(Regex("[^a-z ]"), " ").split(' ').filter { it.length > 1 }.sorted().joinToString(" ")
    inp.patients.filter { it.name.isNotBlank() }.groupBy { nameKey(it.name) + "|" + it.sex }
        .filter { it.key.substringBefore('|').contains(' ') && it.value.size > 1 }
        .forEach { (_, g) -> flag("P04", g.joinToString(" | ") { who(it) + " " + it.sex + (it.age?.let { a -> " age $a" } ?: "") }) }

    fun nameTokens(n: String) = n.lowercase().replace(Regex("[^a-z ]"), " ").split(' ').filter { it.length > 1 }
    val named = inp.patients.filter { it.name.isNotBlank() }
    for (i in named.indices) for (j in i + 1 until named.size) {
        val a = named[i]
        val b = named[j]
        if (a.sex.isNotBlank() && b.sex.isNotBlank() && a.sex != b.sex) continue
        val ta = nameTokens(a.name)
        val tb = nameTokens(b.name)
        if (ta.size < 2 || tb.size < 2 || ta.sorted() == tb.sorted()) continue
        val hit = ta.count { x -> tb.any { y -> x == y || nearSame(x, y) } }
        if (hit >= minOf(ta.size, tb.size)) flag("P09", "${who(a)} ${a.sex} ${a.age ?: "?"} ~ ${who(b)} ${b.sex} ${b.age ?: "?"}")
    }

    // ---------- per patient sequences ----------
    for ((pid, raw) in vByP) {
        val p = pById[pid]
        val vs = raw.sortedWith(order)
        val sexes = vs.map { it.sex }.filter { it.isNotBlank() }.toSet()
        if (sexes.size > 1) flag("P06", "${who(p)}: ${sexes.joinToString("/")}")
        if (p != null && p.sex.isNotBlank() && sexes.isNotEmpty() && p.sex !in sexes) flag("P08", "${who(p)}: record ${p.sex}, visits ${sexes.joinToString("/")}")
        vs.groupBy { it.date }.filter { it.value.size > 1 }.forEach { (d, g) -> flag("S01", "${who(p)} ${day(d)} x${g.size}") }
        vs.groupBy { ym(it.date) }.forEach { (m, g) ->
            if (g.size >= 2) flag("S02", "${who(p)} $m: ${g.size} visits (${g.joinToString(", ") { day(it.date).takeLast(5) }})")
        }
        vs.forEachIndexed { k, v ->
            val mark = v.mark
            if (mark == null) flag("S05", vl(v))
            else if (mark <= 1 && k > 0) flag("S03", "${vl(v)} marked F but the patient has an earlier visit (visit ${k + 1})")
        }
        val aMonths = vs.filter { it.status == "a" }.map { ym(it.date) }.toSet()
        if (aMonths.size > 1) flag("S06", "${who(p)}: new in ${aMonths.sorted().joinToString(", ")}")
        var seenB = false
        for (v in vs) {
            if (v.status == "b") seenB = true
            if (v.status == "a" && seenB) flag("S07", vl(v))
        }
        for (i in 1 until vs.size) {
            val a = vs[i - 1]
            val b = vs[i]
            if (a.condition.isNotBlank() && b.condition.isNotBlank() && a.condition != b.condition) flag("S08", "${who(p)} ${day(b.date)}: ${a.condition} to ${b.condition}")
            if (a.dx.isNotBlank() && b.dx.isNotBlank() && a.dx != b.dx) flag("S09", "${who(p)} ${day(b.date)}: ${a.dx} to ${b.dx}")
            val ha = a.height
            val hb = b.height
            if (ha != null && hb != null && abs(ha - hb) > 3) flag("S12", "${who(p)}: $ha to $hb cm")
            val wa = a.weight
            val wb = b.weight
            if (wa != null && wb != null && abs(wa - wb) > 15 && b.date - a.date <= 60) flag("S13", "${who(p)}: $wa to $wb kg in ${b.date - a.date} days")
            val aa = a.age
            val ab = b.age
            if (aa != null && ab != null) {
                val years = (b.date - a.date) / 365.25
                if (abs((ab - aa) - years) > 2.0) flag("P07", "${who(p)}: age $aa on ${day(a.date)}, $ab on ${day(b.date)}")
            }
        }
        val seenNew = HashSet<String>()
        for (v in vs) for (c in parts(v.comp)) if (c.endsWith("1") && !seenNew.add(c)) flag("V30", "${vl(v)} $c")
        val last = vs.last()
        val t = inp.tca[last.id]
        if (t != null && t < todayDay && last.date < t) flag("S10", "${who(p)}: TCA ${day(t)}, ${todayDay - t} days overdue, last seen ${day(last.date)}")
        if (todayDay - last.date > 90) flag("S11", "${who(p)}: last seen ${day(last.date)}")
    }

    // ---------- every visit ----------
    val dateFloor = LocalDate.of(2015, 1, 1).toEpochDay()
    val codeOk = Regex("[a-hj-o][12]")
    for (v in inp.visits) {
        val lab = vl(v)
        val dm = v.condition == "DM" || v.condition == "BOTH"
        val htn = v.condition == "HTN" || v.condition == "BOTH"
        if (v.date > todayDay) flag("V01", lab)
        if (v.date < dateFloor) flag("V02", lab)
        val age = v.age
        if (age == null) flag("V03", lab) else if (age < 0 || age > 120) flag("V04", "$lab age $age")
        if (v.sex.isBlank()) flag("V05", lab)
        if (v.condition.isBlank()) flag("V06", lab)
        if (v.status.isBlank()) flag("V07", lab)
        if (v.status == "a" && (v.mark ?: 0) >= 2) flag("S14", lab)
        val letters = parts(v.dx).flatMap { it.map { ch -> ch.toString() } }
        if (v.dx.isBlank()) flag("V08", lab) else {
            val hasDm = letters.any { it in dmL }
            val hasHtn = letters.any { it in htnL }
            if ((v.condition == "DM" && hasHtn) || (v.condition == "HTN" && hasDm)) flag("V09", "$lab condition ${v.condition}, diagnosis ${v.dx}")
            if (v.condition == "BOTH" && !(hasDm && hasHtn)) flag("V10", "$lab diagnosis ${v.dx}")
        }
        val s = v.sys
        val d = v.dia
        if (s != null && d != null) {
            if (s <= d || s !in 60..270 || d !in 30..170) flag("V11", "$lab BP $s/$d")
        } else if ((s == null) != (d == null)) flag("V11", "$lab only one BP number ($s/$d)")
        if (htn && s == null) flag("V12", lab)
        val w = v.weight
        if (w != null && (w < 2 || w > 250)) flag("V13", "$lab weight $w")
        val h = v.height
        if (h != null && (h < 40 || h > 230)) flag("V13", "$lab height $h")
        val wc = v.waist
        if (wc != null && (wc < 30 || wc > 200)) flag("V13", "$lab waist $wc")
        if (h == null) flag("V14", lab)
        v.rbs?.let { if (it < 1.5 || it > 30) flag("V15", "$lab RBS $it") }
        v.fbs?.let { if (it < 1.5 || it > 30) flag("V15", "$lab FBS $it") }
        v.hba1c?.let { if (it < 3 || it > 20) flag("V16", "$lab HbA1c $it") else if (it > 15) flag("V17", "$lab HbA1c $it") }
        if (dm && v.rbs == null && v.fbs == null && v.hba1c == null) flag("V18", lab)
        val tx = parts(v.tx).toSet()
        if (v.tx.isBlank()) flag("V19", lab)
        if (v.condition == "HTN" && tx.any { it in setOf("b", "c", "d") }) flag("V20", "$lab treatment ${v.tx}")
        if (v.condition == "DM" && "e" in tx) flag("V21", "$lab treatment ${v.tx}")
        val footAny = v.footScreen.isNotBlank() || v.footState.isNotBlank() || v.footRisk.isNotBlank() || v.footOutcome.isNotBlank()
        if (!dm && footAny) flag("V22", lab)
        if (dm && v.footScreen.isBlank()) flag("V23", lab)
        if (v.footOutcome.isNotBlank() && v.footState.uppercase() !in setOf("NEW", "KNOWN")) flag("V24", "$lab outcome ${v.footOutcome}, foot ${v.footState}")
        if (v.riskFactors.isNotBlank() && !v.footRisk.equals("B", true)) flag("V25", "$lab risk ${v.footRisk}, factors ${v.riskFactors}")
        if (v.tbStatus.isNotBlank() && !v.tbScreen.equals("Y", true)) flag("V26", "$lab TB status ${v.tbStatus}")
        if (v.tbScreen.isBlank()) flag("V27", lab)
        if (v.nhif.isBlank()) flag("V28", lab)
        val badCodes = parts(v.comp).filter { !codeOk.matches(it) }
        if (badCodes.isNotEmpty()) flag("V29", "$lab ${badCodes.joinToString(",")}")
        val filled = listOf(v.age != null, v.sex.isNotBlank(), v.weight != null, v.height != null, v.sys != null, v.condition.isNotBlank(), v.status.isNotBlank(), v.dx.isNotBlank(), v.tx.isNotBlank(), v.nhif.isNotBlank(), v.tbScreen.isNotBlank()).count { it }
        if (filled <= 4) flag("V31", "$lab ($filled fields)")
    }

    // ---------- permanent register against visits ----------
    val phoneOwners = HashMap<String, MutableList<String>>()
    val phoneOk = Regex("^(\\+?254|0)[17][0-9]{8}$")
    for (p in inp.patients) {
        val vs = (vByP[p.id] ?: emptyList()).sortedWith(order)
        val e = inp.entries[p.id]
        if (e == null) { if (vs.isNotEmpty()) flag("R01", who(p)); continue }
        val enrol = e["date"]?.toLongOrNull()
        if (enrol != null && vs.isNotEmpty() && enrol > vs.first().date) flag("R02", "${who(p)}: enrolled ${day(enrol)}, first visit ${day(vs.first().date)}")
        val dob = e["dob"]?.toLongOrNull()
        if (dob != null) {
            val born = LocalDate.ofEpochDay(dob)
            vs.firstOrNull { it.age != null }?.let { v ->
                val exp = ChronoUnit.YEARS.between(born, LocalDate.ofEpochDay(v.date))
                if (abs(exp - (v.age ?: 0)) > 2) flag("R03", "${who(p)}: born ${day(dob)} gives age $exp on ${day(v.date)}, visit says ${v.age}")
            }
        }
        val ids = (e["diagnosis"] ?: "").split(',').map { it.trim().uppercase() }.filter { it.isNotEmpty() }
        val conds = vs.map { it.condition }.toSet()
        if (vs.isNotEmpty()) {
            if (ids.any { it in setOf("T1DM", "T2DM", "GDM", "DM_OTHER") } && "DM" !in conds && "BOTH" !in conds) flag("R04", "${who(p)}: 270 has diabetes, visits show ${conds.joinToString("/")}")
            if (ids.any { it in setOf("HTN", "PREECLAMPSIA") } && "HTN" !in conds && "BOTH" !in conds) flag("R04", "${who(p)}: 270 has hypertension, visits show ${conds.joinToString("/")}")
        }
        val ph = (e["phone"] ?: "").filter { it.isDigit() || it == '+' }
        if (ph.isNotEmpty()) {
            if (!phoneOk.matches(ph)) flag("R05", "${who(p)}: $ph")
            phoneOwners.getOrPut(ph) { ArrayList() }.add(who(p))
        }
        val yr = (e["yearOfDiagnosis"] ?: "").trim().toIntOrNull()
        if (yr != null && yr in 1000..9999) {
            val bornYear = dob?.let { LocalDate.ofEpochDay(it).year }
            if (yr > inp.today.year || (bornYear != null && yr < bornYear)) flag("R07", "${who(p)}: year $yr")
        }
        val n270 = (e["nhif"] ?: "").trim().uppercase()
        val nLast = vs.lastOrNull { it.nhif.isNotBlank() }?.nhif?.uppercase()
        if (n270.isNotEmpty() && nLast != null && n270 != nLast) flag("R08", "${who(p)}: 270 $n270, latest visit $nLast")
    }
    phoneOwners.filter { it.value.size > 1 }.forEach { (ph, o) -> flag("R06", "$ph: ${o.joinToString(", ")}") }

    val findings = ArrayList<Finding>()
    for (r in RULES) hits[r.code]?.let { findings += Finding(r.code, r.sev, r.title, r.explain, it.take(300), it.size) }
    fun extra(code: String, sev: Severity, title: String, explain: String, items: List<String>) {
        if (items.isNotEmpty()) findings += Finding(code, sev, title, explain, items.take(300), items.size)
    }

    // ---------- report reconciliation ----------
    val from = inp.period.atDay(1).toEpochDay()
    val to = inp.period.atEndOfMonth().toEpochDay()
    val recon = ArrayList<ReconRow>()
    val reportLines = ArrayList<String>()
    val built = runCatching { inp.report(from, to) }
    val rows = built.getOrNull()
    if (rows == null) {
        extra("Q00", Severity.ERROR, "The monthly report could not be built", "Building the 740 threw an error, so nothing could be reconciled.", listOf(built.exceptionOrNull()?.toString() ?: "unknown error"))
    } else {
        rows.forEach { reportLines += "${it.kind}|${it.label}|${it.male}|${it.female}|${it.total}" + if (it.members.isEmpty()) "" else "|ids:" + it.members.joinToString(",") }
        val inP = inp.visits.filter { it.date in from..to }
        val upTo = inp.visits.filter { it.date <= to }
        fun latest(list: List<AuditVisit>): Map<Long, AuditVisit> = list.groupBy { it.patientId }.mapValues { e -> e.value.maxWithOrNull(order)!! }
        val latestP = latest(inP)
        val latestAll = latest(upTo)
        fun sect(pid: Long): String {
            val vs = (vByP[pid] ?: emptyList()).filter { it.date <= to }
            val dm = vs.any { it.condition == "DM" || it.condition == "BOTH" }
            val htn = vs.any { it.condition == "HTN" || it.condition == "BOTH" }
            return if (dm && htn) "BOTH" else if (dm) "DM" else if (htn) "HTN" else ""
        }
        fun cond(m: Map<Long, AuditVisit>, c: String): Set<Long> = m.keys.filter { sect(it) == c }.toSet()
        fun sexOf(pid: Long): String = (vByP[pid] ?: emptyList()).sortedWith(order).lastOrNull { it.sex.isNotBlank() }?.sex ?: pById[pid]?.sex.orEmpty()
        fun mf(ids: Set<Long>) = Triple(ids.count { sexOf(it) == "M" }, ids.count { sexOf(it) == "F" }, ids.size)
        fun ids(list: List<AuditVisit>, f: (AuditVisit) -> Boolean): Set<Long> = list.filter(f).map { it.patientId }.toSet()

        fun line(key: String, period: Set<Long>, history: Set<Long>?, expectHistory: Boolean) {
            val row = rows.firstOrNull { it.kind != "BAND" && it.total.toIntOrNull() != null && it.label.contains(key, ignoreCase = true) }
            if (row == null) { recon += ReconRow(key, "-", "-", "line not found in the report", false); return }
            val rt = row.total.toInt()
            val a = mf(period)
            val b = history?.let { mf(it) }
            val expected = if (expectHistory && b != null) b else a
            val other = if (expectHistory) a else b
            val sexOk = (row.male.toIntOrNull() ?: expected.first) == expected.first && (row.female.toIntOrNull() ?: expected.second) == expected.second
            val verdict: String
            var ok = false
            if (rt == expected.third && sexOk) { verdict = "agrees"; ok = true }
            else if (rt == expected.third) verdict = "total agrees but the male/female split differs"
            else if (other != null && rt == other.third) verdict = if (expectHistory) "equals the patients seen in the period, not everyone in care" else "equals the count to date, not the period"
            else verdict = "matches neither count"
            val auditText = "period ${a.third} (${a.first}M ${a.second}F)" + (b?.let { "; to date ${it.third} (${it.first}M ${it.second}F)" } ?: "")
            recon += ReconRow(row.label, "${row.male}M ${row.female}F total ${row.total}", auditText, verdict, ok)
        }
        fun newEver(c: String) = ids(upTo) { it.condition == c && it.status == "a" }
        line("Cumulative no. of diabetes", cond(latestP, "DM"), cond(latestAll, "DM"), true)
        line("Cumulative no. of hypertension", cond(latestP, "HTN"), cond(latestAll, "HTN"), true)
        line("Cumulative no. of co-morbid", cond(latestP, "BOTH"), cond(latestAll, "BOTH"), true)
        line("newly diagnosed diabetes", ids(inP) { it.condition == "DM" && it.status == "a" }, newEver("DM"), false)
        line("newly diagnosed hypertension", ids(inP) { it.condition == "HTN" && it.status == "a" }, newEver("HTN"), false)
        line("Newly diagnosed co-morbid", ids(inP) { it.condition == "BOTH" && it.status == "a" }, newEver("BOTH"), false)
        line("screened for tuberculosis", ids(inP) { it.tbScreen.equals("Y", true) }, ids(upTo) { it.tbScreen.equals("Y", true) }, false)
        line("enrolled with NHIF", ids(inP) { it.nhif.equals("Y", true) }, ids(upTo) { it.nhif.equals("Y", true) }, false)
        line("screened for diabetic foot", ids(inP) { (it.condition == "DM" || it.condition == "BOTH") && it.footScreen.equals("Y", true) }, ids(upTo) { (it.condition == "DM" || it.condition == "BOTH") && it.footScreen.equals("Y", true) }, false)
        line("done HbA1c", ids(inP) { it.hba1c != null }, ids(upTo) { it.hba1c != null }, false)
        fun high(v: AuditVisit) = (v.sys ?: 0) >= 140 || (v.dia ?: 0) >= 90
        line("high BP", ids(inP) { high(it) }, ids(upTo) { high(it) }, false)
        fun txSet(pid: Long): Set<String> = parts(latestP[pid]?.tx ?: "").toSet()
        val diabetics = latestP.keys.filter { sect(it) == "DM" || sect(it) == "BOTH" }
        line("on antihypertensives", latestP.keys.filter { "e" in txSet(it) }.toSet(), null, false)
        line("patients on insulin", diabetics.filter { val t = txSet(it); "d" in t && "c" !in t && "b" !in t }.toSet(), null, false)
        line("patients on OGLAs", diabetics.filter { val t = txSet(it); "b" in t && "c" !in t && "d" !in t }.toSet(), null, false)
        line("patients on both", diabetics.filter { val t = txSet(it); "c" in t || ("b" in t && "d" in t) }.toSet(), null, false)
        extra("Q04", Severity.ERROR, "Report line disagrees with an independent recount",
            "Each line was recounted from the raw visits (period = visits in the chosen month, to date = visits up to month end). Insulin and OGLA definitions are assumed (insulin = c or d, OGLA = b or c).",
            recon.filter { !it.ok }.map { "${it.line}: report ${it.report}; audit ${it.audit}; ${it.verdict}" })

        fun total(key: String) = rows.firstOrNull { it.kind != "BAND" && it.label.contains(key, true) }?.total?.toIntOrNull()
        val q3 = ArrayList<String>()
        for ((n, k, c) in listOf(Triple("newly diagnosed diabetes", "known diabetes", "Cumulative no. of diabetes"), Triple("newly diagnosed hypertension", "known hypertension", "Cumulative no. of hypertension"), Triple("Newly diagnosed co-morbid", "known co-morbid", "Cumulative no. of co-morbid"))) {
            val a = total(n); val b = total(k); val t = total(c)
            if (a != null && b != null && t != null && a + b > t) q3 += "new $a + known $b = ${a + b}, more than cumulative $t ($c)"
        }
        var head: String? = null
        var sum = 0
        val sums = ArrayList<Pair<String, Int>>()
        for (r in rows) {
            if (r.kind == "SUBHEAD") { head?.let { sums += it to sum }; head = r.label; sum = 0 }
            else if (r.kind == "BAND") sum += r.total.toIntOrNull() ?: 0
            else head?.let { sums += it to sum; head = null }
        }
        head?.let { sums += it to sum }
        val htnSum = sums.firstOrNull { it.first.contains("hypertension", true) }?.second
        val htnTotal = (total("newly diagnosed hypertension") ?: 0) + (total("known hypertension") ?: 0)
        if (htnSum != null && htnSum != htnTotal) q3 += "hypertension age bands add to $htnSum but the patients seen this month (new plus known) are $htnTotal"
        val dmBands = sums.filter { it.first.contains("Type", true) }.sumOf { it.second }
        val dmExtra = (total("gestational") ?: 0) + (total("secondary to other") ?: 0)
        val dmTotal = (total("newly diagnosed diabetes") ?: 0) + (total("known diabetes") ?: 0)
        if (dmBands + dmExtra != dmTotal) q3 += "diabetes types plus gestational and secondary add to ${dmBands + dmExtra} but the patients seen this month (new plus known) are $dmTotal"
        rows.filter { it.kind != "SUBHEAD" && it.kind != "SECTION" }.forEach {
            val m = it.male.toIntOrNull(); val f = it.female.toIntOrNull(); val t = it.total.toIntOrNull()
            if (m != null && f != null && t != null && m + f != t) q3 += "${it.label}: male $m + female $f is not total $t"
        }
        extra("Q03", Severity.ERROR, "The report does not add up internally", "New plus known must equal cumulative, bands must add to their total, and male plus female must equal the total.", q3)

        fun nonZero(list: List<AuditRow>, skipHistory: Boolean) = list.filter { r ->
            r.kind != "SECTION" && r.kind != "SUBHEAD" && (r.total.toIntOrNull() ?: 0) != 0 &&
                !(skipHistory && (r.kind == "BAND" || r.label.contains("umulative", true) || r.label.contains("known", true)))
        }.map { "${it.label}: ${it.total}" }
        runCatching { inp.report(LocalDate.of(1990, 1, 1).toEpochDay(), LocalDate.of(1990, 1, 31).toEpochDay()) }.getOrNull()?.let {
            extra("Q01", Severity.ERROR, "Report for Jan 1990 (before any data) is not all zero", "A month with no visits must show zero on every line. A non-zero line ignores the period.", nonZero(it, false))
        }
        runCatching { inp.report(LocalDate.of(2100, 1, 1).toEpochDay(), LocalDate.of(2100, 1, 31).toEpochDay()) }.getOrNull()?.let {
            extra("Q02", Severity.ERROR, "Report for Jan 2100 (no visits) shows activity", "Only the cumulative lines may be non-zero for a month with no visits. These lines count history instead of the month.", nonZero(it, true))
        }
    }

    // ---------- facts, tables, appendices ----------
    val facts = ArrayList<String>()
    inp.appFacts.forEach { facts += "${it.first}: ${it.second}" }
    facts += "patients: ${inp.patients.size} (with number ${inp.patients.count { it.number.isNotBlank() }}, with name ${inp.patients.count { it.name.isNotBlank() }})"
    facts += "visits: ${inp.visits.size} from ${inp.visits.minOfOrNull { it.date }?.let { day(it) } ?: "-"} to ${inp.visits.maxOfOrNull { it.date }?.let { day(it) } ?: "-"}"
    facts += "visits by condition: " + inp.visits.groupBy { it.condition.ifBlank { "(blank)" } }.map { "${it.key} ${it.value.size}" }.joinToString(", ")
    facts += "visits by sex: " + inp.visits.groupBy { it.sex.ifBlank { "(blank)" } }.map { "${it.key} ${it.value.size}" }.joinToString(", ")
    facts += "permanent register entries: ${inp.entries.size}; visits with a TCA: ${inp.tca.size}"
    facts += "report period audited: ${inp.period}; names in this file: ${if (inp.includeNames) "yes" else "no"}"

    val monthTable = ArrayList<String>()
    inp.visits.groupBy { ym(it.date) }.toSortedMap().forEach { (m, g) ->
        val multi = g.groupBy { it.patientId }.count { it.value.size >= 2 }
        monthTable += "$m visits=${g.size} patients=${g.map { it.patientId }.toSet().size} patientsWith2+=$multi F=${g.count { it.mark == 1 }} R=${g.count { (it.mark ?: 0) >= 2 }} blank=${g.count { it.mark == null }}"
    }
    val fills = ArrayList<String>()
    fun rate(name: String, f: (AuditVisit) -> Boolean) {
        val n = inp.visits.count(f)
        fills += "$name: $n/${inp.visits.size} (${if (inp.visits.isEmpty()) 0 else n * 100 / inp.visits.size}%)"
    }
    rate("age") { it.age != null }; rate("sex") { it.sex.isNotBlank() }; rate("F/R mark") { it.mark != null }
    rate("weight") { it.weight != null }; rate("height") { it.height != null }; rate("waist") { it.waist != null }
    rate("blood pressure") { it.sys != null && it.dia != null }; rate("condition") { it.condition.isNotBlank() }
    rate("status Key 2") { it.status.isNotBlank() }; rate("RBS") { it.rbs != null }; rate("FBS") { it.fbs != null }
    rate("HbA1c") { it.hba1c != null }; rate("diagnosis") { it.dx.isNotBlank() }; rate("complications") { it.comp.isNotBlank() }
    rate("treatment") { it.tx.isNotBlank() }; rate("foot screening") { it.footScreen.isNotBlank() }; rate("TB screening") { it.tbScreen.isNotBlank() }
    rate("NHIF") { it.nhif.isNotBlank() }; rate("remarks") { it.remarks.isNotBlank() }

    fun f(d: Double?) = d?.toString() ?: ""
    val appP = inp.patients.sortedBy { it.id }.map { p ->
        val vs = (vByP[p.id] ?: emptyList()).sortedWith(order)
        "P|${p.id}|${p.number}|${p.sex}|${p.age ?: ""}|${day(p.createdDay)}|${if (inp.entries.containsKey(p.id)) "270" else "-"}|${vs.size}|${vs.firstOrNull()?.let { day(it.date) } ?: ""}|${vs.lastOrNull()?.let { day(it.date) } ?: ""}" + if (inp.includeNames) "|${p.name}" else ""
    }
    val appV = inp.visits.sortedWith(order).map { v ->
        "V|${v.id}|${v.patientId}|${pById[v.patientId]?.number ?: ""}|${day(v.date)}|${v.age ?: ""}|${v.sex}|${v.mark ?: ""}|${f(v.weight)}|${f(v.height)}|${f(v.waist)}|${v.sys ?: ""}/${v.dia ?: ""}|${v.condition}|${v.status}|${f(v.rbs)}|${f(v.fbs)}|${f(v.hba1c)}|${v.dx}|${v.comp}|${v.tx}|${v.footScreen}|${v.footState}|${v.footRisk}|${v.footOutcome}|${v.tbScreen}|${v.tbStatus}|${v.nhif}|${inp.tca[v.id]?.let { day(it) } ?: ""}|rem${v.remarks.length}"
    }
    return AuditResult(java.time.LocalDateTime.now().toString().take(16).replace('T', ' '), inp.period.toString(), findings, facts, monthTable, fills, recon, reportLines, appP, appV)
}

/** Item text carries hidden markers (<<p12>> patient, <<v34>> visit) so the app can open the record. */
class AuditRef(val visit: Long?, val patients: List<Long>)

fun auditRef(s: String): AuditRef {
    val v = Regex("<<v([0-9]+)>>").find(s)?.groupValues?.get(1)?.toLongOrNull()
    val p = Regex("<<p([0-9]+)>>").findAll(s).mapNotNull { it.groupValues[1].toLongOrNull() }.distinct().toList()
    return AuditRef(v, p)
}

fun cleanAudit(s: String): String = s.replace(Regex("<<[pv][0-9]+>>"), "")

/** Which register columns (MOH 222 letters) to mark, and what to do, for each finding code. */
object AuditFix {
    private val cols = mapOf(
        "V01" to listOf("A"), "V02" to listOf("A"), "V03" to listOf("D"), "V04" to listOf("D"), "V05" to listOf("E"),
        "V06" to listOf("L", "M", "N"), "V07" to listOf("L", "M", "N"), "V08" to listOf("Q"), "V09" to listOf("Q", "L", "M", "N"),
        "V10" to listOf("Q"), "V11" to listOf("K"), "V12" to listOf("K"), "V13" to listOf("G", "H", "J"), "V14" to listOf("H"),
        "V15" to listOf("O"), "V16" to listOf("P"), "V17" to listOf("P"), "V18" to listOf("O", "P"), "V19" to listOf("S"),
        "V20" to listOf("S"), "V21" to listOf("S"), "V22" to listOf("T", "U", "V", "W"), "V23" to listOf("T"), "V24" to listOf("W"),
        "V25" to listOf("V"), "V26" to listOf("X", "Y"), "V27" to listOf("X"), "V28" to listOf("Z"), "V29" to listOf("R"),
        "V30" to listOf("R"), "S01" to listOf("A", "C"), "S03" to listOf("F"), "S05" to listOf("F"), "S06" to listOf("L", "M", "N"),
        "S07" to listOf("L", "M", "N"), "S08" to listOf("L", "M", "N"), "S09" to listOf("Q"), "S12" to listOf("H"), "S13" to listOf("G"),
        "S14" to listOf("F", "L", "M", "N"), "P06" to listOf("E"), "P07" to listOf("D"), "P08" to listOf("E")
    )
    private val say = mapOf(
        "V01" to "The date is in the future. Correct the date.",
        "V02" to "The year looks wrong. Correct the date.",
        "V03" to "Add the age.",
        "V04" to "This age is impossible. Correct it.",
        "V05" to "Add M or F.",
        "V06" to "Mark HTN, Diabetes or Both.",
        "V07" to "Mark a (newly diagnosed) or b (known).",
        "V08" to "Add the diagnosis letter.",
        "V09" to "The diagnosis does not fit the condition. Correct one of them.",
        "V10" to "A co-morbid visit needs a diabetes letter (a to d) and a hypertension letter (e or f).",
        "V11" to "Check the blood pressure: the top number must be higher than the bottom, and both entered.",
        "V12" to "Add the blood pressure.",
        "V13" to "Check weight, height and waist.",
        "V14" to "Add the height.",
        "V15" to "Check the blood sugar.",
        "V16" to "This HbA1c cannot be real. Check the paper.",
        "V17" to "This HbA1c is very high. Check the paper; a slip such as 17 for 7.0 is common.",
        "V18" to "Add a blood sugar or an HbA1c.",
        "V19" to "Add the treatment.",
        "V20" to "Diabetes treatment on a hypertension-only visit. Check the treatment or the condition.",
        "V21" to "Antihypertensive on a diabetes-only visit. Check the treatment or the condition.",
        "V22" to "Foot fields are filled on a visit without diabetes.",
        "V23" to "Add foot screening Y or N.",
        "V24" to "A footcare outcome needs a diabetic foot (New or Known).",
        "V25" to "Risk factors are filled but the risk is not B. Check.",
        "V26" to "A TB status needs screening marked Y.",
        "V27" to "Add TB screening Y or N.",
        "V28" to "Add NHIF Y or N.",
        "V29" to "Complication codes must be a letter then 1 or 2.",
        "V30" to "Already recorded as new before. Use pre-existing (2).",
        "V31" to "Almost nothing is filled on this visit.",
        "S01" to "Two visits on the same day. Delete one, or move it if it is another person.",
        "S03" to "F is the first contact with the clinic. This patient was seen before, so use R.",
        "S05" to "Add F or R.",
        "S06" to "Newly diagnosed was recorded in more than one month. Keep it on the first.",
        "S07" to "Status went back to newly diagnosed after known. Check.",
        "S08" to "Condition changed since the earlier visit. Check the age and name; if this is another person, use Move.",
        "S09" to "The diagnosis changed since the earlier visit. Check.",
        "S12" to "Height changed by more than 3 cm. Check.",
        "S13" to "Weight jumped by more than 15 kg. Check.",
        "S14" to "A new diagnosis is normally the first contact (F). Check F/R and the status.",
        "P06" to "Sex differs between this patient's visits. Check.",
        "P07" to "Age does not follow the dates. Check which age is right.",
        "P08" to "The patient record and the visits disagree on sex."
    )

    fun columns(code: String): List<String> = cols[code] ?: emptyList()
    fun hint(code: String): String = say[code] ?: "Check this entry."
}
