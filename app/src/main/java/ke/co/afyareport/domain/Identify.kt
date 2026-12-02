package ke.co.afyareport.domain

import ke.co.afyareport.data.RegisterEntryEntity
import ke.co.afyareport.data.VisitEntity
import ke.co.afyareport.data.parseValues
import java.time.LocalDate

private val visitLetters = mapOf(
    "a" to "T1DM", "b" to "T2DM", "c" to "GDM", "d" to "DM_OTHER", "e" to "HTN", "f" to "PREECLAMPSIA"
)

/** Diagnoses as stable names. The daily register stores letters (a to f), the permanent register stores names. */
fun diagnosisIds(raw: String): Set<String> {
    if (raw.isBlank()) return emptySet()
    val named = raw.split(',').map { it.trim() }
        .filter { it.length > 1 && it.all { c -> c.isUpperCase() || c.isDigit() || c == '_' } }
    if (named.isNotEmpty()) return named.toSet()
    return Regex("[a-f]").findAll(raw.lowercase()).mapNotNull { visitLetters[it.value] }.toSet()
}

/** The diagnosis written at enrolment in the permanent register, for each patient. */
fun enrolmentDiagnoses(rows: List<RegisterEntryEntity>): Map<Long, Set<String>> =
    rows.associate { it.patientId to diagnosisIds(parseValues(it.valuesJson)["diagnosis"].orEmpty()) }

/** Every diagnosis known for each patient, from enrolment and from all their visits. */
fun knownDiagnoses(visits: List<VisitEntity>, enrol: Map<Long, Set<String>>): Map<Long, Set<String>> {
    val fromVisits = visits.groupBy { it.patientId }
        .mapValues { (_, v) -> v.flatMap { diagnosisIds(it.diagnosis) }.toSet() }
    return (fromVisits.keys + enrol.keys).associateWith { fromVisits[it].orEmpty() + enrol[it].orEmpty() }
}

/**
 * Like suggestPatients, but a shared diagnosis counts as evidence too. The number is optional: without it,
 * the name has to match first, and then age, sex and diagnosis raise or lower the score.
 */
fun suggestPatientsFor(
    candidates: List<PatientFacts>,
    typedNo: String,
    typedName: String,
    typedAge: Int?,
    typedSex: String,
    typedDx: Set<String>,
    known: Map<Long, Set<String>>,
    on: LocalDate,
    max: Int = 3
): List<Suggestion> {
    val key = patientKey(typedNo)
    return candidates
        .filter { it.patient.patientKey != key }
        .mapNotNull { c ->
            val e = evaluateMatch(c, typedNo, typedName, typedAge, typedSex, on)
            if (!(e.numberEvidence || e.nameEvidence)) return@mapNotNull null
            var score = e.score
            val reasons = e.reasons.toMutableList()
            val theirs = known[c.patient.id].orEmpty()
            if (typedDx.isNotEmpty() && theirs.isNotEmpty() && typedDx.intersect(theirs).isNotEmpty()) {
                score += 10
                reasons += "same diagnosis"
            }
            val level = when {
                score >= 60 -> MatchLevel.LIKELY
                score >= 35 -> MatchLevel.POSSIBLE
                else -> return@mapNotNull null
            }
            Suggestion(c, score, level, reasons, e.conflicts)
        }
        .sortedByDescending { it.score }
        .take(max)
}
