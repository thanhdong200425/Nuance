package com.nuance.app.data.local

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver

@Database(
    entities = [
        CardEntity::class,
        FsrsStateEntity::class,
        ReviewLogEntity::class,
        LookupHistoryEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class NuanceDatabase : RoomDatabase() {
    abstract fun nuanceDao(): NuanceDao

    companion object {
        @Volatile
        private var instance: NuanceDatabase? = null

        fun getInstance(context: Context): NuanceDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder<NuanceDatabase>(
                    context = context.applicationContext,
                    name = "nuance.db",
                )
                    .setDriver(AndroidSQLiteDriver())
                    .build()
                    .also { instance = it }
            }
    }
}
