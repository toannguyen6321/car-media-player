package com.carmedia.player.playback.engine

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Can the restored item be opened right now? (AR-08: USB may mount after the app starts.) */
@Singleton
class SourceAvailability @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun isReadable(uri: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val u = Uri.parse(uri)
            when (u.scheme) {
                "file", null -> File(requireNotNull(u.path)).canRead()
                else -> context.contentResolver.openFileDescriptor(u, "r")?.use { true } ?: false
            }
        }.getOrDefault(false)
    }
}
