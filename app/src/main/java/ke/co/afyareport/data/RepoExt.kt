package ke.co.afyareport.data

import ke.co.afyareport.domain.patientKey
import ke.co.afyareport.domain.properName
import java.time.LocalDate
import java.util.UUID

/** Enrols a patient who has no number. A hidden internal key keeps them unique, and a number can be added later. */
suspend fun Repo.createUnnumbered(name: String, sex: String, age: Int?): PatientEntity {
    val key = "~" + UUID.randomUUID().toString().replace("-", "").take(12)
    dao.insertPatient(
        PatientEntity(
            patientNo = "",
            patientKey = key,
            name = properName(name),
            sex = sex,
            age = age,
            ageAsOf = LocalDate.now().toEpochDay()
        )
    )
    return dao.findPatient(key) ?: error("The patient could not be saved")
}

/** Saves a new visit. With a number it works as before; without one it uses the chosen patient, or enrols a new one. */
suspend fun Repo.saveNewVisit(
    patientNo: String, name: String, linkedId: Long?, sex: String, age: Int?, visit: VisitEntity
): Long {
    if (patientKey(patientNo).isNotEmpty()) return addVisit(patientNo, name, visit)
    val id = linkedId ?: createUnnumbered(name, sex, age).id
    return dao.insertVisit(visit.copy(patientId = id))
}

/** Saves changes to a visit. Without a number the visit stays with its patient. */
suspend fun Repo.saveChangedVisit(patientNo: String, name: String, patientId: Long, visit: VisitEntity) {
    if (patientKey(patientNo).isNotEmpty()) {
        changeVisit(patientNo, name, visit)
        return
    }
    dao.updateVisit(visit.copy(patientId = patientId, updatedAt = System.currentTimeMillis()))
}

/** Gives a patient who was enrolled without a number their number. Returns false if it belongs to someone else. */
suspend fun Repo.giveNumber(patientId: Long, patientNo: String): Boolean {
    val no = patientNo.trim()
    val key = patientKey(no)
    if (key.isEmpty()) return false
    val taken = dao.findPatient(key)
    if (taken != null && taken.id != patientId) return false
    val p = dao.getPatient(patientId) ?: return false
    dao.updatePatient(p.copy(patientNo = no, patientKey = key))
    return true
}
