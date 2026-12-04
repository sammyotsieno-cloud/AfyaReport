package ke.co.afyareport.domain

import android.content.Context

/** Which fields are compulsory, and the last date used, kept separately for each register. */
class FieldPrefs(context: Context) {
    private val sp = context.getSharedPreferences("afyareport_fields", Context.MODE_PRIVATE)

    fun required(registerId: String, fields: List<FieldSpec>): Set<String> {
        val saved = sp.getStringSet("req_$registerId", null)
        return fields.filter { it.locked || (if (saved == null) it.defaultRequired else it.id in saved) }
            .map { it.id }.toSet()
    }

    fun set(registerId: String, fields: List<FieldSpec>, fieldId: String, on: Boolean) {
        val cur = required(registerId, fields).toMutableSet()
        if (on) cur.add(fieldId) else cur.remove(fieldId)
        sp.edit().putStringSet("req_$registerId", HashSet(cur)).apply()
    }

    /** The date last used when entering patients in this register, as an epoch day. */
    fun lastDate(registerId: String): Long? =
        if (sp.contains("date_$registerId")) sp.getLong("date_$registerId", 0L) else null

    fun setLastDate(registerId: String, epochDay: Long) {
        sp.edit().putLong("date_$registerId", epochDay).apply()
    }
}
