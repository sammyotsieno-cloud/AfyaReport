@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package ke.co.afyareport.ui.visit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import ke.co.afyareport.ui.theme.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import ke.co.afyareport.ui.theme.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import ke.co.afyareport.data.Repo
import ke.co.afyareport.data.saveChangedVisit
import ke.co.afyareport.data.saveNewVisit
import ke.co.afyareport.domain.diagnosisIds
import ke.co.afyareport.domain.enrolmentDiagnoses
import ke.co.afyareport.domain.knownDiagnoses
import ke.co.afyareport.domain.suggestPatientsFor
import ke.co.afyareport.data.VisitEntity
import ke.co.afyareport.domain.DraftStore
import ke.co.afyareport.domain.FormField
import ke.co.afyareport.domain.Keys
import ke.co.afyareport.domain.RegisterPrefs
import ke.co.afyareport.domain.Suggestion
import ke.co.afyareport.domain.asDate
import ke.co.afyareport.domain.bmiBand
import ke.co.afyareport.domain.buildFacts
import ke.co.afyareport.domain.dayFormat
import ke.co.afyareport.domain.evaluateMatch
import ke.co.afyareport.domain.labelOf
import ke.co.afyareport.domain.patientKey
import ke.co.afyareport.domain.recurringProfile
import ke.co.afyareport.domain.suggestPatients
import ke.co.afyareport.ui.common.DatePickDialog
import ke.co.afyareport.ui.common.MultiChoice
import ke.co.afyareport.ui.common.Notice
import ke.co.afyareport.ui.common.NumberField
import ke.co.afyareport.ui.common.SingleChoice
import ke.co.afyareport.ui.common.SuggestionPanel
import ke.co.afyareport.ui.theme.AfyaTopBar
import ke.co.afyareport.ui.theme.Button
import ke.co.afyareport.ui.theme.OutlinedButton
import ke.co.afyareport.domain.Dx
import ke.co.afyareport.ui.voice.VoiceBar
import ke.co.afyareport.ui.voice.rememberVoiceController
import ke.co.afyareport.data.AppDatabase
import ke.co.afyareport.data.VisitExtraEntity
import ke.co.afyareport.domain.Choice
import ke.co.afyareport.ui.common.KeyChips
import ke.co.afyareport.ui.theme.SectionHeader
import kotlinx.coroutines.launch
import java.time.LocalDate

private fun toggle(list: MutableList<String>, code: String) {
    if (!list.remove(code)) list.add(code)
}

