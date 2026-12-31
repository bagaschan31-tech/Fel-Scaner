package com.example.data.local.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object FelScanMigrations {

    /**
     * Migrates a version-1 `history_items` schema (core scan columns only) to version-2
     * by creating `history_folders`, extending `history_items` with Phase 4 columns,
     * and creating all SQL indices without discarding any existing records.
     */
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `history_folders` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `color_argb` INTEGER NOT NULL,
                    `created_at_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL(
                "ALTER TABLE `history_items` ADD COLUMN `detailed_format` TEXT NOT NULL DEFAULT 'QR_CODE'"
            )
            db.execSQL(
                "ALTER TABLE `history_items` ADD COLUMN `source` TEXT NOT NULL DEFAULT 'CAMERA'"
            )
            db.execSQL(
                "ALTER TABLE `history_items` ADD COLUMN `session_id` TEXT"
            )
            db.execSQL(
                "ALTER TABLE `history_items` ADD COLUMN `is_favorite` INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "ALTER TABLE `history_items` ADD COLUMN `folder_id` TEXT"
            )
            db.execSQL(
                "ALTER TABLE `history_items` ADD COLUMN `notes` TEXT NOT NULL DEFAULT ''"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_history_items_created_at_epoch_ms` ON `history_items` (`created_at_epoch_ms`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_history_items_format` ON `history_items` (`format`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_history_items_detailed_format` ON `history_items` (`detailed_format`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_history_items_source` ON `history_items` (`source`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_history_items_is_favorite` ON `history_items` (`is_favorite`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_history_items_folder_id` ON `history_items` (`folder_id`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_history_items_content` ON `history_items` (`content`)"
            )
        }
    }
}
