package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.KNOWN_SOCIAL_CATALOG
import com.example.data.model.StrictnessTier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        StudySubject::class,
        BlockedAppEntity::class,
        StudySessionEntity::class,
        StudyScheduleEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ChronoDatabase : RoomDatabase() {
    abstract fun chronoDao(): ChronoDao

    companion object {
        @Volatile
        private var instance: ChronoDatabase? = null

        fun getInstance(context: Context): ChronoDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChronoDatabase::class.java,
                    "chronolock.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { db ->
                        instance = db
                    }
            }
        }

        suspend fun seedDefaultsIfEmpty(dao: ChronoDao) {
            // Always ensure curated social media catalog rows exist (IGNORE preserves user toggles)
            dao.insertAppsIgnore(
                KNOWN_SOCIAL_CATALOG.map { app ->
                    BlockedAppEntity(
                        packageName = app.packageName,
                        displayName = app.displayName,
                        categoryName = app.category.name,
                        isBlocked = app.defaultBlocked,
                        isInstalled = false,
                    )
                }
            )
        }

        fun prewarm(context: Context) {
            val db = getInstance(context)
            CoroutineScope(Dispatchers.IO).launch {
                seedDefaultsIfEmpty(db.chronoDao())
            }
        }
    }
}
