package com.carmedia.player.data.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** docs/04: no destructive migrations; each version step is tested on real SQLite. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val dbName = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrate1To2KeepsRowsAndBackfillsFolder() {
        helper.createDatabase(dbName, 1).apply {
            execSQL("INSERT INTO storage_devices (id, stable_key, volume_uuid, label, mount_path, available, last_seen) VALUES (1, 'uuid:AB', 'AB', 'USB', '/storage/AB', 1, 0)")
            execSQL("INSERT INTO storage_devices (id, stable_key, volume_uuid, label, mount_path, available, last_seen) VALUES (2, 'mediastore:external', NULL, 'MediaStore', NULL, 1, 0)")
            for ((id, path) in listOf(1 to "Music/Rock/a.mp3", 2 to "b.mp3", 3 to "Video/clip.final.mp4")) {
                execSQL(
                    "INSERT INTO media_items (id, storage_id, relative_path, content_uri, file_name, media_type, extension, file_size, modified_at, rotation_degrees, is_available, search_text, scan_generation, created_at, updated_at) " +
                        "VALUES ($id, 1, '$path', 'file:///x', 'n', 'AUDIO', 'mp3', 1, 0, 0, 1, '', 0, 0, 0)",
                )
            }
            execSQL("INSERT INTO favorites (media_id, added_at) VALUES (1, 5)")
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 2, true, *Migrations.ALL)
        db.query("SELECT id, folder_path, metadata_state FROM media_items ORDER BY id").use { c ->
            val rows = generateSequence { if (c.moveToNext()) Triple(c.getLong(0), c.getString(1), c.getInt(2)) else null }.toList()
            assertEquals(listOf(Triple(1L, "Music/Rock", 0), Triple(2L, "", 0), Triple(3L, "Video", 0)), rows)
        }
        db.query("SELECT COUNT(*) FROM favorites").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        db.query("SELECT available FROM storage_devices WHERE stable_key = 'mediastore:external'").use { c ->
            c.moveToFirst(); assertEquals(0, c.getInt(0))
        }
        db.close()

        // The app's Room config opens the migrated file without complaints.
        Room.databaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java, dbName)
            .addMigrations(*Migrations.ALL)
            .build()
            .apply { openHelper.writableDatabase; close() }
    }
}
