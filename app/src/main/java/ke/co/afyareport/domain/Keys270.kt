package ke.co.afyareport.domain

import ke.co.afyareport.data.VisitEntity

/** The two printed editions of the MOH 270 use different key letters, so entries are stored by meaning. */
enum class Edition270 { OLDER, NEWER }

/** The edition of your printed book. It only changes which letters are displayed, never what is stored. */
val EDITION_270 = Edition270.NEWER

class KeyItem(val id: String, val label: String, val older: String?, val newer: String?) {
    fun letter(): String? = if (EDITION_270 == Edition270.OLDER) older else newer
}

fun List<KeyItem>.choices(): List<Choice> = filter { it.letter() != null }.map { Choice(it.id, it.label, it.letter()) }

/** "T1DM,HTN" becomes the printed letters, for example "a, d". Items without a letter show their name. */
fun List<KeyItem>.lettersOf(raw: String): String =
    raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ") { id ->
        val item = firstOrNull { it.id == id }
        item?.letter() ?: item?.label ?: id
    }

object Keys270 {
    /** Key 1 */
    val diagnosis = listOf(
        KeyItem("T1DM", "Type 1 diabetes mellitus", "a", "a"),
        KeyItem("T2DM", "Type 2 diabetes mellitus", "b", "b"),
        KeyItem("GDM", "Gestational diabetes mellitus", "c", "c"),
        KeyItem("DM_OTHER", "Diabetes secondary to other causes", "d", null),
        KeyItem("HTN", "Hypertension", "e", "d"),
        KeyItem("PREECLAMPSIA", "Pre-eclampsia", "f", "e"),
        KeyItem("OTHER_NCD", "Other NCD (specify)", null, "f")
    )

    /** Key 2 */
    val complications = listOf(
        KeyItem("RETINOPATHY", "Retinopathy", "a", "a"),
        KeyItem("NEUROPATHY", "Peripheral neuropathy", "b", "b"),
        KeyItem("NEPHROPATHY", "Nephropathy", "c", "c"),
        KeyItem("STROKE", "Stroke", "d", "e"),
        KeyItem("IHD", "Ischaemic heart disease", "e", "d"),
        KeyItem("HEART_FAILURE", "Heart failure", "h", "f"),
        KeyItem("PVD", "Peripheral vascular disease", "i", "g"),
        KeyItem("DIABETIC_FOOT", "Diabetic foot", "j", "h"),
        KeyItem("ED", "Erectile dysfunction", "k", "i"),
        KeyItem("GASTROPATHY", "Gastropathy", "l", "j"),
        KeyItem("CATARACTS", "Cataracts", "m", "k"),
        KeyItem("DENTAL", "Dental complication", "n", "l"),
        KeyItem("DYSLIPIDEMIA", "Dyslipidemia", "o", "m"),
        KeyItem("OBESITY", "Obesity", "p", "n"),
        KeyItem("HIV", "HIV", "q", "o"),
        KeyItem("TB", "TB", "r", "p")
    )

    /** Key 3 (the same in both editions) */
    val treatment = listOf(
        KeyItem("DIET", "Diet and physical activity", "a", "a"),
        KeyItem("OGLA", "Oral glucose-lowering agents (OGLAs)", "b", "b"),
        KeyItem("INSULIN", "Insulin", "c", "c"),
        KeyItem("ANTIHTN", "Anti-hypertensives", "d", "d"),
        KeyItem("HERBAL", "Herbal", "e", "e"),
        KeyItem("OTHER_TX", "Other", "f", "f")
    )

    /** Key 4 (printed in the older edition only) */
    val status = listOf(
        KeyItem("TRANSFER_OUT", "Transfer out", "a", null),
        KeyItem("LTFU", "Lost to follow-up", "b", null),
        KeyItem("DECEASED", "Deceased", "c", null)
    )
}

private fun lettersIn(raw: String): List<String> = Regex("[a-z]").findAll(raw.lowercase()).map { it.value }.toList()

/** Starting values for a patient enrolled before the 270 had its own fields, taken from their first visit. */
fun visitToEnrolment(v: VisitEntity): Map<String, String> {
    val dx = mapOf("a" to "T1DM", "b" to "T2DM", "c" to "GDM", "d" to "DM_OTHER", "e" to "HTN", "f" to "PREECLAMPSIA")
    val comp = mapOf(
        "a" to "RETINOPATHY", "b" to "NEUROPATHY", "c" to "NEPHROPATHY", "d" to "STROKE", "e" to "IHD",
        "f" to "HEART_FAILURE", "g" to "PVD", "h" to "ED", "j" to "CATARACTS", "k" to "DENTAL",
        "l" to "DYSLIPIDEMIA", "m" to "OBESITY", "n" to "HIV", "o" to "TB"
    )
    val tx = mapOf(
        "a" to listOf("DIET"), "b" to listOf("OGLA"), "c" to listOf("INSULIN", "OGLA"),
        "d" to listOf("INSULIN"), "e" to listOf("ANTIHTN"), "f" to listOf("HERBAL"), "g" to listOf("OTHER_TX")
    )
    return buildMap {
        put("date", v.visitDate.toString())
        put("diagnosis", lettersIn(v.diagnosis).mapNotNull { dx[it] }.distinct().joinToString(","))
        put("complications", lettersIn(v.complications).mapNotNull { comp[it] }.distinct().joinToString(","))
        put("treatment", lettersIn(v.treatment).flatMap { tx[it].orEmpty() }.distinct().joinToString(","))
        put("nhif", v.nhif)
        put("remarks", v.remarks)
    }
}
