package com.example.data.academic

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Versioned SQLite migrations for MediaDatabase.
 * Preserves existing `media_resources` and `media_progress` rows safely.
 */
object MediaDatabaseMigrations {

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `media_resources` ADD COLUMN `unitId` INTEGER")
            db.execSQL("ALTER TABLE `media_resources` ADD COLUMN `topicId` INTEGER")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_resources_unitId` ON `media_resources` (`unitId`)")
        }
    }
}
