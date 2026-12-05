package ke.co.afyareport.ui.visit

import ke.co.afyareport.domain.Choice
import ke.co.afyareport.domain.Dx
import ke.co.afyareport.domain.FieldKind
import ke.co.afyareport.domain.FieldSpec
import ke.co.afyareport.domain.Keys
import ke.co.afyareport.ui.voice.VoiceField
import java.time.LocalDate

/** The visit form as a list of voice fields, in the order of the printed MOH 222 columns. Fields that do not apply are skipped. */
fun visitVoiceFields(form: VisitForm, onVisitMarkChosen: () -> Unit): List<VoiceField> {
    fun lettered(list: List<Choice>) = list.map { it.copy(letter = it.code) }
    val complicationOptions = Keys.complicationKinds.flatMap { k ->
        listOf(
            Choice("${k.code}1", "New ${k.label}", "${k.code}1"),
            Choice("${k.code}2", "Pre-existing ${k.label}", "${k.code}2")
        )
    }
    fun csv(v: String) = v.split(',').map { it.trim() }.filter { it.isNotEmpty() }

    return listOf(
        VoiceField(
            FieldSpec("date", "Date", FieldKind.DATE),
            { form.date.toEpochDay().toString() },
            { v -> v.toLongOrNull()?.let { form.date = LocalDate.ofEpochDay(it) } }
        ),
        VoiceField(FieldSpec("patientNo", "Patient No.", FieldKind.TEXT), { form.patientNo }, { form.patientNo = it }),
        VoiceField(FieldSpec("name", "Patient Name", FieldKind.TEXT), { form.name }, { form.name = it }),
        VoiceField(FieldSpec("age", "Age (in years)", FieldKind.NUMBER), { form.age }, { form.age = it }),
        VoiceField(FieldSpec("sex", "Sex", FieldKind.CHOICE, choices = Keys.sex), { form.sex }, { form.sex = it }),
        VoiceField(
            FieldSpec(
                "visitMark", "Visit for the month", FieldKind.CHOICE,
                choices = listOf(Choice("F", "First visit of the month", "F"), Choice("R", "Revisit in the month", "R")),
                voiceWords = mapOf("F" to listOf("first", "new"), "R" to listOf("revisit", "return", "repeat", "second", "again"))
            ),
            { if ((form.visitNo.trim().toIntOrNull() ?: 1) <= 1) "F" else "R" },
            { v ->
                onVisitMarkChosen()
                form.visitNo = if (v == "F") "1" else (form.visitNo.trim().toIntOrNull()?.takeIf { it >= 2 } ?: 2).toString()
            }
        ),
        VoiceField(FieldSpec("weight", "Weight (kg)", FieldKind.NUMBER), { form.weight }, { form.weight = it }),
        VoiceField(FieldSpec("height", "Height (cm)", FieldKind.NUMBER), { form.height }, { form.height = it }),
        VoiceField(FieldSpec("waist", "Waist circumference (cm)", FieldKind.NUMBER), { form.waist }, { form.waist = it }),
        VoiceField(
            FieldSpec("bp", "Blood pressure (mmHg)", FieldKind.TEXT),
            { if (form.sys.isNotBlank() && form.dia.isNotBlank()) "${form.sys}/${form.dia}" else "" },
            { v ->
                val parts = v.split('/')
                form.sys = parts.getOrNull(0).orEmpty()
                form.dia = parts.getOrNull(1).orEmpty()
            }
        ),
        VoiceField(
            FieldSpec(
                "condition", "Hypertension, diabetes or both", FieldKind.CHOICE, choices = Keys.condition,
                voiceWords = mapOf("DM" to listOf("diabetes", "diabetic", "sugar"), "BOTH" to listOf("both"))
            ),
            { form.condition },
            { v ->
                form.condition = v
                form.diagnosis = Dx.fit(v, form.diagnosis)
            }
        ),
        VoiceField(
            FieldSpec(
                "status", "Newly diagnosed or previously known (Key 2)", FieldKind.CHOICE, choices = lettered(Keys.status),
                voiceWords = mapOf(
                    "a" to listOf("new", "newly", "newly diagnosed", "new diagnosis"),
                    "b" to listOf("previously", "known", "previous", "old", "previously known")
                )
            ),
            { form.status },
            { form.status = it }
        ),
        VoiceField(FieldSpec("rbs", "RBS (mmol/L)", FieldKind.NUMBER), { form.rbs }, { form.rbs = it }),
        VoiceField(FieldSpec("fbs", "FBS (mmol/L)", FieldKind.NUMBER), { form.fbs }, { form.fbs = it }),
        VoiceField(FieldSpec("hba1c", "HbA1c (%)", FieldKind.NUMBER), { form.hba1c }, { form.hba1c = it }),
        VoiceField(
            FieldSpec(
                "diagnosis", "Diagnosis (Key 3)", FieldKind.MULTI, choices = lettered(Keys.diagnosis),
                voiceWords = mapOf(
                    "a" to listOf("type one", "type 1"),
                    "b" to listOf("type two", "type 2"),
                    "c" to listOf("gestational"),
                    "d" to listOf("secondary", "other causes"),
                    "e" to listOf("hypertension", "htn"),
                    "f" to listOf("preeclampsia", "pre eclampsia", "eclampsia")
                )
            ),
            { form.diagnosis },
            { v -> form.diagnosis = Dx.fit(form.condition, v) }
        ),
        VoiceField(
            FieldSpec("complications", "Complications / Comorbidities (Key 4)", FieldKind.MULTI, choices = complicationOptions),
            { form.complications.map { (k, v) -> k + v }.sorted().joinToString(",") },
            { v ->
                form.complications.clear()
                csv(v).forEach { code -> if (code.length >= 2) form.complications[code.substring(0, 1)] = code.substring(1) }
            }
        ),
        VoiceField(
            FieldSpec(
                "treatment", "Treatment (Key 5)", FieldKind.MULTI, choices = lettered(Keys.treatment),
                voiceWords = mapOf(
                    "a" to listOf("diet", "exercise", "lifestyle", "physical activity"),
                    "b" to listOf("ogla", "oral", "tablets", "pills", "metformin"),
                    "d" to listOf("insulin"),
                    "e" to listOf("antihypertensive", "anti hypertensive", "amlodipine"),
                    "f" to listOf("herbal"),
                    "g" to listOf("other")
                )
            ),
            { form.treatment.sorted().joinToString(",") },
            { v ->
                form.treatment.clear()
                form.treatment.addAll(csv(v))
            }
        ),
        VoiceField(
            FieldSpec("footScreened", "Diabetic foot screening (Y/N)", FieldKind.YESNO),
            { form.footScreened }, { form.footScreened = it }, { form.hasDiabetes }
        ),
        VoiceField(
            FieldSpec(
                "diabeticFoot", "Diabetic foot (New, Known, Nil)", FieldKind.CHOICE, choices = Keys.diabeticFoot,
                voiceWords = mapOf("NEW" to listOf("new"), "KNOWN" to listOf("known", "old"), "NIL" to listOf("nil", "none", "normal"))
            ),
            { form.diabeticFoot }, { form.diabeticFoot = it }, { form.hasDiabetes && form.footScreened == "Y" }
        ),
        VoiceField(
            FieldSpec(
                "footRisk", "Foot risk assessment (Key 6-A/B)", FieldKind.CHOICE, choices = lettered(Keys.footRisk),
                voiceWords = mapOf("A" to listOf("low", "low risk"), "B" to listOf("high", "high risk"))
            ),
            { form.footRisk }, { form.footRisk = it }, { form.hasDiabetes }
        ),
        VoiceField(
            FieldSpec(
                "footOutcome", "Footcare outcome (Key 7)", FieldKind.CHOICE, choices = lettered(Keys.footOutcome),
                voiceWords = mapOf(
                    "a" to listOf("healed"), "b" to listOf("debridement", "surgical"), "c" to listOf("amputation"),
                    "d" to listOf("lost", "loss", "follow up"), "e" to listOf("admitted"), "f" to listOf("referred")
                )
            ),
            { form.footOutcome }, { form.footOutcome = it },
            { form.hasDiabetes && (form.diabeticFoot == "NEW" || form.diabeticFoot == "KNOWN") }
        ),
        VoiceField(FieldSpec("tbScreened", "Screened for TB (Y/N)", FieldKind.YESNO), { form.tbScreened }, { form.tbScreened = it }),
        VoiceField(
            FieldSpec(
                "tbStatus", "TB status after screening (Key 8)", FieldKind.CHOICE, choices = lettered(Keys.tbStatus),
                voiceWords = mapOf(
                    "1" to listOf("presumed", "one"), "2" to listOf("no signs", "two", "none"), "3" to listOf("on treatment", "three")
                )
            ),
            { form.tbStatus }, { form.tbStatus = it }, { form.tbScreened == "Y" }
        ),
        VoiceField(FieldSpec("nhif", "Active NHIF", FieldKind.YESNO), { form.nhif }, { form.nhif = it }),
        VoiceField(FieldSpec("remarks", "Remarks", FieldKind.LONG_TEXT), { form.remarks }, { form.remarks = it })
    )
}
