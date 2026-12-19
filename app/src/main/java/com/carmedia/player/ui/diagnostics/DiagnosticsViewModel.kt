package com.carmedia.player.ui.diagnostics

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carmedia.player.BuildConfig
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.data.storage.VolumeMonitor
import com.carmedia.player.diagnostics.CodecInventory
import com.carmedia.player.diagnostics.DeviceInfo
import com.carmedia.player.diagnostics.DeviceInfoCollector
import com.carmedia.player.diagnostics.DiagnosticEvents
import com.carmedia.player.diagnostics.DiagnosticsSnapshot
import com.carmedia.player.diagnostics.FormatSupport
import com.carmedia.player.diagnostics.PlaybackTestItem
import com.carmedia.player.diagnostics.PlaybackTester
import com.carmedia.player.diagnostics.ReportBuilder
import com.carmedia.player.diagnostics.SafTest
import com.carmedia.player.diagnostics.StoragePermissions
import com.carmedia.player.diagnostics.StorageProbe
import com.carmedia.player.diagnostics.TestStatus
import com.carmedia.player.diagnostics.VideoFormatSupport
import com.carmedia.player.diagnostics.VideoSupport
import com.carmedia.player.diagnostics.VolumeTest
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class DiagnosticsUiState(
    val device: DeviceInfo? = null,
    val permissions: Map<String, Boolean> = emptyMap(),
    val volumeTests: List<VolumeTest> = emptyList(),
    val testingVolumes: Boolean = false,
    val safTests: List<SafTest> = emptyList(),
    val pickerAvailable: Boolean? = null,
    val formats: List<FormatSupport> = emptyList(),
    val videoSupport: List<VideoFormatSupport> = emptyList(),
    val decoderCount: Int = 0,
    val playbackItems: List<PlaybackTestItem> = emptyList(),
    val playbackRunning: Boolean = false,
    /** Path of the last exported report, or an error message. */
    val exportResult: Result<String>? = null,
    val lastReport: String? = null,
)

