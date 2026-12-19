package com.carmedia.player.ui.settings

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.carmedia.player.BuildConfig
import com.carmedia.player.R
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.data.backup.Backup
import com.carmedia.player.data.backup.BackupFormatException
import com.carmedia.player.data.backup.BackupManager
import com.carmedia.player.data.backup.RestoreResult
import com.carmedia.player.data.settings.AppSettings
import com.carmedia.player.data.settings.SettingsRepository
import com.carmedia.player.diagnostics.VideoFormatSupport
import com.carmedia.player.diagnostics.VideoSupport
import com.carmedia.player.ui.components.CarButton
import com.carmedia.player.ui.components.ConfirmDialog
import com.carmedia.player.ui.components.FilterDropdown
import com.carmedia.player.ui.components.KeyValueRow
import com.carmedia.player.ui.diagnostics.VideoSupportSection
import com.carmedia.player.ui.theme.CarColors
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

// ---------------- Thumbnail cache (Settings › Lưu trữ) ----------------

@HiltViewModel
class CacheSettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repo: SettingsRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    private val _used = MutableStateFlow(0L)
    val used: StateFlow<Long> = _used.asStateFlow()

    @OptIn(ExperimentalCoilApi::class)
    fun refresh() = viewModelScope.launch(Dispatchers.IO) { _used.value = context.imageLoader.diskCache?.size ?: 0L }

    fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repo.update(transform) }
    }

    @OptIn(ExperimentalCoilApi::class)
    fun clear() = viewModelScope.launch(Dispatchers.IO) {
        context.imageLoader.memoryCache?.clear()
        context.imageLoader.diskCache?.clear()
        _used.value = context.imageLoader.diskCache?.size ?: 0L
    }
}

private val CACHE_MB = listOf(128, 256, 512, 1024)

/** docs/02: auto scan + thumbnail cache (256MB default). */
@Composable
fun LibraryCacheSection(vm: CacheSettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val used by vm.used.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.refresh() }
    Column {
        ToggleRow(Icons.Outlined.Refresh, stringResource(R.string.set_auto_scan), stringResource(R.string.set_auto_scan_desc), s.autoScan) { v ->
            vm.update { it.copy(autoScan = v) }
        }
        Divider()
        SettingRow(
            Icons.Outlined.Image,
            stringResource(R.string.set_cache),
            stringResource(R.string.set_cache_desc, Formatter.formatShortFileSize(context, used)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterDropdown("${s.thumbnailCacheMb} MB", false, CACHE_MB.map { mb -> "$mb MB" to { vm.update { it.copy(thumbnailCacheMb = mb) } } })
                Spacer(Modifier.width(10.dp))
                CarButton(stringResource(R.string.set_cache_clear), { vm.clear() }, icon = Icons.Outlined.CleaningServices)
            }
        }
    }
}

// ---------------- Backup / restore (P06-02, T21) ----------------

sealed interface BackupUi {
    data object Idle : BackupUi
    data object Working : BackupUi
    data class Exported(val favorites: Int, val playlists: Int, val history: Int) : BackupUi
    data class Confirm(val backup: Backup) : BackupUi
    data class Restored(val result: RestoreResult) : BackupUi
    data class Failed(val message: Int, val detail: String?) : BackupUi
}

@HiltViewModel
class BackupViewModel @Inject constructor(private val manager: BackupManager) : ViewModel() {
    private val _ui = MutableStateFlow<BackupUi>(BackupUi.Idle)
    val ui: StateFlow<BackupUi> = _ui.asStateFlow()

