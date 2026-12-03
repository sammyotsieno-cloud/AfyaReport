package ke.co.afyareport.ui.patients

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ke.co.afyareport.data.AppDatabase
import ke.co.afyareport.data.PatientEntity
import ke.co.afyareport.data.RegisterEntryEntity
import ke.co.afyareport.data.Repo
import ke.co.afyareport.data.VisitEntity
import ke.co.afyareport.data.parseValues
import ke.co.afyareport.data.valuesToJson
import ke.co.afyareport.domain.FieldPrefs
import ke.co.afyareport.domain.properName
import ke.co.afyareport.domain.registerCatalog
import ke.co.afyareport.domain.visitToEnrolment
import ke.co.afyareport.ui.common.FieldForm
import ke.co.afyareport.ui.common.Notice
import ke.co.afyareport.ui.theme.AfyaTopBar
import ke.co.afyareport.ui.voice.VoiceBar
import ke.co.afyareport.ui.voice.asVoiceFields
import ke.co.afyareport.ui.voice.rememberVoiceController
import ke.co.afyareport.ui.theme.Button
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Period

/** Edits the permanent register (MOH 270) line of a patient who is already enrolled. */
@Composable
fun EditEnrolmentScreen(patientId: Long, repo: Repo, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val register = remember { registerCatalog.first { it.id == "moh270" } }
    val required = remember { FieldPrefs(context).required(register.id, register.fields) }
    val values = remember { mutableStateMapOf<String, String>() }
    val voiceFields = remember { register.fields.filter { it.id != "patientNo" } }
    val voice = rememberVoiceController(remember { voiceFields.asVoiceFields(values) })
    var patient by remember { mutableStateOf<PatientEntity?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now() }

    LaunchedEffect(patientId) {
        val p = repo.dao.getPatient(patientId)
        patient = p
        val saved = AppDatabase.get(context).entryDao().get(register.id, patientId)
        val base: Map<String, String> = if (saved != null) parseValues(saved.valuesJson) else {
            val first = repo.dao.observeVisits().first().filter { it.patientId == patientId }
                .minWithOrNull(compareBy<VisitEntity>({ it.visitDate }, { it.id }))
            first?.let { visitToEnrolment(it) } ?: emptyMap()
        }
        values.clear()
        values.putAll(base)
        if (p != null) {
            values["name"] = p.name
            values["sex"] = p.sex
            if (values["age"].isNullOrBlank() && values["dob"].isNullOrBlank()) p.age?.let { values["age"] = it.toString() }
        }
        loaded = true
    }

    val typedAge = values["age"]?.trim()?.toIntOrNull()
    val dobDay = values["dob"]?.toLongOrNull()
    val ageNum = typedAge ?: dobDay?.let { Period.between(LocalDate.ofEpochDay(it), today).years }

    fun filled(id: String): Boolean = when (id) {
        "age" -> !values["age"].isNullOrBlank() || !values["dob"].isNullOrBlank()
        else -> !values[id].isNullOrBlank()
    }

    val numberNote: @Composable () -> Unit = {
        Text(
            "Patient no.: " + (patient?.patientNo.orEmpty().ifBlank { "none yet" }) +
                ". Change it with the pencil on the patient page.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { AfyaTopBar(title = "Edit enrolment", onBack = onBack) },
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
            error?.let { Notice(it, warning = true) }
            if (!loaded) {
                Text("Loading...", style = MaterialTheme.typography.bodyMedium)
            } else {
                FieldForm(
                    fields = register.fields,
                    values = values,
                    required = required,
                    errors = errors,
                    custom = mapOf("patientNo" to numberNote),
                    onChange = { error = null }
                )
                Button(
                    onClick = {
                        val p = patient ?: return@Button
                        if (saving) return@Button
                        val missing = register.fields.filter { it.id in required && it.id != "patientNo" && !filled(it.id) }
                        errors = missing.associate { it.id to "Fill this in." }
                        when {
                            values["age"].orEmpty().isNotBlank() && typedAge?.let { it in 0..120 } != true ->
                                error = "Age must be between 0 and 120."
                            missing.isNotEmpty() -> error = "Fill in the compulsory fields marked *."
                            else -> {
                                saving = true
                                scope.launch {
                                    val newAge = ageNum ?: p.age
                                    repo.dao.updatePatient(
                                        p.copy(
                                            name = properName(values["name"].orEmpty()),
                                            sex = values["sex"].orEmpty(),
                                            age = newAge,
                                            ageAsOf = if (ageNum != null) today.toEpochDay() else p.ageAsOf
                                        )
                                    )
                                    AppDatabase.get(context).entryDao().put(
                                        RegisterEntryEntity(
                                            register.id, p.id,
                                            valuesToJson(values.toMap().filterKeys { it != "patientNo" })
                                        )
                                    )
                                    saving = false
                                    onBack()
                                }
                            }
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save enrolment") }
            }
        }
    }
}
