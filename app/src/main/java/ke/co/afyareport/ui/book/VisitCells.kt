package ke.co.afyareport.ui.book

import ke.co.afyareport.data.VisitEntity
import ke.co.afyareport.domain.Choice
import ke.co.afyareport.domain.Dx
import ke.co.afyareport.domain.FieldKind
import ke.co.afyareport.domain.FieldSpec
import ke.co.afyareport.domain.Keys

/** What editing a tapped cell of the daily register means for a visit: the field to show, how to read it, how to write it. */
internal object VisitCells {
    private fun lettered(list: List<Choice>) = list.map { it.copy(letter = it.code) }

    private val complicationOptions: List<Choice> = Keys.complicationKinds.flatMap { k ->
        listOf(
            Choice("${k.code}1", "New ${k.label}", "${k.code}1"),
            Choice("${k.code}2", "Pre-existing ${k.label}", "${k.code}2")
        )
    }

    private fun num(d: Double?): String =
        d?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }.orEmpty()

    /** The field shown when a column is tapped. Diagnosis options depend on the condition, so [condition] matters. */
    fun spec(id: String, condition: String): FieldSpec? = when (id) {
        "date" -> FieldSpec("date", "Date", FieldKind.DATE)
        "patientNo" -> FieldSpec("patientNo", "Patient No.", FieldKind.TEXT)
        "name" -> FieldSpec("name", "Patient Name", FieldKind.TEXT)
        "age" -> FieldSpec("age", "Age (in years)", FieldKind.NUMBER)
        "sex" -> FieldSpec("sex", "Sex", FieldKind.CHOICE, choices = Keys.sex)
        "visitMark" -> FieldSpec(
            "visitMark", "Visit for the month", FieldKind.CHOICE,
            choices = listOf(Choice("F", "First visit of the month", "F"), Choice("R", "Revisit in the month", "R"))
        )
        "weight" -> FieldSpec("weight", "Weight (kg)", FieldKind.NUMBER, decimal = true)
        "height" -> FieldSpec("height", "Height (cm)", FieldKind.NUMBER, decimal = true)
        "waist" -> FieldSpec("waist", "Waist circumference (cm)", FieldKind.NUMBER, decimal = true)
        "bpSys" -> FieldSpec("bpSys", "BP top (systolic)", FieldKind.NUMBER)
        "bpDia" -> FieldSpec("bpDia", "BP bottom (diastolic)", FieldKind.NUMBER)
        "condition" -> FieldSpec("condition", "Hypertension, diabetes or both", FieldKind.CHOICE, choices = Keys.condition)
        "status" -> FieldSpec("status", "Newly diagnosed or previously known (Key 2)", FieldKind.CHOICE, choices = lettered(Keys.status))
        "rbs" -> FieldSpec("rbs", "RBS (mmol/L)", FieldKind.NUMBER, decimal = true)
        "fbs" -> FieldSpec("fbs", "FBS (mmol/L)", FieldKind.NUMBER, decimal = true)
        "hba1c" -> FieldSpec("hba1c", "HbA1c (%)", FieldKind.NUMBER, decimal = true)
        "diagnosis" -> FieldSpec("diagnosis", "Diagnosis (Key 3)", FieldKind.CHOICE, choices = lettered(Keys.diagnosisFor(condition)))
        "diagnosisDm" -> FieldSpec("diagnosisDm", "Diagnosis (Key 3): diabetes, one only", FieldKind.CHOICE, choices = lettered(Dx.dmChoices))
        "diagnosisHtn" -> FieldSpec("diagnosisHtn", "Diagnosis (Key 3): hypertension, one only", FieldKind.CHOICE, choices = lettered(Dx.htnChoices))
        "complications" -> FieldSpec("complications", "Complications / Comorbidities (Key 4)", FieldKind.MULTI, choices = complicationOptions)
        "treatment" -> FieldSpec("treatment", "Treatment (Key 5)", FieldKind.MULTI, choices = lettered(Keys.treatment))
        "footScreened" -> FieldSpec("footScreened", "Diabetic foot screening (Y/N)", FieldKind.YESNO)
        "diabeticFoot" -> FieldSpec("diabeticFoot", "Diabetic foot (New, Known, Nil)", FieldKind.CHOICE, choices = Keys.diabeticFoot)
        "footRisk" -> FieldSpec("footRisk", "Foot risk assessment (Key 6-A/B)", FieldKind.CHOICE, choices = lettered(Keys.footRisk))
        "footOutcome" -> FieldSpec("footOutcome", "Footcare outcome (Key 7)", FieldKind.CHOICE, choices = lettered(Keys.footOutcome))
        "tbScreened" -> FieldSpec("tbScreened", "Screened for TB (Y/N)", FieldKind.YESNO)
        "tbStatus" -> FieldSpec("tbStatus", "TB status after screening (Key 8)", FieldKind.CHOICE, choices = lettered(Keys.tbStatus))
        "nhif" -> FieldSpec("nhif", "Active NHIF", FieldKind.YESNO)
        "remarks" -> FieldSpec("remarks", "Remarks", FieldKind.LONG_TEXT)
        "tca" -> FieldSpec("tca", "To come again (TCA, app only)", FieldKind.DATE)
        else -> null
    }

    fun read(v: VisitEntity, id: String): String = when (id) {
        "date" -> v.visitDate.toString()
        "age" -> v.age?.toString().orEmpty()
        "sex" -> v.sex
        "visitMark" -> if ((v.visitNo ?: 1) <= 1) "F" else "R"
        "weight" -> num(v.weightKg)
        "height" -> num(v.heightCm)
        "waist" -> num(v.waistCm)
        "bpSys" -> v.bpSys?.toString().orEmpty()
        "bpDia" -> v.bpDia?.toString().orEmpty()
        "condition" -> v.condition
        "status" -> v.status
        "rbs" -> num(v.rbs)
        "fbs" -> num(v.fbs)
        "hba1c" -> num(v.hba1c)
        "diagnosis" -> v.diagnosis
        "diagnosisDm" -> Dx.dmPart(v.diagnosis)
        "diagnosisHtn" -> Dx.htnPart(v.diagnosis)
        "complications" -> v.complications
        "treatment" -> v.treatment
        "footScreened" -> v.footScreened
        "diabeticFoot" -> v.diabeticFoot
        "footRisk" -> v.footRisk
        "footOutcome" -> v.footOutcome
        "tbScreened" -> v.tbScreened
        "tbStatus" -> v.tbStatus
        "nhif" -> v.nhif
        "remarks" -> v.remarks
        else -> ""
    }

    fun write(v: VisitEntity, id: String, x: String): VisitEntity = when (id) {
        "date" -> x.toLongOrNull()?.let { v.copy(visitDate = it) } ?: v
        "age" -> v.copy(age = x.toIntOrNull())
        "sex" -> v.copy(sex = x)
        "visitMark" -> v.copy(visitNo = if (x == "F") 1 else (v.visitNo?.takeIf { it >= 2 } ?: 2))
        "weight" -> v.copy(weightKg = x.toDoubleOrNull())
        "height" -> v.copy(heightCm = x.toDoubleOrNull())
        "waist" -> v.copy(waistCm = x.toDoubleOrNull())
        "bpSys" -> v.copy(bpSys = x.toIntOrNull())
        "bpDia" -> v.copy(bpDia = x.toIntOrNull())
        "condition" -> {
            val n = v.copy(condition = x)
            if (x.isNotBlank()) n.copy(diagnosis = Dx.fit(x, n.diagnosis)) else n
        }
        "status" -> v.copy(status = x)
        "rbs" -> v.copy(rbs = x.toDoubleOrNull())
        "fbs" -> v.copy(fbs = x.toDoubleOrNull())
        "hba1c" -> v.copy(hba1c = x.toDoubleOrNull())
        "diagnosis" -> v.copy(diagnosis = Dx.fit(v.condition, x))
        "diagnosisDm" -> v.copy(diagnosis = Dx.join(x, Dx.htnPart(v.diagnosis)))
        "diagnosisHtn" -> v.copy(diagnosis = Dx.join(Dx.dmPart(v.diagnosis), x))
        "complications" -> v.copy(complications = x)
        "treatment" -> v.copy(treatment = x)
        "footScreened" -> v.copy(footScreened = x)
        "diabeticFoot" -> v.copy(diabeticFoot = x)
        "footRisk" -> v.copy(footRisk = x)
        "footOutcome" -> v.copy(footOutcome = x)
        "tbScreened" -> v.copy(tbScreened = x)
        "tbStatus" -> v.copy(tbStatus = x)
        "nhif" -> v.copy(nhif = x)
        "remarks" -> v.copy(remarks = x)
        else -> v
    }
}
