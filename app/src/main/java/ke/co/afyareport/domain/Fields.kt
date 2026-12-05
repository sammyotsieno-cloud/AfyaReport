package ke.co.afyareport.domain

enum class FieldKind { TEXT, LONG_TEXT, NUMBER, PHONE, DATE, CHOICE, MULTI, YESNO }

/** One parameter of a register. Locked fields are always compulsory. */
data class FieldSpec(
    val id: String,
    val label: String,
    val kind: FieldKind,
    val group: String = "",
    val hint: String = "",
    val choices: List<Choice> = emptyList(),
    val locked: Boolean = false,
    val defaultRequired: Boolean = false,
    /** Extra spoken names for options, by option code. Used by voice entry. */
    val voiceWords: Map<String, List<String>> = emptyMap(),
    /** Numbers that may have a decimal part, such as weight. */
    val decimal: Boolean = false
)

/** The MOH 270 permanent register, newer edition, columns B to Q in printed order. Column A (Serial Number) is automatic. */
object Fields270 {
    val all = listOf(
        FieldSpec("date", "Date", FieldKind.DATE),
        FieldSpec("patientNo", "Patient no.", FieldKind.TEXT),
        FieldSpec("name", "Name", FieldKind.TEXT),
        FieldSpec("dob", "D.O.B", FieldKind.DATE),
        FieldSpec("age", "Age (years), if the D.O.B is not known", FieldKind.NUMBER, hint = "Not printed in the book. It helps recognise a returning patient."),
        FieldSpec("sex", "Sex (M/F)", FieldKind.CHOICE, choices = Keys.sex.filter { it.code == "M" || it.code == "F" }),
        FieldSpec("phone", "Telephone No.", FieldKind.PHONE),
        FieldSpec("subCounty", "Sub County", FieldKind.TEXT),
        FieldSpec("village", "Village / Estate", FieldKind.TEXT),
        FieldSpec("landmark", "Landmark", FieldKind.TEXT),
        FieldSpec("supporter", "Contact of the treatment supporter and relationship", FieldKind.TEXT),
        FieldSpec("diagnosis", "Diagnosis at enrolment (1)", FieldKind.MULTI, choices = Keys270.diagnosis.choices()),
        FieldSpec("yearOfDiagnosis", "Year of diagnosis", FieldKind.TEXT, hint = "A year, or how long ago, for example 5 years."),
        FieldSpec("complications", "Complications / Co-morbidities at enrolment (2)", FieldKind.MULTI, choices = Keys270.complications.choices()),
        FieldSpec("treatment", "Treatment at enrolment (3)", FieldKind.MULTI, choices = Keys270.treatment.choices()),
        FieldSpec("nhif", "NHIF (Y/N)", FieldKind.YESNO),
        FieldSpec("remarks", "Remarks", FieldKind.LONG_TEXT)
    )
}
