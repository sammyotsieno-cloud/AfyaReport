package ke.co.afyareport.ui.patients

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import ke.co.afyareport.data.AppDatabase
import ke.co.afyareport.data.RegisterEntryEntity
import ke.co.afyareport.data.Repo
import ke.co.afyareport.data.createUnnumbered
import ke.co.afyareport.data.valuesToJson
import ke.co.afyareport.domain.FieldPrefs
import ke.co.afyareport.domain.buildFacts
import ke.co.afyareport.domain.enrolmentDiagnoses
import ke.co.afyareport.domain.knownDiagnoses
import ke.co.afyareport.domain.patientKey
import ke.co.afyareport.domain.registerCatalog
import ke.co.afyareport.domain.suggestPatientsFor
import ke.co.afyareport.ui.common.FieldForm
import ke.co.afyareport.ui.common.Notice
import ke.co.afyareport.ui.common.SuggestionPanel
import ke.co.afyareport.ui.theme.AfyaTopBar
import ke.co.afyareport.ui.voice.VoiceBar
import ke.co.afyareport.ui.voice.asVoiceFields
import ke.co.afyareport.ui.voice.rememberVoiceController
import ke.co.afyareport.ui.theme.Button
import ke.co.afyareport.ui.theme.OutlinedButton
import ke.co.afyareport.ui.theme.OutlinedTextField
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Period

/** Enrols a patient in the permanent register (MOH 270), column by column as the book prints them. */
@Composable
fun AddPatientScreen(repo: Repo, onBack: () -> Unit, onSaved: (Long) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val register = remember { registerCatalog.first { it.id == "moh270" } }
    val required = remember { FieldPrefs(context).required(register.id, register.fields) }
    val patients by repo.dao.observePatients().collectAsState(initial = emptyList())
    val visits by repo.dao.observeVisits().collectAsState(initial = emptyList())
    val entryFlow = remember { AppDatabase.get(context).entryDao().observe(register.id) }
    val entryRows by entryFlow.collectAsState(initial = emptyList())
    val today = remember { LocalDate.now() }
    val fieldPrefs = remember { FieldPrefs(context) }
    val values = remember { mutableStateMapOf("date" to (fieldPrefs.lastDate(register.id) ?: today.toEpochDay()).toString()) }
    val voice = rememberVoiceController(remember { register.fields.asVoiceFields(values) })
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<String?>(null) }
    var dismissed by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val no = values["patientNo"].orEmpty()
    val name = values["name"].orEmpty()
    val sex = values["sex"].orEmpty()
    val typedAge = values["age"]?.trim()?.toIntOrNull()
    val dobDay = values["dob"]?.toLongOrNull()
    val ageNum = typedAge ?: dobDay?.let { Period.between(LocalDate.ofEpochDay(it), today).years }
    val typedDx = values["diagnosis"].orEmpty().split(',').filter { it.isNotBlank() }.toSet()
    val facts = remember(patients, visits) { buildFacts(patients, visits) }
    val knownDx = remember(visits, entryRows) { knownDiagnoses(visits, enrolmentDiagnoses(entryRows)) }
    val key = patientKey(no)
    val exists = patients.firstOrNull { it.patientKey == key && key.isNotEmpty() }
    val suggestions = remember(facts, knownDx, no, name, ageNum, sex, typedDx) {
        suggestPatientsFor(facts, no, name, ageNum, sex, typedDx, knownDx, today)
    }.filter { it.facts.patient.id !in dismissed }

    fun filled(id: String): Boolean = when (id) {
        "age" -> !values["age"].isNullOrBlank() || !values["dob"].isNullOrBlank()
        else -> !values[id].isNullOrBlank()
    }

    val numberField: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = no,
                onValueChange = { values["patientNo"] = it; error = null },
                label = { Text("Patient no." + if ("patientNo" in required) " *" else "") },
                isError = errors.containsKey("patientNo"),
                supportingText = { errors["patientNo"]?.let { Text(it) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )
            if (exists != null) {
                Notice(
                    "Number ${exists.patientNo} is already enrolled" +
                        (if (exists.name.isNotBlank()) " as ${exists.name}" else "") + ".",
                    warning = true
                )
                OutlinedButton(onClick = { onSaved(exists.id) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Open that patient")
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { AfyaTopBar(title = "Enrol a patient", onBack = onBack) },
        bottomBar = { VoiceBar(voice) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "MOH 270, column by column. Serial Number is worked out for you. The patient number is optional: " +
                    "without one, the patient is recognised by name, age, sex and diagnosis. " +
                    "Fields marked * are compulsory, and you can change that from the register's card.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            error?.let { Notice(it, warning = true) }
            saved?.let { Notice(it) }

            FieldForm(
                fields = register.fields,
                values = values,
                required = required,
                errors = errors,
                custom = mapOf("patientNo" to numberField),
                onChange = { error = null; saved = null }
            )

            SuggestionPanel(
                suggestions = suggestions,
                onPick = { onSaved(it.facts.patient.id) },
                onDismiss = { dismissed = dismissed + it.facts.patient.id },
                pickLabel = "Open this patient"
            )

            Button(
                onClick = {
                    if (saving) return@Button
                    val missing = register.fields.filter { it.id in required && !filled(it.id) }
                    errors = missing.associate { it.id to "Fill this in." }
                    when {
                        exists != null -> error = "That number is already enrolled."
                        key.isEmpty() && name.isBlank() ->
                            error = "Enter the patient number or the name, so the patient can be recognised later."
                        values["age"].orEmpty().isNotBlank() && typedAge?.let { it in 0..120 } != true ->
                            error = "Age must be between 0 and 120."
                        missing.isNotEmpty() -> error = "Fill in the compulsory fields marked *."
                        else -> {
                            saving = true
                            scope.launch {
                                val p = if (key.isNotEmpty()) repo.registerPatient(no, name, sex, ageNum).first
                                else repo.createUnnumbered(name, sex, ageNum)
                                AppDatabase.get(context).entryDao().put(
                                    RegisterEntryEntity(register.id, p.id, valuesToJson(values.toMap()))
                                )
                                saving = false
                                fieldPrefs.setLastDate(register.id, values["date"]?.toLongOrNull() ?: today.toEpochDay())
                                val keptDate = values["date"]
                                values.clear()
                                if (keptDate != null) values["date"] = keptDate
                                errors = emptyMap()
                                dismissed = emptySet()
                                saved = "Saved " + p.patientNo.ifBlank { p.name.ifBlank { "patient" } } + ". Enrol the next one, or go back."
                            }
                        }
                    }
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save patient") }
        }
    }
}
