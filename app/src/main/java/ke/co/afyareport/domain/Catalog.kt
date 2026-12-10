package ke.co.afyareport.domain

/*
 * RULES
 * 1. Every register and every report in the app is listed here, and screens only read these lists.
 * 2. Every register declares ALL the parameters of its book in [RegisterSpec.fields] (the daily register
 *    still uses FormField) and has a compulsory-fields route, so the clinician can choose what is a must.
 * 3. Every register grid lets every column that is not worked out be edited by tapping its cell.
 * 4. Every register builds a RegisterPdfSpec so it can be exported to PDF.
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
    const val APP_CHECKS = "App checks"
}

data class RegisterSpec(
    val id: String,
    val moh: String,
    val name: String,
    val purpose: String,
    val about: String,
    val openRoute: String,
    val counted: Counted,
    val settingsRoute: String,
    val settingsLabel: String = "Compulsory fields",
    val addRoute: String? = null,
    val addLabel: String = "",
    val fields: List<FieldSpec> = emptyList()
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
        id = "moh222",
        moh = "MOH 222",
        name = "Daily register",
        purpose = Purposes.DIABETES_HYPERTENSION,
        about = "One line for every visit: measurements, sugar, diagnosis, treatment, foot and TB screening.",
        openRoute = "book",
        counted = Counted.VISITS,
        settingsRoute = "settings",
        addRoute = "visit/0?patientNo=",
        addLabel = "Add a visit"
    ),
    RegisterSpec(
        id = "moh270",
        moh = "MOH 270",
        name = "Permanent register",
        purpose = Purposes.DIABETES_HYPERTENSION,
        about = "One line for every patient, written once at enrolment: contacts, diagnosis, complications, treatment.",
        openRoute = "patients",
        counted = Counted.PATIENTS,
        settingsRoute = "compulsory/moh270",
        addRoute = "addpatient",
        addLabel = "Enrol a patient",
        fields = Fields270.all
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
    ),
    ReportSpec(
        moh = "AfyaReport",
        title = "Self audit",
        purpose = Purposes.APP_CHECKS,
        about = "Checks every record, recounts the monthly report, and exports a PDF for review.",
        route = "audit"
    )
)
