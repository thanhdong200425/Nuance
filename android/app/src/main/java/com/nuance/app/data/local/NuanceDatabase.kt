package com.nuance.app.data.local

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL

@Database(
    entities = [
        CardEntity::class,
        FsrsStateEntity::class,
        ReviewLogEntity::class,
        LookupHistoryEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class NuanceDatabase : RoomDatabase() {
    abstract fun nuanceDao(): NuanceDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE `cards` ADD COLUMN `register_level` INTEGER")
                connection.execSQL(
                    "ALTER TABLE `fsrs_states` ADD COLUMN `mastery_stage` TEXT NOT NULL DEFAULT 'passive'",
                )
                connection.execSQL(
                    "ALTER TABLE `fsrs_states` ADD COLUMN `stage_streak` INTEGER NOT NULL DEFAULT 0",
                )
                connection.execSQL("ALTER TABLE `review_logs` ADD COLUMN `exercise_type` TEXT")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "ALTER TABLE `cards` ADD COLUMN `card_type` TEXT NOT NULL DEFAULT 'vocab'",
                )
            }
        }

        @Volatile
        private var instance: NuanceDatabase? = null

        fun getInstance(context: Context): NuanceDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder<NuanceDatabase>(
                    context = context.applicationContext,
                    name = "nuance.db",
                )
                    .setDriver(AndroidSQLiteDriver())
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
    }
}