/** Add a visit, or edit one (entryId = 0 means a new visit). */
@Composable
fun VisitFormScreen(
    entryId: Long,
    startPatientNo: String,
    startPatientId: Long = -1L,
    repo: Repo,
    prefs: RegisterPrefs,
    drafts: DraftStore,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val form = remember { VisitForm() }
    val required = remember { prefs.required() }
    val patients by repo.dao.observePatients().collectAsState(initial = emptyList())
    val visits by repo.dao.observeVisits().collectAsState(initial = emptyList())
    val afyaCtx = androidx.compose.ui.platform.LocalContext.current
    val entryFlow = remember { ke.co.afyareport.data.AppDatabase.get(afyaCtx).entryDao().observe("moh270") }
    val entryRows by entryFlow.collectAsState(initial = emptyList())

    var existing by remember { mutableStateOf<VisitEntity?>(null) }
    var visitNoTouched by remember { mutableStateOf(entryId != 0L) }
    var prefilledFor by remember { mutableStateOf(-1L) }
    var errors by remember { mutableStateOf<Map<FormField, String>>(emptyMap()) }
    var savedNote by remember { mutableStateOf<String?>(null) }
    var pickDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var showComp by remember { mutableStateOf(false) }
    var restored by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(entryId != 0L) }
    var finished by remember { mutableStateOf(false) }
    var pendingNext by remember { mutableStateOf<Boolean?>(null) }
    var dismissed by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var linkedId by remember { mutableStateOf<Long?>(null) }
    var tcaDay by remember { mutableStateOf<Long?>(null) }
    var pickTca by remember { mutableStateOf(false) }
    val voice = rememberVoiceController(remember { visitVoiceFields(form) { visitNoTouched = true } })
    val extraDao = remember { AppDatabase.get(afyaCtx).extraDao() }

    LaunchedEffect(entryId) {
        if (entryId != 0L) {
            val v = repo.dao.getVisit(entryId)
            if (v != null) {
                existing = v
                form.load(v, repo.dao.getPatient(v.patientId))
                linkedId = v.patientId
                tcaDay = extraDao.get(v.id)?.tca
                if (form.complications.isNotEmpty()) showComp = true
            }
        } else {
            prefs.lastDate()?.let { form.date = LocalDate.ofEpochDay(it) }
            val draft = drafts.loadJson()
            if (draft != null) {
                runCatching { form.fromJson(draft) }
                restored = form.hasContent()
                visitNoTouched = form.visitNo.isNotBlank()
                if (form.complications.isNotEmpty()) showComp = true
            }
            if (startPatientNo.isNotBlank() && form.patientNo.isBlank()) form.patientNo = startPatientNo
            if (startPatientId > 0 && form.patientNo.isBlank()) linkedId = startPatientId
            ready = true
        }
    }

    // Keeps an unfinished new entry safe. Stops for good once the visit is saved.
    LaunchedEffect(ready) {
        if (entryId == 0L && ready) {
            snapshotFlow { if (form.hasContent()) form.toJson() else null }.collect { json ->
                if (!finished) {
                    if (json == null) drafts.clear() else drafts.save(json)
                }
            }
        }
    }

    val key = patientKey(form.patientNo)
    val byNumber = patients.firstOrNull { it.patientKey == key && key.isNotEmpty() }
    val linked = patients.firstOrNull { it.id == linkedId }?.takeIf { key.isEmpty() || it.patientKey == key }
    val matched = byNumber ?: linked
    val others = visits.filter { v ->
        matched != null && v.patientId == matched.id && v.id != (existing?.id ?: -1L)
    }
    val sameDay = others.any { it.visitDate == form.date.toEpochDay() }
    val monthCount = others.count {
        val d = it.visitDate.asDate()
        d.year == form.date.year && d.month == form.date.month
    }

    val facts = remember(patients, visits) { buildFacts(patients, visits) }
    val knownDx = remember(visits, entryRows) { knownDiagnoses(visits, enrolmentDiagnoses(entryRows)) }
    val typedAge = form.age.trim().toIntOrNull()
    val typedDx = diagnosisIds(runCatching { form.toEntity(null).diagnosis }.getOrDefault(""))
    val matchedFacts = matched?.let { m -> facts.firstOrNull { it.patient.id == m.id } }
    val conflicts = if (matchedFacts != null && existing == null) {
        evaluateMatch(matchedFacts, form.patientNo, form.name, typedAge, form.sex, form.date).conflicts
    } else emptyList()
    val suggestions = remember(facts, knownDx, typedDx, form.patientNo, form.name, typedAge, form.sex, form.date, existing?.id) {
        if (existing != null) emptyList()
        else suggestPatientsFor(facts, form.patientNo, form.name, typedAge, form.sex, typedDx, knownDx, form.date)
    }.filter { it.facts.patient.id !in dismissed }
        .let { if (matched != null && conflicts.isEmpty()) emptyList() else it }

    LaunchedEffect(key, monthCount, form.date, matched?.id) {
        if (!visitNoTouched && (key.isNotEmpty() || matched != null) && !finished) form.visitNo = (monthCount + 1).toString()
    }

    LaunchedEffect(matched?.id, visits.size) {
        val m = matched
        if (existing == null && m != null && prefilledFor != m.id) {
            val theirs = visits.filter { it.patientId == m.id }
            if (theirs.isNotEmpty()) {
                prefilledFor = m.id
                form.applyProfile(recurringProfile(m, theirs, form.date))
            }
        }
    }

    fun star(f: FormField) = if (f in required) " *" else ""

    fun applySuggestion(s: Suggestion) {
        val p = s.facts.patient
        form.patientNo = p.patientNo
        linkedId = p.id
        form.applyProfile(recurringProfile(p, visits.filter { it.patientId == p.id }, form.date))
        prefilledFor = p.id
        visitNoTouched = false
        savedNote = null
    }

    fun save(addNext: Boolean, force: Boolean = false) {
        if (saving || finished) return
        val found = form.validate(required)
            .filterKeys { it != FormField.PATIENT_NO || FormField.PATIENT_NO in required }
            .toMutableMap()
            .also { m ->
                if (FormField.DIAGNOSIS in required && form.condition == "BOTH" &&
                    (Dx.dmPart(form.diagnosis).isEmpty() || Dx.htnPart(form.diagnosis).isEmpty())
                ) {
                    m[FormField.DIAGNOSIS] = "Pick one diabetes diagnosis and one hypertension diagnosis."
                }
            }
        errors = found
        if (found.isNotEmpty()) {
            scope.launch { scroll.animateScrollTo(0) }
            return
        }
        if (existing == null && sameDay && !force) {
            pendingNext = addNext
            return
        }
        saving = true
        scope.launch {
            val base = existing
            val entity = form.toEntity(base)
            val label = form.patientNo.trim().ifBlank { form.name.ifBlank { "patient" } }
            val wasEnrolled = matched != null
            finished = true
            drafts.clear()
            try {
                if (base == null) {
                    val savedId = repo.saveNewVisit(form.patientNo, form.name, matched?.id, form.sex, typedAge, entity)
                    if (tcaDay != null) extraDao.put(VisitExtraEntity(savedId, tcaDay))
                } else {
                    repo.saveChangedVisit(form.patientNo, form.name, base.patientId, entity)
                    if (tcaDay != null) extraDao.put(VisitExtraEntity(base.id, tcaDay)) else extraDao.delete(base.id)
                }
                prefs.setLastDate(form.date.toEpochDay())
            } catch (e: Exception) {
                finished = false
                saving = false
                savedNote = "The visit could not be saved. Please try again."
                return@launch
            }
            drafts.clear()
            saving = false
            if (addNext && base == null) {
                form.reset()
                visitNoTouched = false
                prefilledFor = -1L
                errors = emptyMap()
                showComp = false
                dismissed = emptySet()
                prefs.lastDate()?.let { form.date = LocalDate.ofEpochDay(it) }
                tcaDay = null
                savedNote = "Saved $label" + if (wasEnrolled) " (revisit)" else " (new patient)"
                finished = false
                scroll.scrollTo(0)
            } else {
                onBack()
            }
        }
    }

    if (pickDate) {
        DatePickDialog(form.date, { form.date = it }, { pickDate = false })
    }
    pendingNext?.let { next ->
        AlertDialog(
            onDismissRequest = { pendingNext = null },
            title = { Text("Add another visit on the same day?") },
            text = {
                Text(
                    "This patient already has a visit on ${form.date.format(dayFormat)}. " +
                        "If you meant to change that visit, cancel and open it from the patient's summary."
                )
            },
            confirmButton = {
                TextButton(onClick = { pendingNext = null; save(next, force = true) }) { Text("Add as another visit") }
            },
            dismissButton = { TextButton(onClick = { pendingNext = null }) { Text("Cancel") } }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this visit?") },
            text = { Text("It will be removed from the register and from every report.") },
            confirmButton = {
                TextButton(onClick = {
                    val v = existing
                    scope.launch {
                        if (v != null) repo.dao.deleteVisit(v.id)
                        confirmDelete = false
                        onBack()
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            Column {
                VoiceBar(voice, bottomInset = false)
                val top = suggestions.firstOrNull()
                if (top != null && existing == null) {
                    Surface(color = MaterialTheme.colorScheme.tertiaryContainer) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                                .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Same patient as ${top.facts.patient.patientNo.ifBlank { "the unnumbered patient" }}" +
                                    (if (top.facts.patient.name.isNotBlank()) " (${top.facts.patient.name})" else "") + "?",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { applySuggestion(top) }) { Text("Use") }
                        }
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                            )
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (existing == null) {
                            OutlinedButton(
                                onClick = { save(false) },
                                enabled = !saving,
                                modifier = Modifier.weight(1f)
                            ) { Text("Save and close") }
                            Button(
                                onClick = { save(true) },
                                enabled = !saving,
                                modifier = Modifier.weight(1.4f)
                            ) { Text("Save and next") }
                        } else {
                            Button(
                                onClick = { save(false) },
                                enabled = !saving,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Save changes") }
                        }
                    }
                }
            }
        },
        topBar = {
            AfyaTopBar(
                title = if (existing != null) "Edit visit" else "Add a visit",
                onBack = onBack,
                actions = {
                    if (existing != null) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete visit")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scroll)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            savedNote?.let { Notice(it) }
            if (restored && existing == null) {
                Notice("Your unsaved entry was restored. You can leave any time. It stays here until you save or discard it.")
                OutlinedButton(
                    onClick = {
                        form.reset()
                        visitNoTouched = false
                        prefilledFor = -1L
                        showComp = false
                        restored = false
                        dismissed = emptySet()
                        drafts.clear()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Discard this entry and start over") }
            }
            if (errors.isNotEmpty()) Notice("Please fix the marked fields.", warning = true)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Visit date: ${form.date.format(dayFormat)}")
                }
                errors[FormField.DATE]?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }

            OutlinedTextField(
                value = form.patientNo,
                onValueChange = { form.patientNo = it; savedNote = null },
                label = { Text("Patient number" + star(FormField.PATIENT_NO)) },
                isError = errors.containsKey(FormField.PATIENT_NO),
                supportingText = { errors[FormField.PATIENT_NO]?.let { Text(it) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )
            if (matched != null) {
                val last = others.maxOfOrNull { it.visitDate }
                Notice(
                    "Already enrolled" +
                        (if (matched.name.isNotBlank()) ": ${matched.name}" else "") +
                        ". ${others.size} other visit(s) recorded" +
                        (if (last != null) ", last on ${last.asDate().format(dayFormat)}" else "") + "."
                )
                if (conflicts.isNotEmpty()) {
                    Notice(
                        "Number ${matched.patientNo} is already enrolled, but this entry has " +
                            conflicts.joinToString(" and ") + ". Check that the number is right.",
                        warning = true
                    )
                }
                if (sameDay) {
                    Notice(
                        "This patient already has a visit on ${form.date.format(dayFormat)}. Check that this is not a duplicate.",
                        warning = true
                    )
                }
            } else if (key.isNotEmpty()) {
                Notice("New patient number. The patient is enrolled automatically when you save.")
            }

            if (matched != null && matched.name.isNotBlank()) {
                Text(
                    "Name: ${matched.name}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                OutlinedTextField(
                    value = form.name,
                    onValueChange = { form.name = it },
                    label = { Text("Name (optional, saved once in the patient list)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            SectionHeader("Patient (D, E, F)")
            NumberField("Age (years)" + star(FormField.AGE), form.age, { form.age = it }, errors[FormField.AGE], decimal = false)
            SingleChoice("Sex" + star(FormField.SEX), Keys.sex, form.sex, { form.sex = it }, errors[FormField.SEX])
            if (existing == null) {
                SuggestionPanel(
                    suggestions = suggestions,
                    onPick = { applySuggestion(it) },
                    onDismiss = { dismissed = dismissed + it.facts.patient.id }
                )
            }
            KeyChips(
                label = "Visit for the month" + star(FormField.VISIT_NO),
                options = listOf(Choice("F", "First visit of the month", "F"), Choice("R", "Revisit in the month", "R")),
                selected = setOf(if ((form.visitNo.trim().toIntOrNull() ?: (monthCount + 1)) <= 1) "F" else "R"),
                onToggle = { code ->
                    visitNoTouched = true
                    form.visitNo = if (code == "F") "1" else maxOf(monthCount + 1, 2).toString()
                },
                error = errors[FormField.VISIT_NO]
            )

            SectionHeader("Measurements (G to K)")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField("Weight (kg)" + star(FormField.WEIGHT), form.weight, { form.weight = it }, errors[FormField.WEIGHT], modifier = Modifier.weight(1f))
                NumberField("Height (cm)" + star(FormField.HEIGHT), form.height, { form.height = it }, errors[FormField.HEIGHT], modifier = Modifier.weight(1f))
            }
            form.bmi?.let { b ->
                val band = bmiBand(b) ?: ""
                Text(
                    "BMI $b  •  Key 1: $band (${Keys.bmiBands.labelOf(band)})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            NumberField("Waist circumference (cm)" + star(FormField.WAIST), form.waist, { form.waist = it }, errors[FormField.WAIST])
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NumberField("BP top" + star(FormField.BP), form.sys, { form.sys = it }, errors[FormField.BP]?.let { " " }, decimal = false, modifier = Modifier.weight(1f))
                    NumberField("BP bottom", form.dia, { form.dia = it }, errors[FormField.BP]?.let { " " }, decimal = false, modifier = Modifier.weight(1f))
                }
                errors[FormField.BP]?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }

            SectionHeader("Condition (L, M, N)")
            SingleChoice(
                "Hypertension, diabetes or both" + star(FormField.CONDITION), Keys.condition, form.condition,
                { c ->
                    form.condition = c
                    form.diagnosis = Dx.fit(c, form.diagnosis)
                },
                errors[FormField.CONDITION]
            )
            SingleChoice(
                "Newly diagnosed or previously known" + star(FormField.STATUS), Keys.status, form.status,
                { form.status = it }, errors[FormField.STATUS], showCode = true
            )

            SectionHeader("Tests and diagnosis (O, P, Q)")
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NumberField("RBS (mmol/L)" + star(FormField.BLOOD_SUGAR), form.rbs, { form.rbs = it }, errors[FormField.BLOOD_SUGAR]?.let { " " }, modifier = Modifier.weight(1f))
                    NumberField("FBS (mmol/L)", form.fbs, { form.fbs = it }, errors[FormField.BLOOD_SUGAR]?.let { " " }, modifier = Modifier.weight(1f))
                }
                errors[FormField.BLOOD_SUGAR]?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
            NumberField("HbA1c (%)" + star(FormField.HBA1C), form.hba1c, { form.hba1c = it }, errors[FormField.HBA1C])
            DiagnosisPicker(
                "Diagnosis (Key 3)" + star(FormField.DIAGNOSIS), form.condition, form.diagnosis,
                { form.diagnosis = it }, errors[FormField.DIAGNOSIS]
            )


            SectionHeader("Complications and treatment (R, S)")
            OutlinedButton(onClick = { showComp = !showComp }, modifier = Modifier.fillMaxWidth()) {
                Text(if (showComp) "Hide complications" else "Complications (${form.complications.size} ticked)")
            }
            if (showComp) {
                Keys.complicationKinds.forEach { kind ->
                    val cur = form.complications[kind.code]
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            kind.label + if (kind.code in Keys.addedByApp) " (added by the app)" else "",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = cur == "1",
                                onClick = { form.toggleComplication(kind.code, "1") },
                                label = { Text("${kind.code}1") }
                            )
                            FilterChip(
                                selected = cur == "2",
                                onClick = { form.toggleComplication(kind.code, "2") },
                                label = { Text("${kind.code}2") }
                            )
                        }
                    }
                }
            }

            MultiChoice(
                "Treatment" + star(FormField.TREATMENT), Keys.treatment, form.treatment,
                { toggle(form.treatment, it) }, errors[FormField.TREATMENT], showCode = true
            )

            if (form.hasDiabetes) {
                SectionHeader("Diabetic foot (T to W)")
                SingleChoice(
                    "Screened for diabetic foot" + star(FormField.FOOT_SCREENING), Keys.yesNo, form.footScreened,
                    { form.footScreened = it }, errors[FormField.FOOT_SCREENING]
                )
                if (form.footScreened == "Y") {
                    SingleChoice("Diabetic foot", Keys.diabeticFoot, form.diabeticFoot, { form.diabeticFoot = it })
                }
                SingleChoice(
                    "Foot risk (Key 6)" + star(FormField.FOOT_RISK), Keys.footRisk, form.footRisk,
                    { form.footRisk = it }, errors[FormField.FOOT_RISK], showCode = true
                )
                if (form.footRisk == "B") {
                    MultiChoice("Which apply", Keys.footRiskFactors, form.footFactors, { toggle(form.footFactors, it) }, showCode = true)
                }
                if (form.diabeticFoot == "NEW" || form.diabeticFoot == "KNOWN") {
                    SingleChoice("Footcare outcome (Key 7)", Keys.footOutcome, form.footOutcome, { form.footOutcome = it }, showCode = true)
                }
            }

            SectionHeader("TB, NHIF and remarks (X to AA)")
            SingleChoice(
                "Screened for TB" + star(FormField.TB_SCREENING), Keys.yesNo, form.tbScreened,
                { form.tbScreened = it }, errors[FormField.TB_SCREENING]
            )
            if (form.tbScreened == "Y") {
                SingleChoice("TB status after screening (Key 8)", Keys.tbStatus, form.tbStatus, { form.tbStatus = it }, showCode = true)
            }
            SingleChoice("Active NHIF" + star(FormField.NHIF), Keys.yesNo, form.nhif, { form.nhif = it }, errors[FormField.NHIF])
            OutlinedTextField(
                value = form.remarks,
                onValueChange = { form.remarks = it },
                label = { Text("Remarks (optional)") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(onClick = { pickTca = true }, modifier = Modifier.fillMaxWidth()) {
                Text("To come again (TCA, app only): " + (tcaDay?.let { LocalDate.ofEpochDay(it).format(dayFormat) } ?: "not set"))
            }
            if (tcaDay != null) {
                TextButton(onClick = { tcaDay = null }) { Text("Clear TCA date") }
            }
            if (pickTca) {
                DatePickDialog(tcaDay?.let { LocalDate.ofEpochDay(it) } ?: form.date.plusDays(30), { tcaDay = it.toEpochDay() }, { pickTca = false })
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
