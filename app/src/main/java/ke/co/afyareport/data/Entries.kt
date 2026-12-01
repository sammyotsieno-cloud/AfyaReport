package ke.co.afyareport.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

/** One row per patient per register, holding that register's fields as JSON, so a new register needs no new columns. */
@Entity(
    tableName = "register_entries",
    primaryKeys = ["registerId", "patientId"],
    foreignKeys = [
        ForeignKey(
            entity = PatientEntity::class,
            parentColumns = ["id"],
            childColumns = ["patientId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("patientId")]
)
data class RegisterEntryEntity(
    val registerId: String,
    val patientId: Long,
    val valuesJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface EntryDao {
    @Query("SELECT * FROM register_entries WHERE registerId = :registerId")
    fun observe(registerId: String): Flow<List<RegisterEntryEntity>>

    @Query("SELECT * FROM register_entries WHERE registerId = :registerId AND patientId = :patientId")
    suspend fun get(registerId: String, patientId: Long): RegisterEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entry: RegisterEntryEntity)
}

fun parseValues(json: String): Map<String, String> = runCatching {
    val o = JSONObject(json)
    o.keys().asSequence().associateWith { o.optString(it) }
}.getOrDefault(emptyMap())

fun valuesToJson(values: Map<String, String>): String {
    val o = JSONObject()
    values.forEach { (k, v) -> if (v.isNotBlank()) o.put(k, v) }
    return o.toString()
}
