package com.example.noir.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        MusicStatsEntity::class,
        ListeningEventEntity::class,
        PhotoMetadataEntity::class,
        FaceClusterEntity::class,
        VideoProgressEntity::class,
        BookmarkEntity::class,
        RecycleBinEntity::class,
        VaultItemEntity::class,
        DownloadEntity::class,
        AutomationRuleEntity::class,
        CreativeProjectEntity::class,
        NetworkProfileEntity::class,
        CachedLyricsEntity::class,
        SearchHistoryEntity::class,
        OperationHistoryEntity::class,
        AccessAuditEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NoirDatabase : RoomDatabase() {
    abstract fun noirDao(): NoirDao

    companion object {
        @Volatile
        private var INSTANCE: NoirDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Reserved additive schema migration hook preserving all existing user records
            }
        }

        fun getInstance(context: Context): NoirDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    NoirDatabase::class.java,
                    "noir_media_ecosystem.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