    fun export(uri: Uri) = run(R.string.backup_export_failed) {
        val b = manager.export(uri, AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-'))
        BackupUi.Exported(b.favorites.size, b.playlists.size, b.history.size)
    }

    fun open(uri: Uri) = run(R.string.backup_read_failed) { BackupUi.Confirm(manager.read(uri)) }

    fun restore(backup: Backup) = run(R.string.backup_restore_failed) {
        val result = manager.restore(backup)
        withContext(Dispatchers.Main) {
            AppCompatDelegate.setApplicationLocales(
                if (backup.language.isEmpty()) androidx.core.os.LocaleListCompat.getEmptyLocaleList()
                else androidx.core.os.LocaleListCompat.forLanguageTags(backup.language),
            )
        }
        BackupUi.Restored(result)
    }

    fun dismiss() { _ui.value = BackupUi.Idle }

    private fun run(failure: Int, block: suspend () -> BackupUi) {
        if (_ui.value == BackupUi.Working) return
        _ui.value = BackupUi.Working
        viewModelScope.launch {
            _ui.value = try {
                block()
            } catch (e: BackupFormatException) {
                AppLog.w(TAG, "Backup rejected: ${e.message}")
                BackupUi.Failed(
                    when (e.reason) {
                        BackupFormatException.Reason.NOT_A_BACKUP -> R.string.backup_not_a_backup
                        BackupFormatException.Reason.NEWER_VERSION -> R.string.backup_newer
                        BackupFormatException.Reason.CORRUPT -> R.string.backup_corrupt
                    },
                    e.message,
                )
            } catch (e: Exception) {
                AppLog.e(TAG, "Backup operation failed", e)
                BackupUi.Failed(failure, e.message)
            }
        }
    }

    private companion object { const val TAG = "Backup" }
}

@Composable
fun BackupPane(vm: BackupViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::export) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::open) }
    val fileName = remember { "carmedia-backup-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT).format(Date()) + ".json" }
    // Buttons stay enabled: BackupViewModel ignores taps while busy, and the progress bar shows it.

    PaneColumn(R.string.settings_backup) {
        SettingRow(Icons.Outlined.Backup, stringResource(R.string.backup_export), stringResource(R.string.backup_export_desc)) {
            CarButton(stringResource(R.string.backup_export_action), { exportLauncher.launch(fileName) }, primary = true)
        }
        Divider()
        SettingRow(Icons.Outlined.Restore, stringResource(R.string.backup_import), stringResource(R.string.backup_import_desc)) {
            CarButton(stringResource(R.string.backup_import_action), { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) })
        }
        Divider()
        Text(stringResource(R.string.backup_scope_note), style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary)
        Spacer(Modifier.height(8.dp))
        when (val u = ui) {
            BackupUi.Working -> LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp), color = CarColors.Active, trackColor = CarColors.Border)
            is BackupUi.Exported -> Status(stringResource(R.string.backup_exported, u.favorites, u.playlists, u.history), CarColors.Success)
            is BackupUi.Restored -> {
                Status(stringResource(R.string.backup_restored, u.result.favorites, u.result.playlists, u.result.history), CarColors.Success)
                if (u.result.pendingMedia > 0) {
                    Status(pluralStringResource(R.plurals.backup_pending, u.result.pendingMedia, u.result.pendingMedia), CarColors.TextSecondary)
                }
            }
            is BackupUi.Failed -> Status(stringResource(u.message), CarColors.Warning)
            else -> Unit
        }
    }

    (ui as? BackupUi.Confirm)?.let { c ->
        val b = c.backup
        val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(b.createdAt))
        ConfirmDialog(
            title = stringResource(R.string.backup_confirm_title),
            text = stringResource(R.string.backup_confirm_text, date, b.appVersion, b.favorites.size, b.playlists.size, b.history.size),
            confirm = stringResource(R.string.backup_import_action),
            onConfirm = { vm.restore(b) },
            onDismiss = vm::dismiss,
            destructive = true,
        )
    }
}

@Composable
private fun Status(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
}

// ---------------- Diagnostics + About ----------------

@Composable
fun DiagnosticsPane(onOpenDiagnostics: () -> Unit) {
    PaneColumn(R.string.nav_diagnostics) {
        SettingRow(Icons.Outlined.MonitorHeart, stringResource(R.string.nav_diagnostics), stringResource(R.string.settings_diagnostics_desc)) {
            CarButton(stringResource(R.string.action_open), onOpenDiagnostics, primary = true)
        }
        Divider()
        Text(stringResource(R.string.settings_diagnostics_note), style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary)
    }
}

/** A3: offline app — no update check, no online policy pages; device facts + licences only. */
@Composable
fun AboutPane() {
    val context = LocalContext.current
    val storage = remember {
        runCatching {
            val st = StatFs(Environment.getDataDirectory().path)
            st.totalBytes to (st.totalBytes - st.availableBytes)
        }.getOrNull()
    }
    val video by produceState(emptyList<VideoFormatSupport>()) {
        value = withContext(Dispatchers.Default) { VideoSupport.collect() }
    }
    PaneColumn(R.string.settings_about) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(Icons.Outlined.Info, null, tint = CarColors.Primary, modifier = Modifier.size(48.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, color = CarColors.Text)
                Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE), style = MaterialTheme.typography.bodyMedium, color = CarColors.TextSecondary)
            }
        }
        Divider()
        KeyValueRow(stringResource(R.string.about_device), "${Build.MANUFACTURER} ${Build.MODEL}")
        KeyValueRow(stringResource(R.string.about_android), "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        KeyValueRow(stringResource(R.string.about_build), Build.DISPLAY)
        storage?.let { (total, used) ->
            KeyValueRow(
                stringResource(R.string.about_storage),
                stringResource(R.string.about_storage_value, Formatter.formatShortFileSize(context, used), Formatter.formatShortFileSize(context, total)),
            )
            LinearProgressIndicator(
                progress = { if (total > 0) used.toFloat() / total else 0f },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = CarColors.Primary,
                trackColor = CarColors.Border,
            )
        }
        Divider()
        if (video.isNotEmpty()) {
            VideoSupportSection(video)
            Divider()
        }
        Text(stringResource(R.string.about_offline), style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary)
        Text(stringResource(R.string.about_licenses), style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary)
    }
}
