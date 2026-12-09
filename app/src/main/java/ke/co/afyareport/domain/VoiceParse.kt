package ke.co.afyareport.domain

import java.time.LocalDate

/** Turns spoken words into form values. Plain Kotlin with no Android classes. */
object VoiceParse {
    private val digitWords = mapOf(
        "zero" to "0", "oh" to "0", "one" to "1", "two" to "2", "three" to "3", "four" to "4",
        "five" to "5", "six" to "6", "seven" to "7", "eight" to "8", "nine" to "9"
    )
    private val teens = mapOf(
        "ten" to 10, "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15,
        "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19
    )
    private val tens = mapOf(
        "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
        "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90
    )
    private val ordinals = mapOf(
        "first" to "one", "second" to "two", "third" to "three", "fourth" to "four", "fifth" to "five",
        "sixth" to "six", "seventh" to "seven", "eighth" to "eight", "ninth" to "nine", "tenth" to "ten",
        "eleventh" to "eleven", "twelfth" to "twelve", "thirteenth" to "thirteen", "fourteenth" to "fourteen",
        "fifteenth" to "fifteen", "sixteenth" to "sixteen", "seventeenth" to "seventeen",
        "eighteenth" to "eighteen", "nineteenth" to "nineteen", "twentieth" to "twenty", "thirtieth" to "thirty"
    )
    private val months = listOf(
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december"
    )
    private val units = setOf("year", "years", "yr", "yrs", "month", "months", "week", "weeks", "day", "days")
    private val commandWords = listOf("next", "skip", "back", "previous", "clear", "repeat", "stop", "undo", "field", "go", "that")
    private val numberVocab: List<String> =
        (digitWords.keys + teens.keys + tens.keys + listOf("hundred", "thousand", "and", "point", "dot")).toList()

    /** What each option may be called when spoken. The printed label is always accepted too. */
    private val synonyms: Map<String, List<String>> = mapOf(
        "M" to listOf("male", "man", "boy"),
        "F" to listOf("female", "woman", "girl"),
        "O" to listOf("other", "others"),
        "T1DM" to listOf("type one", "type 1", "t1dm"),
        "T2DM" to listOf("type two", "type 2", "t2dm"),
        "GDM" to listOf("gestational", "gdm"),
        "DM_OTHER" to listOf("secondary", "other causes"),
        "HTN" to listOf("hypertension", "htn", "high blood pressure", "pressure"),
        "PREECLAMPSIA" to listOf("preeclampsia", "pre eclampsia", "eclampsia"),
        "OTHER_NCD" to listOf("other ncd", "other"),
        "RETINOPATHY" to listOf("retinopathy"),
        "NEUROPATHY" to listOf("neuropathy", "nerve"),
        "NEPHROPATHY" to listOf("nephropathy", "kidney", "renal"),
        "STROKE" to listOf("stroke"),
        "IHD" to listOf("ischemic", "ischaemic", "coronary", "heart disease"),
        "HEART_FAILURE" to listOf("heart failure"),
        "PVD" to listOf("peripheral vascular", "vascular"),
        "DIABETIC_FOOT" to listOf("diabetic foot", "foot"),
        "ED" to listOf("erectile", "impotence"),
        "GASTROPATHY" to listOf("gastropathy", "stomach"),
        "CATARACTS" to listOf("cataract", "cataracts"),
        "DENTAL" to listOf("dental", "teeth"),
        "DYSLIPIDEMIA" to listOf("dyslipidemia", "cholesterol", "lipid"),
        "OBESITY" to listOf("obesity", "obese"),
        "HIV" to listOf("hiv"),
        "TB" to listOf("tb", "tuberculosis"),
        "DIET" to listOf("diet", "exercise", "lifestyle", "physical activity"),
        "OGLA" to listOf("ogla", "oral", "tablets", "pills", "metformin", "glibenclamide"),
        "INSULIN" to listOf("insulin"),
        "ANTIHTN" to listOf("antihypertensive", "anti hypertensive", "amlodipine", "enalapril"),
        "HERBAL" to listOf("herbal"),
        "OTHER_TX" to listOf("other")
    )

