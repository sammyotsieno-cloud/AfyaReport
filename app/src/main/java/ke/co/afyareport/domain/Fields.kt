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
    val defaultRequired: Boolean = false
)

/** Every column of the MOH 270 permanent register, from both printed editions. */
object Fields270 {
    val all = listOf(
        FieldSpec("patientNo", "Patient number", FieldKind.TEXT, "Enrolment", locked = true, defaultRequired = true),
        FieldSpec("date", "Date of enrolment", FieldKind.DATE, "Enrolment"),
        FieldSpec("name", "Name", FieldKind.TEXT, "Enrolment"),
        FieldSpec("dob", "Date of birth", FieldKind.DATE, "Patient"),
        FieldSpec("age", "Age (years)", FieldKind.NUMBER, "Patient", hint = "Use this when the date of birth is not known."),
        FieldSpec("sex", "Sex", FieldKind.CHOICE, "Patient", choices = Keys.sex),
        FieldSpec("occupation", "Occupation", FieldKind.TEXT, "Patient"),
        FieldSpec("phone", "Telephone number", FieldKind.PHONE, "Where to find the patient"),
        FieldSpec("subCounty", "Sub-county", FieldKind.TEXT, "Where to find the patient"),
        FieldSpec("village", "Village / Estate", FieldKind.TEXT, "Where to find the patient"),
        FieldSpec("landmark", "Landmark", FieldKind.TEXT, "Where to find the patient"),
        FieldSpec("supporterName", "Name of the treatment supporter", FieldKind.TEXT, "Treatment supporter"),
        FieldSpec("supporterContact", "Contact of the treatment supporter", FieldKind.PHONE, "Treatment supporter"),
        FieldSpec("supporterRelationship", "Relationship to the patient", FieldKind.TEXT, "Treatment supporter"),
        FieldSpec("diagnosis", "Diagnosis at enrolment", FieldKind.MULTI, "At enrolment", choices = Keys270.diagnosis.choices()),
        FieldSpec("yearOfDiagnosis", "Year of diagnosis", FieldKind.TEXT, "At enrolment", hint = "A year, or how long ago, for example 5 years."),
        FieldSpec("complications", "Complications / co-morbidities at enrolment", FieldKind.MULTI, "At enrolment", choices = Keys270.complications.choices()),
        FieldSpec("treatment", "Treatment at enrolment", FieldKind.MULTI, "At enrolment", choices = Keys270.treatment.choices()),
        FieldSpec("nhif", "NHIF", FieldKind.YESNO, "At enrolment"),
        FieldSpec("status", "Patient status", FieldKind.CHOICE, "Follow-up", choices = Keys270.status.choices()),
        FieldSpec("nextVisit", "Next visit (TCA)", FieldKind.DATE, "Follow-up"),
        FieldSpec("remarks", "Remarks", FieldKind.LONG_TEXT, "Follow-up")
    )
}
