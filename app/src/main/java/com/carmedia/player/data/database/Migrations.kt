package com.carmedia.player.data.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Every schema change needs a Migration here plus a test in MigrationTest (docs/04: no
 * destructive migrations).
 */
object Migrations {

    /**
     * v1 -> v2 (Phase 02): media_items.folder_path + metadata_state, storage_devices.last_scan_at.
     * folder_path is backfilled from relative_path. Rows from the Phase 01 temporary MediaStore
     * import are kept (queue/favorites may point at them) but their storage is marked unavailable,
     * so the real scanner's rows are the ones the library shows.
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `media_items` ADD COLUMN `folder_path` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `media_items` ADD COLUMN `metadata_state` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `storage_devices` ADD COLUMN `last_scan_at` INTEGER")
            // Parent directory: strip the last "/name" segment (rtrim removes the trailing non-'/' chars).
            db.execSQL(
                "UPDATE `media_items` SET `folder_path` = " +
                    "rtrim(rtrim(`relative_path`, replace(`relative_path`, '/', '')), '/')",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_items_storage_id_folder_path` ON `media_items` (`storage_id`, `folder_path`)")
            db.execSQL("UPDATE `storage_devices` SET `available` = 0 WHERE `stable_key` = 'mediastore:external'")
        }
    }

    val ALL = arrayOf(MIGRATION_1_2)
}
