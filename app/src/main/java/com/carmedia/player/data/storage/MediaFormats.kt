package com.carmedia.player.data.storage

import com.carmedia.player.core.model.MediaType
import java.util.Locale

/**
 * Extensions the scanner indexes. The required test set (MP3, MP4, M4A, FLAC, WAV, OGG) always
 * plays; the rest depends on device codecs (docs/01) and unplayable files are skipped (PB-12).
 */
object MediaFormats {
    private val audio = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "oga", "opus", "wma", "amr", "mka", "3ga")
    private val video = setOf("mp4", "m4v", "mkv", "webm", "mov", "3gp", "ts", "m2ts", "mts", "avi", "wmv", "flv", "mpg", "mpeg", "vob")

    fun extension(fileName: String): String = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)

    fun typeOf(fileName: String): MediaType? = when (extension(fileName)) {
        in audio -> MediaType.AUDIO
        in video -> MediaType.VIDEO
        else -> null
    }

    /** Names the user filters by in the library ("MP3", "MP4"…), most common first. */
    val commonExtensions = listOf("mp3", "mp4", "m4a", "flac", "wav", "ogg", "mkv", "webm", "mov", "avi")
}
