package ke.co.afyareport.domain

/*
 * RULE: every register and every report in the app is listed here, and screens only read these lists.
 * To add one: add an entry below, then add its screen and route in MainActivity.
 */

/** What a register counts, so its card can show the right number. */
enum class Counted(val label: String) {
    PATIENTS("Patients enrolled"),
    VISITS("Visits recorded")
}

/** Purposes group registers and reports. A new purpose is just a new constant. */
object Purposes {
    const val DIABETES_HYPERTENSION = "Diabetes and hypertension"
}

data class RegisterSpec(
    val moh: String,
    val name: String,
    val purpose: String,
    val about: String,
    val openRoute: String,
    val counted: Counted,
    val addRoute: String? = null,
    val addLabel: String = "",
    val settingsRoute: String? = null,
    val settingsLabel: String = ""
)

data class ReportSpec(
    val moh: String,
    val title: String,
    val purpose: String,
    val about: String,
    val route: String
)

/** "MOH 222" becomes 222 so lists sort by number. Anything without a number goes last. */
fun mohNumber(moh: String): Int = moh.filter { it.isDigit() }.toIntOrNull() ?: Int.MAX_VALUE

val registerCatalog = listOf(
    RegisterSpec(
        moh = "MOH 222",
        name = "Daily register",
        purpose = Purposes.DIABETES_HYPERTENSION,
        about = "One line for every visit: measurements, sugar, diagnosis, treatment, foot and TB screening.",
        openRoute = "book",
        counted = Counted.VISITS,
        addRoute = "visit/0?patientNo=",
        addLabel = "Add a visit",
        settingsRoute = "settings",
        settingsLabel = "Compulsory fields"
    ),
    RegisterSpec(
        moh = "MOH 270",
        name = "Permanent register",
        purpose = Purposes.DIABETES_HYPERTENSION,
        about = "One line for every patient, written once at enrolment: contacts, diagnosis, complications, treatment.",
        openRoute = "patients",
        counted = Counted.PATIENTS,
        addRoute = "addpatient",
        addLabel = "Enrol a patient"
    )
)

val reportCatalog = listOf(
    ReportSpec(
        moh = "MOH 740",
        title = "Monthly summary",
        purpose = Purposes.DIABETES_HYPERTENSION,
        about = "Patients and visits for the month, worked out from the registers.",
        route = "report"
    ),
    ReportSpec(
        moh = "MOH 740",
        title = "Admissions and deaths",
        purpose = Purposes.DIABETES_HYPERTENSION,
        about = "The monthly counts typed in for the 740.",
        route = "counts"
    )
)