    fun tokens(s: String): List<String> =
        s.lowercase().replace("[unk]", " ")
            .replace(Regex("(?<=\\d),(?=\\d)"), "")
            .replace(Regex("(?<=\\d)\\.(?=\\d)"), " point ")
            .replace(Regex("(?<=\\d)/(?=\\d)"), " over ")
            .replace(Regex("(?<=\\d)(st|nd|rd|th)\\b"), "")
            .replace("+", " plus ")
            .replace(Regex("[^a-z0-9 ]"), " ").split(' ').filter { it.isNotEmpty() }

    fun command(t: List<String>): String? = when (t.joinToString(" ")) {
        "next", "next field" -> "next"
        "skip", "skip field", "pass" -> "skip"
        "back", "go back", "previous", "previous field" -> "back"
        "clear", "clear field" -> "clear"
        "repeat", "again" -> "repeat"
        "stop", "stop listening", "done", "finish" -> "stop"
        "undo", "undo that" -> "undo"
        else -> null
    }

    private fun cardinal(t: List<String>): Int? {
        var total = 0
        var current = 0
        var any = false
        for (raw in t) {
            val w = ordinals[raw] ?: raw
            when {
                w == "and" -> {}
                w.isNotEmpty() && w.all { it.isDigit() } -> { current += w.toIntOrNull() ?: return null; any = true }
                digitWords.containsKey(w) && w != "oh" -> { current += digitWords.getValue(w).toInt(); any = true }
                teens.containsKey(w) -> { current += teens.getValue(w); any = true }
                tens.containsKey(w) -> { current += tens.getValue(w); any = true }
                w == "hundred" -> { current = (if (current == 0) 1 else current) * 100; any = true }
                w == "thousand" -> { total += (if (current == 0) 1 else current) * 1000; current = 0; any = true }
                else -> return null
            }
        }
        return if (any) total + current else null
    }

    /** "forty five" is 45, "four five" is also 45, "one hundred and twenty" is 120. */
    private fun wholeNumber(t: List<String>): Int? {
        if (t.isEmpty()) return null
        if (t.all { digitWords.containsKey(it) }) return t.joinToString("") { digitWords.getValue(it) }.toIntOrNull()
        return cardinal(t)
    }

    fun number(t: List<String>): Double? {
        val point = t.indexOfFirst { it == "point" || it == "dot" }
        if (point >= 0) {
            val whole = if (point == 0) 0 else (wholeNumber(t.subList(0, point)) ?: return null)
            val frac = t.subList(point + 1, t.size).map { digitWords[it] ?: (if (it.isNotEmpty() && it.all { ch -> ch.isDigit() }) it else return null) }.joinToString("")
            if (frac.isEmpty()) return null
            return "$whole.$frac".toDoubleOrNull()
        }
        return wholeNumber(t)?.toDouble()
    }

    fun digits(t: List<String>): String? {
        val sb = StringBuilder()
        var i = 0
        while (i < t.size) {
            val w = t[i]
            when {
                w == "plus" -> sb.append('+')
                w == "double" || w == "triple" -> {
                    val next = t.getOrNull(i + 1) ?: return null
                    val d = digitWords[next] ?: return null
                    sb.append(d.repeat(if (w == "double") 2 else 3))
                    i++
                }
                digitWords.containsKey(w) -> sb.append(digitWords.getValue(w))
                w.all { it.isDigit() } -> sb.append(w)
                else -> return null
            }
            i++
        }
        return sb.toString().takeIf { s -> s.any { it.isDigit() } }
    }

    /** A patient number: digits and single letters, for example "zero three seven" is 037. */
    fun code(t: List<String>): String? {
        val sb = StringBuilder()
        for (w in t) {
            when {
                digitWords.containsKey(w) -> sb.append(digitWords.getValue(w))
                w.all { it.isDigit() } -> sb.append(w)
                w.length == 1 && w[0].isLetter() -> sb.append(w.uppercase())
                w == "dash" || w == "hyphen" -> sb.append('-')
                w == "slash" -> sb.append('/')
                else -> return null
            }
        }
        return sb.toString().takeIf { it.isNotEmpty() }
    }

