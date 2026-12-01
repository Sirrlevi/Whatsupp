package com.sirrlevi.whatsupp.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ContactEntity::class, MessageEntity::class, ImportHistoryEntity::class],
    version = 4,
    exportSchema = false
)
abstract class WhatsuppDatabase : RoomDatabase() {
    abstract fun contactDao(): ContactDao
    abstract fun messageDao(): MessageDao
    abstract fun importHistoryDao(): ImportHistoryDao

    companion object {
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE contacts ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `import_history` (" +
                        "`id` TEXT NOT NULL, " +
                        "`contactId` TEXT NOT NULL, " +
                        "`sourceName` TEXT NOT NULL, " +
                        "`replaceExisting` INTEGER NOT NULL, " +
                        "`previousMessagesJson` TEXT NOT NULL, " +
                        "`importedMessagesJson` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`undone` INTEGER NOT NULL DEFAULT 0, " +
                        "PRIMARY KEY(`id`), " +
                        "FOREIGN KEY(`contactId`) REFERENCES `contacts`(`id`) " +
                            "ON UPDATE NO ACTION ON DELETE CASCADE" +
                    ")"
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_import_history_contactId` ON `import_history` (`contactId`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_import_history_createdAt` ON `import_history` (`createdAt`)")
            }
        }

        /** Messages got an `extra` column for calls, voice-note lengths and notices. Older rows get an empty value. */
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE messages ADD COLUMN extra TEXT NOT NULL DEFAULT ''")
            }
        }

        internal val ALL_MIGRATIONS: Array<Migration> get() = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

        @Volatile private var instance: WhatsuppDatabase? = null

        fun get(context: Context): WhatsuppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                WhatsuppDatabase::class.java,
                "whatsupp-local.db"
            ).addMigrations(*ALL_MIGRATIONS).build().also { instance = it }
        }
    }
}
