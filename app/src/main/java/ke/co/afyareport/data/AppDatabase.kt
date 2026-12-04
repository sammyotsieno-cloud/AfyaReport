package ke.co.afyareport.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [PatientEntity::class, VisitEntity::class, MonthCountsEntity::class, RegisterEntryEntity::class, VisitExtraEntity::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao
    abstract fun entryDao(): EntryDao
    abstract fun extraDao(): VisitExtraDao

    companion object {
        const val NAME = "afya_dmhtn.db"

        /** Patients can now carry sex and age, so they can be matched before any visit exists. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE patients ADD COLUMN sex TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE patients ADD COLUMN age INTEGER")
                db.execSQL("ALTER TABLE patients ADD COLUMN ageAsOf INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Registers can keep their own fields per patient, so the permanent register holds every column of its book. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `register_entries` (`registerId` TEXT NOT NULL, `patientId` INTEGER NOT NULL, `valuesJson` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`registerId`, `patientId`), FOREIGN KEY(`patientId`) REFERENCES `patients`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_register_entries_patientId` ON `register_entries` (`patientId`)")
            }
        }

        /** App-only extras for a visit, starting with the date the patient is asked to come again. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `visit_extras` (`visitId` INTEGER NOT NULL, `tca` INTEGER, PRIMARY KEY(`visitId`), FOREIGN KEY(`visitId`) REFERENCES `visits`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build().also { instance = it }
        }
    }
}