    private fun spokenYear(t: List<String>): Int? {
        if (t.size < 2) return null
        val base = when (t[0]) {
            "twenty" -> 2000
            "nineteen" -> 1900
            else -> return null
        }
        val rest = wholeNumber(t.drop(1)) ?: return null
        val ambiguous = base == 2000 && t.size == 2 && digitWords.containsKey(t[1]) && t[1] != "oh"
        if (ambiguous) return null
        return (base + rest).takeIf { it in 1900..2100 }
    }

    private fun yearValue(t: List<String>): Int? =
        wholeNumber(t)?.takeIf { it in 1900..2100 } ?: spokenYear(t) ?: wholeNumber(t)?.takeIf { it in 0..99 }?.let { 2000 + it }

    /** "2019", "five years", "six months", "one week". Written the way the book is written. */
    fun yearOfDiagnosis(t: List<String>): String? {
        val u = t.indexOfFirst { it in units }
        if (u > 0) {
            val n = wholeNumber(t.subList(0, u)) ?: return null
            val label = when (t[u]) {
                "year", "years", "yr", "yrs" -> if (n == 1) "yr" else "yrs"
                "month", "months" -> if (n == 1) "month" else "months"
                "week", "weeks" -> if (n == 1) "week" else "weeks"
                else -> if (n == 1) "day" else "days"
            }
            return "$n $label"
        }
        val n = wholeNumber(t)
        if (n != null && n in 1900..2100) return n.toString()
        spokenYear(t)?.let { return it.toString() }
        if (n != null && n in 1..99) return "$n yrs"
        return null
    }

    /** "one twenty over eighty", "one hundred and twenty over eighty", "one two zero over eight zero". */
    fun bloodPressure(t: List<String>): String? {
        val over = t.indexOfFirst { it == "over" || it == "by" }
        if (over <= 0 || over >= t.size - 1) return null
        val sys = bpPart(t.subList(0, over)) ?: return null
        val dia = bpPart(t.subList(over + 1, t.size)) ?: return null
        return if (sys in 60..300 && dia in 30..200) "$sys/$dia" else null
    }

    private fun bpPart(t: List<String>): Int? {
        if (t.isEmpty()) return null
        if (t.all { digitWords.containsKey(it) }) return wholeNumber(t)
        val first = digitWords[t[0]]?.toIntOrNull()
        if (t.size >= 2 && first != null && first in 1..2 && (tens.containsKey(t[1]) || teens.containsKey(t[1]))) {
            val rest = cardinal(t.drop(1)) ?: return null
            return first * 100 + rest
        }
        return cardinal(t)
    }

    fun date(t: List<String>, today: LocalDate): LocalDate? {
        if ("today" in t) return today
        if ("yesterday" in t) return today.minusDays(1)
        if ("tomorrow" in t) return today.plusDays(1)
        val overs = t.indices.filter { t[it] == "over" }
        if (overs.size == 2 && overs[0] > 0 && overs[1] > overs[0] + 1 && overs[1] < t.size - 1) {
            val d = wholeNumber(t.subList(0, overs[0]))
            val mo = wholeNumber(t.subList(overs[0] + 1, overs[1]))
            val yr = yearValue(t.subList(overs[1] + 1, t.size))
            if (d != null && mo != null && yr != null) return runCatching { LocalDate.of(yr, mo, d) }.getOrNull()
        }
        val m = t.indexOfFirst { it in months }
        if (m < 0) return null
        if (m == 0 && t.size >= 2) {
            val d0 = wholeNumber(listOf(ordinals[t[1]] ?: t[1]))
            val yearTokens0 = t.drop(2).filter { it != "of" }
            val yr0 = if (yearTokens0.isEmpty()) today.year else yearValue(yearTokens0)
            if (d0 != null && yr0 != null) return runCatching { LocalDate.of(yr0, m + 1, d0) }.getOrNull()
        }
        val dayTokens = t.subList(0, m).filter { it != "of" && it != "the" }
        val day = wholeNumber(dayTokens.map { ordinals[it] ?: it }) ?: return null
        val yearTokens = t.subList(m + 1, t.size).filter { it != "of" }
        val year = if (yearTokens.isEmpty()) today.year else (yearValue(yearTokens) ?: return null)
        return runCatching { LocalDate.of(year, m + 1, day) }.getOrNull()
    }

