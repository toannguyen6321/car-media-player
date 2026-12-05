package com.carmedia.player.data.storage

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import androidx.core.content.ContextCompat
import com.carmedia.player.core.util.AppLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class VolumeInfo(
    /** Volume UUID, or "primary" for built-in storage. Seed of storage_devices.stable_key (P02-02). */
    val id: String,
    val description: String,
    val isPrimary: Boolean,
    val isRemovable: Boolean,
    val state: String,
    val path: String?,
    val uuid: String?,
) {
    val isMounted: Boolean
        get() = state == Environment.MEDIA_MOUNTED || state == Environment.MEDIA_MOUNTED_READ_ONLY
    val isReadOnly: Boolean get() = state == Environment.MEDIA_MOUNTED_READ_ONLY
}

/**
 * Lists storage volumes and follows mount/unmount broadcasts.
 * Phase 00 version: enough for the top-bar source chips and the Diagnostics spike. Phase 02
 * (P02-02) adds stable identity, DB reconciliation and foreground re-checks.
 */
@Singleton
class VolumeMonitor @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val storageManager = context.getSystemService(StorageManager::class.java)

    private val _volumes = MutableStateFlow(query())
    val volumes: StateFlow<List<VolumeInfo>> = _volumes.asStateFlow()

    private val _events = MutableStateFlow<List<String>>(emptyList())
    val events: StateFlow<List<String>> = _events.asStateFlow()

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    init {
        val filter = IntentFilter().apply {
            MOUNT_ACTIONS.forEach(::addAction)
            addDataScheme("file")
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val msg = "${intent.action?.substringAfterLast('.')} ${intent.data?.path ?: ""}".trim()
                AppLog.i(TAG, msg)
                _events.update { (listOf("${timeFormat.format(Date())}  $msg") + it).take(100) }
                refresh()
            }
        }
        // Mount broadcasts come from the system; EXPORTED so OEM storage services can reach us too.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    fun refresh() {
        _volumes.value = query()
    }

    private fun query(): List<VolumeInfo> = runCatching {
        storageManager.storageVolumes.map { it.toInfo() }
    }.getOrElse {
        AppLog.e(TAG, "storageVolumes failed", it)
        emptyList()
    }

    private fun StorageVolume.toInfo() = VolumeInfo(
        id = if (isPrimary) "primary" else (uuid ?: "unknown-${hashCode()}"),
        description = getDescription(context) ?: "",
        isPrimary = isPrimary,
        isRemovable = isRemovable,
        state = state,
        path = pathOf(this),
        uuid = uuid,
    )

    private fun pathOf(volume: StorageVolume): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            volume.directory?.absolutePath
        } else {
            // Hidden API, still accessible on API 28/29. Spike data only; P02 may switch to SAF.
            runCatching { StorageVolume::class.java.getMethod("getPath").invoke(volume) as? String }.getOrNull()
        }

    private companion object {
        const val TAG = "Volumes"
        val MOUNT_ACTIONS = listOf(
            Intent.ACTION_MEDIA_MOUNTED,
            Intent.ACTION_MEDIA_UNMOUNTED,
            Intent.ACTION_MEDIA_REMOVED,
            Intent.ACTION_MEDIA_BAD_REMOVAL,
            Intent.ACTION_MEDIA_EJECT,
            Intent.ACTION_MEDIA_CHECKING,
        )
    }
}
