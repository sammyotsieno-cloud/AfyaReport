package ke.co.afyareport.ui.audit

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.pm.PackageInfoCompat
import ke.co.afyareport.data.AppDatabase
import ke.co.afyareport.data.Repo
import ke.co.afyareport.data.parseValues
import ke.co.afyareport.domain.AuditInput
import ke.co.afyareport.domain.AuditPatient
import ke.co.afyareport.domain.AuditRow
import ke.co.afyareport.domain.AuditVisit
import ke.co.afyareport.domain.AuditFix
import ke.co.afyareport.domain.auditRef
import ke.co.afyareport.domain.cleanAudit
import ke.co.afyareport.domain.buildReport740
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@Composable
fun AuditRoute(
    repo: Repo,
    onBack: () -> Unit,
    onOpenRegister: () -> Unit,
    onOpenPatient: (Long) -> Unit,
    onMerge: (Long, Long, Long) -> Unit
) {
    val context = LocalContext.current
    var start by remember { mutableStateOf<YearMonth?>(null) }
    LaunchedEffect(Unit) {
        val vs = repo.dao.allVisits()
        start = if (vs.isEmpty()) YearMonth.now() else YearMonth.from(LocalDate.ofEpochDay(vs.maxOf { it.visitDate }))
    }
    val first = start ?: return
    AuditScreen(
        startMonth = first,
        load = { m, names -> loadAudit(context, repo, m, names) },
        onBack = onBack,
        onOpen = { code, item ->
            val ref = auditRef(item)
            val visit = ref.visit
            if (code == "P09" && ref.patients.size >= 2) {
                onMerge(ref.patients[0], ref.patients[1], 0L)
            } else if (visit != null) {
                AuditFocus.set(visit, AuditFix.columns(code), "Proposed correction: " + AuditFix.hint(code) + "\n" + cleanAudit(item))
                onOpenRegister()
            } else if (ref.patients.isNotEmpty()) {
                onOpenPatient(ref.patients[0])
            }
        },
        onMoveVisit = { item ->
            val ref = auditRef(item)
            val visit = ref.visit
            if (visit != null && ref.patients.isNotEmpty()) onMerge(ref.patients[0], 0L, visit)
        }
    )
}

/** Reads everything the audit needs straight from the database, so it always checks the stored data and not what is on screen. */
suspend fun loadAudit(context: Context, repo: Repo, month: YearMonth, names: Boolean): AuditInput = withContext(Dispatchers.IO) {
    val db = AppDatabase.get(context)
    val patients = repo.dao.allPatients()
    val visits = repo.dao.allVisits()
    val counts = db.dao().observeCounts().first()
    val entries = db.entryDao().observe("moh270").first().associate { it.patientId to parseValues(it.valuesJson) }
    val tca = db.extraDao().observeAll().first().mapNotNull { e -> e.tca?.let { e.visitId to it } }.toMap()
    val zone = ZoneId.systemDefault()
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    val facts = listOf(
        "app version" to "${info.versionName} (${PackageInfoCompat.getLongVersionCode(info)})",
        "database version" to db.openHelper.readableDatabase.version.toString(),
        "device" to "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        "time zone" to java.util.TimeZone.getDefault().id,
        "today" to LocalDate.now().toString(),
        "monthly counts rows typed in" to counts.size.toString()
    )
    AuditInput(
        patients = patients.map {
            AuditPatient(it.id, it.patientNo, it.name, it.sex, it.age, Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate().toEpochDay())
        },
        visits = visits.map {
            AuditVisit(
                id = it.id, patientId = it.patientId, date = it.visitDate, age = it.age, sex = it.sex, mark = it.visitNo,
                weight = it.weightKg, height = it.heightCm, waist = it.waistCm, sys = it.bpSys, dia = it.bpDia,
                condition = it.condition, status = it.status, rbs = it.rbs, fbs = it.fbs, hba1c = it.hba1c,
                dx = it.diagnosis, comp = it.complications, tx = it.treatment,
                footScreen = it.footScreened, footState = it.diabeticFoot, footRisk = it.footRisk,
                riskFactors = it.footRiskFactors, footOutcome = it.footOutcome,
                tbScreen = it.tbScreened, tbStatus = it.tbStatus, nhif = it.nhif, remarks = it.remarks
            )
        },
        entries = entries,
        tca = tca,
        today = LocalDate.now(),
        period = month,
        includeNames = names,
        appFacts = facts,
        report = { f, t -> buildReport740(visits, f, t, counts).rows.map { AuditRow(it.kind.name, it.label, it.male, it.female, it.total, it.members) } }
    )
}
