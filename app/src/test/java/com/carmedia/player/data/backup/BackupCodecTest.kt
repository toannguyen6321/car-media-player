package com.carmedia.player.data.backup

import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.settings.AppSettings
import com.carmedia.player.data.settings.FontSize
import com.carmedia.player.data.settings.ThemeMode
import com.carmedia.player.data.settings.VideoScale
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

/** P06-02 / T21: round trip and every way a file must be rejected before anything is written. */
class BackupCodecTest {

    private val sample = Backup(
        createdAt = 1_700_000_000_000,
        appVersion = "0.6.0",
        media = listOf(
            BackupMedia("uuid:1234-ABCD", "Music/Bài hát.mp3", MediaType.AUDIO, "Bài hát"),
            BackupMedia("primary", "Movies/clip.mp4", MediaType.VIDEO, null),
        ),
        favorites = listOf(BackupFavorite(0, 10)),
        playlists = listOf(BackupPlaylist("Đi đường", 1, 2, listOf(0, 1, 0))),
        history = listOf(BackupHistory(1, 5, 30_000)),
        bookmarks = listOf(BackupBookmark(1, 42_000, 6)),
        excluded = listOf(BackupExcluded("primary", "Ringtones")),
        settings = SettingsBackup.toMap(AppSettings(theme = ThemeMode.LIGHT, fontSize = FontSize.LARGE)),
        language = "vi",
    )

    @Test fun roundTrip() {
        val decoded = BackupCodec.decode(BackupCodec.encode(sample))
        assertEquals(sample, decoded)
    }

    @Test fun nullTitleStaysNull() {
        assertNull(BackupCodec.decode(BackupCodec.encode(sample)).media[1].title)
    }

    @Test fun notJsonIsNotABackup() = expect(BackupFormatException.Reason.NOT_A_BACKUP) { BackupCodec.decode("hello") }

    @Test fun otherJsonIsNotABackup() = expect(BackupFormatException.Reason.NOT_A_BACKUP) { BackupCodec.decode("""{"a":1}""") }

    @Test fun newerVersionIsRejected() = expect(BackupFormatException.Reason.NEWER_VERSION) {
        BackupCodec.decode(edit { put("version", BackupCodec.VERSION + 1) })
    }

    @Test fun indexOutOfRangeIsCorrupt() = expect(BackupFormatException.Reason.CORRUPT) {
        BackupCodec.decode(edit { getJSONArray("favorites").getJSONObject(0).put("media", 7) })
    }

    @Test fun playlistIndexOutOfRangeIsCorrupt() = expect(BackupFormatException.Reason.CORRUPT) {
        BackupCodec.decode(edit { getJSONArray("playlists").getJSONObject(0).getJSONArray("items").put(-1) })
    }

    @Test fun pathEscapingTheVolumeIsCorrupt() = expect(BackupFormatException.Reason.CORRUPT) {
        BackupCodec.decode(edit { getJSONArray("media").getJSONObject(0).put("path", "Music/../../etc/x.mp3") })
    }

    @Test fun unknownMediaTypeIsCorrupt() = expect(BackupFormatException.Reason.CORRUPT) {
        BackupCodec.decode(edit { getJSONArray("media").getJSONObject(0).put("type", "IMAGE") })
    }

    @Test fun missingMediaArrayIsCorrupt() = expect(BackupFormatException.Reason.CORRUPT) {
        BackupCodec.decode(edit { remove("media") })
    }

    @Test fun unsupportedLanguageFallsBackToSystem() {
        assertEquals("", BackupCodec.decode(edit { put("language", "fr") }).language)
    }

    @Test fun pathsAreNormalized() {
        val b = BackupCodec.decode(edit { getJSONArray("media").getJSONObject(0).put("path", "/Music//a.mp3/") })
        assertEquals("Music/a.mp3", b.media[0].path)
    }

    @Test fun settingsRoundTripAndBadValuesFallBack() {
        val s = AppSettings(theme = ThemeMode.AUTO, videoScale = VideoScale.ZOOM, screenSaverMinutes = 5, brightness = 40, autoBoot = true)
        assertEquals(s, SettingsBackup.fromMap(SettingsBackup.toMap(s)))
        val bad = SettingsBackup.fromMap(mapOf("theme" to "PURPLE", "brightness" to "500", "autoBoot" to "yes", "restReminderHours" to "x"))
        assertEquals(AppSettings(), bad)
    }

    private fun edit(change: JSONObject.() -> Unit): String = JSONObject(BackupCodec.encode(sample)).apply(change).toString()

    private fun expect(reason: BackupFormatException.Reason, block: () -> Unit) {
        try {
            block()
            fail("Expected $reason")
        } catch (e: BackupFormatException) {
            assertEquals(reason, e.reason)
        }
    }
}
