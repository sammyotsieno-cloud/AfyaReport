package ke.co.afyareport.domain

/** Key 3 has two categories: diabetes (a to d) and hypertension (e and f). A visit holds at most one of each. */
object Dx {
    val dmCodes = listOf("a", "b", "c", "d")
    val htnCodes = listOf("e", "f")
    val dmChoices: List<Choice> get() = Keys.diagnosis.filter { it.code in dmCodes }
    val htnChoices: List<Choice> get() = Keys.diagnosis.filter { it.code in htnCodes }

    private fun letters(raw: String): List<String> =
        Regex("[a-f]").findAll(raw.lowercase()).map { it.value }.toList()

    fun dmPart(raw: String): String = letters(raw).firstOrNull { it in dmCodes }.orEmpty()
    fun htnPart(raw: String): String = letters(raw).firstOrNull { it in htnCodes }.orEmpty()

    /** "b" and "e" become "b,e". Either part may be empty. */
    fun join(dm: String, htn: String): String = listOf(dm, htn).filter { it.isNotEmpty() }.joinToString(",")

    /** Keeps at most one diagnosis per category, and only the categories this condition allows. */
    fun fit(condition: String, raw: String): String = when (condition) {
        "DM" -> dmPart(raw)
        "HTN" -> htnPart(raw)
        else -> join(dmPart(raw), htnPart(raw))
    }
}