@HiltViewModel
class DiagnosticsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val volumeMonitor: VolumeMonitor,
) : ViewModel() {

    private val _state = MutableStateFlow(DiagnosticsUiState())
    val state: StateFlow<DiagnosticsUiState> = _state.asStateFlow()

    val volumes = volumeMonitor.volumes
    val mountEvents = volumeMonitor.events
    val keyEvents = DiagnosticEvents.keys
    val powerEvents = DiagnosticEvents.power

    val tester = PlaybackTester(context)
    private var playbackJob: Job? = null

    init {
        refreshPermissions()
        viewModelScope.launch {
            val device = withContext(Dispatchers.Default) { DeviceInfoCollector.collect(context) }
            val decoders = withContext(Dispatchers.Default) { CodecInventory.allDecoders() }
            val video = withContext(Dispatchers.Default) { VideoSupport.collect() }
            _state.update {
                it.copy(device = device, formats = CodecInventory.keyFormats(decoders), videoSupport = video, decoderCount = decoders.size)
            }
            AppLog.i(TAG, "Device: $device")
        }
        testVolumes()
    }

    fun refreshPermissions() {
        _state.update { it.copy(permissions = StoragePermissions.granted(context)) }
        volumeMonitor.refresh()
    }

    fun testVolumes() {
        viewModelScope.launch {
            _state.update { it.copy(testingVolumes = true, permissions = StoragePermissions.granted(context)) }
            volumeMonitor.refresh()
            val results = withContext(Dispatchers.IO) {
                volumeMonitor.volumes.value.map { StorageProbe.testVolume(context, it) }
            }
            _state.update { it.copy(volumeTests = results, testingVolumes = false) }
        }
    }

    fun onPickerResult(available: Boolean) {
        _state.update { it.copy(pickerAvailable = available) }
        if (!available) AppLog.w(TAG, "No document picker (DocumentsUI) on this device")
    }

    fun testTree(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { StorageProbe.testTree(context, uri) }
            _state.update { it.copy(safTests = it.safTests + result, pickerAvailable = true) }
        }
    }

    fun addPickedFiles(uris: List<Uri>) {
        val items = uris.map { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            PlaybackTestItem(uri.toString(), displayName(uri))
        }
        _state.update { it.copy(playbackItems = it.playbackItems + items, pickerAvailable = true) }
    }

    /** File-API fallback for head units without DocumentsUI. */
    fun autoFindSamples() {
        viewModelScope.launch {
            val files = withContext(Dispatchers.IO) { StorageProbe.findSampleFiles(volumeMonitor.volumes.value) }
            val items = files.map { PlaybackTestItem(Uri.fromFile(it).toString(), it.name) }
            AppLog.i(TAG, "Auto-found ${files.size} sample files: ${files.joinToString { it.absolutePath }}")
            _state.update { s -> s.copy(playbackItems = s.playbackItems + items.filter { n -> s.playbackItems.none { it.uri == n.uri } }) }
        }
    }

    fun clearPlaybackItems() {
        stopPlaybackTests()
        _state.update { it.copy(playbackItems = emptyList()) }
    }

    fun runPlaybackTests(only: String? = null) {
        if (playbackJob?.isActive == true) return
        playbackJob = viewModelScope.launch {
            _state.update { it.copy(playbackRunning = true) }
            try {
                for (item in _state.value.playbackItems.filter { only == null || it.uri == only }) {
                    setItem(item.uri) { it.copy(status = TestStatus.RUNNING, detail = "") }
                    val r = tester.test(Uri.parse(item.uri))
                    setItem(item.uri) { it.copy(status = if (r.pass) TestStatus.PASS else TestStatus.FAIL, detail = r.detail) }
                    AppLog.i(TAG, "Playback ${item.name}: ${if (r.pass) "PASS" else "FAIL"} ${r.detail}")
                }
            } finally {
                _state.update { s ->
                    s.copy(
                        playbackRunning = false,
                        playbackItems = s.playbackItems.map { if (it.status == TestStatus.RUNNING) it.copy(status = TestStatus.PENDING) else it },
                    )
                }
            }
        }
    }

    fun stopPlaybackTests() {
        playbackJob?.cancel()
    }

    /** Saves the report to app external storage (reachable over USB/ADB) and returns the text. */
    fun exportReport() {
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val text = buildReport()
                    val dir = context.getExternalFilesDir("diagnostics") ?: File(context.filesDir, "diagnostics")
                    dir.mkdirs()
                    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                    val file = File(dir, "device-report-$stamp.md")
                    file.writeText(text)
                    _state.update { it.copy(lastReport = text) }
                    file.absolutePath
                }
            }
            result.onFailure { AppLog.e(TAG, "Export failed", it) }
            _state.update { it.copy(exportResult = result) }
        }
    }

    /** Writes the last report to a user-chosen document (e.g. on the USB stick). */
    fun saveCopy(target: Uri) {
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val text = _state.value.lastReport ?: buildReport()
                    context.contentResolver.openOutputStream(target)?.use { it.write(text.toByteArray()) }
                        ?: error("cannot open $target")
                    target.toString()
                }
            }
            _state.update { it.copy(exportResult = result) }
        }
    }

    fun consumeExportResult() = _state.update { it.copy(exportResult = null) }

    private fun buildReport(): String {
        val s = _state.value
        return ReportBuilder.build(
            DiagnosticsSnapshot(
                generatedAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date()),
                appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                device = s.device,
                permissions = s.permissions,
                volumeTests = s.volumeTests,
                safTests = s.safTests,
                mountEvents = mountEvents.value,
                formats = s.formats,
                videoSupport = s.videoSupport,
                playbackTests = s.playbackItems,
                pickerAvailable = s.pickerAvailable,
                keyEvents = keyEvents.value,
                powerEvents = powerEvents.value,
                logTail = AppLog.readTail(),
            ),
        )
    }

    private fun setItem(uri: String, transform: (PlaybackTestItem) -> PlaybackTestItem) =
        _state.update { s -> s.copy(playbackItems = s.playbackItems.map { if (it.uri == uri) transform(it) else it }) }

    private fun displayName(uri: Uri): String =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment ?: uri.toString()

    override fun onCleared() {
        tester.release()
    }

    private companion object {
        const val TAG = "Diagnostics"
    }
}
