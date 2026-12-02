package ke.co.afyareport.domain

data class KeySection(val title: String, val lines: List<String>)

private fun List<KeyItem>.letterLines() = filter { it.letter() != null }.map { "${it.letter()}. ${it.label}" }

private fun comp(letter: String, name: String) =
    listOf("${letter}1 New $name", "${letter}2 Pre existing $name")

/** The keys as printed under each register, in printed order. */
object KeyBook {
    val moh222 = listOf(
        KeySection("1. BMI", listOf("a. ≤ 18.4", "b. 18.5 - 24.9", "c. 25 - 29.9", "d. ≥ 30")),
        KeySection("2. HTN or DM or Both Status", listOf("a. Newly Diagnosed", "b. Previously Known diagnosis")),
        KeySection(
            "3. Primary Diagnosis",
            listOf(
                "a. Type 1 Diabetes Mellitus (T1 DM)", "b. Type 2 Diabetes Mellitus (T2 DM)",
                "c. Gestational Diabetes Mellitus (GDM)", "d. Diabetes secondary to other causes",
                "e. Hypertension", "f. Pre-Eclampsia"
            )
        ),
        KeySection(
            "4. Complications / co-morbidities",
            comp("a", "Retinopathy") + comp("b", "Peripheral Neuropathy") +
                comp("c", "Nephropathy / Kidney Disease / Renal Disease") +
                comp("e", "Ischaemic heart disease") + comp("g", "Peripheral vascular disease") +
                comp("h", "Erectile dysfunction") + comp("j", "Cataracts") + comp("k", "Dental complication") +
                comp("l", "Dyslipidemia") + comp("m", "Obesity") + comp("n", "HIV") + comp("o", "TB") +
                listOf("d1 / d2 Stroke and f1 / f2 Heart failure are added by the app. The page summary counts them.")
        ),
        KeySection(
            "5. Treatment",
            listOf(
                "a. Diet & physical activity", "b. Oral glucose-lowering agents (OGLAs)", "c. Insulin and OGLAs",
                "d. Insulin", "e. Anti hypertensive", "f. Herbal", "g. Other"
            )
        ),
        KeySection(
            "6-A. Low Risk Patient",
            listOf("All of the following:", "i. Intact protective sensation", "ii. Pedal pulses present", "iii. No deformity", "iv. No prior foot ulcer", "v. No amputation")
        ),
        KeySection(
            "6-B. High Risk Patient",
            listOf("One or more of the following:", "i. Loss of protective sensation", "ii. Absent pedal pulses", "iii. Foot deformity", "iv. History of foot ulcer", "v. Prior amputation")
        ),
        KeySection("7. Outcome", listOf("a. Ulcer healed", "b. Surgical debridement", "c. Amputation", "d. Loss to follow up", "e. Admitted", "f. Referred")),
        KeySection("8. TB status after screening", listOf("1. Presumed TB", "2. No signs", "3. On TB Treatment"))
    )

    val moh270 = listOf(
        KeySection("1. Primary Diagnosis at enrolment", Keys270.diagnosis.letterLines()),
        KeySection("2. Complications/Comorbidities at enrolment", Keys270.complications.letterLines()),
        KeySection("3. Treatment at enrolment", Keys270.treatment.letterLines())
    )
}
