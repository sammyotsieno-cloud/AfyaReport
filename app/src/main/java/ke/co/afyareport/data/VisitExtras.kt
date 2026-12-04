package ke.co.afyareport.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** App-only details of a visit that are not a column of the printed book. [tca] is the date to come again, as an epoch day. */
@Entity(
    tableName = "visit_extras",
    foreignKeys = [
        ForeignKey(
            entity = VisitEntity::class,
            parentColumns = ["id"],
            childColumns = ["visitId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class VisitExtraEntity(
    @PrimaryKey val visitId: Long,
    val tca: Long? = null
)

@Dao
interface VisitExtraDao {
    @Query("SELECT * FROM visit_extras")
    fun observeAll(): Flow<List<VisitExtraEntity>>

    @Query("SELECT * FROM visit_extras WHERE visitId = :visitId")
    suspend fun get(visitId: Long): VisitExtraEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(extra: VisitExtraEntity)

    @Query("DELETE FROM visit_extras WHERE visitId = :visitId")
    suspend fun delete(visitId: Long)
}
