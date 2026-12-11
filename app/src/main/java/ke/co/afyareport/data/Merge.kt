package ke.co.afyareport.data

import android.content.Context
import androidx.room.withTransaction
import ke.co.afyareport.domain.registerCatalog

/** Moves every visit of [dropId] to [keepId], fills blanks on the kept patient, then removes [dropId]. Returns an error text, or null. */
suspend fun mergePatients(context: Context, repo: Repo, keepId: Long, dropId: Long): String? {
    if (keepId == dropId) return "Pick two different patients."
    val db = AppDatabase.get(context)
    val dao = db.dao()
    val keep = dao.getPatient(keepId) ?: return "The first patient no longer exists."
    val drop = dao.getPatient(dropId) ?: return "The second patient no longer exists."
    val now = System.currentTimeMillis()
    db.withTransaction {
        dao.allVisits().filter { it.patientId == dropId }.forEach { dao.updateVisit(it.copy(patientId = keepId, updatedAt = now)) }
        val entries = db.entryDao()
        for (r in registerCatalog) {
            val mine = entries.get(r.id, keepId)
            val theirs = entries.get(r.id, dropId)
            if (mine == null && theirs != null) entries.put(theirs.copy(patientId = keepId, updatedAt = now))
        }
        val patch = keep.copy(
            name = if (keep.name.isBlank()) drop.name else keep.name,
            sex = if (keep.sex.isBlank()) drop.sex else keep.sex,
            age = keep.age ?: drop.age,
            ageAsOf = if (keep.age == null && drop.age != null) drop.ageAsOf else keep.ageAsOf
        )
        if (patch != keep) dao.updatePatient(patch)
        dao.deletePatient(dropId)
    }
    if (keep.patientNo.isBlank() && drop.patientNo.isNotBlank()) repo.giveNumber(keepId, drop.patientNo)
    return null
}

/** Gives one visit to another patient. A patient left with no visits and no enrolment is removed. */
suspend fun moveVisit(context: Context, visitId: Long, toId: Long): String? {
    val db = AppDatabase.get(context)
    val dao = db.dao()
    val v = dao.getVisit(visitId) ?: return "That visit no longer exists."
    if (v.patientId == toId) return null
    if (dao.getPatient(toId) == null) return "That patient no longer exists."
    val from = v.patientId
    dao.updateVisit(v.copy(patientId = toId, updatedAt = System.currentTimeMillis()))
    val left = dao.allVisits().count { it.patientId == from }
    val enrolled = registerCatalog.any { db.entryDao().get(it.id, from) != null }
    if (left == 0 && !enrolled) dao.deletePatient(from)
    return null
}