    fun yesNo(t: List<String>): String? = when {
        t.any { it in setOf("yes", "yeah", "yep", "yup", "positive") } -> "Y"
        t.any { it in setOf("no", "nope", "nil", "none", "negative") } -> "N"
        else -> null
    }

    fun choices(t: List<String>, options: List<Choice>, extra: Map<String, List<String>> = emptyMap()): List<String> {
        val padded = " " + t.joinToString(" ") + " "
        return options.filter { c ->
            val label = c.label.lowercase().replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()
            (synonyms[c.code].orEmpty() + extra[c.code].orEmpty() + label).any { p -> padded.contains(" $p ") }
        }.map { it.code }
    }

    private fun capitalised(t: List<String>) = t.joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }

    /** The value to store for a field, or null when the words did not make sense for it. An empty string clears it. */
    fun value(f: FieldSpec, t: List<String>, today: LocalDate): String? = when {
        f.id == "patientNo" -> code(t)
        f.id == "yearOfDiagnosis" -> yearOfDiagnosis(t)
        f.id == "bp" -> bloodPressure(t)
        else -> when (f.kind) {
            FieldKind.NUMBER -> number(t)?.let { d -> if (d % 1.0 == 0.0) d.toInt().toString() else d.toString() }
            FieldKind.PHONE -> digits(t)
            FieldKind.DATE -> date(t, today)?.toEpochDay()?.toString()
            FieldKind.YESNO -> yesNo(t)
            FieldKind.CHOICE -> choices(t, f.choices, f.voiceWords).firstOrNull()
            FieldKind.MULTI ->
                if (t.any { it == "none" || it == "nil" }) "" else choices(t, f.choices, f.voiceWords).joinToString(",").takeIf { it.isNotEmpty() }
            FieldKind.TEXT -> if (f.id == "name") capitalised(t) else t.joinToString(" ").replaceFirstChar { it.uppercase() }
            FieldKind.LONG_TEXT -> t.joinToString(" ").replaceFirstChar { it.uppercase() }
        }
    }

    private fun choiceWords(options: List<Choice>, extra: Map<String, List<String>>): List<String> =
        options.flatMap { c -> (synonyms[c.code].orEmpty() + extra[c.code].orEmpty() + c.label).flatMap { tokens(it) } }.distinct()

    /** The words a field may hear. Null means open vocabulary (names, places, remarks). */
    fun vocabulary(f: FieldSpec): List<String>? {
        val base: Collection<String> = when {
            f.id == "patientNo" -> digitWords.keys + ('a'..'z').map { it.toString() } + listOf("dash", "slash")
            f.id == "bp" -> numberVocab + listOf("over", "by")
            f.id == "yearOfDiagnosis" -> numberVocab + units
            f.kind == FieldKind.NUMBER -> numberVocab
            f.kind == FieldKind.PHONE -> digitWords.keys + listOf("double", "triple", "plus")
            f.kind == FieldKind.DATE -> numberVocab + ordinals.keys + months + listOf("today", "yesterday", "tomorrow", "of", "the")
            f.kind == FieldKind.YESNO -> listOf("yes", "yeah", "yep", "yup", "no", "nope", "nil", "none", "negative", "positive")
            f.kind == FieldKind.CHOICE || f.kind == FieldKind.MULTI -> choiceWords(f.choices, f.voiceWords) + listOf("and", "none", "nil", "no")
            else -> return null
        }
        return (base + commandWords).distinct()
    }
}
