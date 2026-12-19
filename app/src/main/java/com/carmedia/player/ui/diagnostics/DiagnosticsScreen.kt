package com.carmedia.player.ui.diagnostics

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.ManageSearch
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.carmedia.player.R
import com.carmedia.player.diagnostics.DecoderInfo
import com.carmedia.player.diagnostics.StoragePermissions
import com.carmedia.player.diagnostics.TestStatus
import com.carmedia.player.ui.components.CarButton
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.components.CarPanel
import com.carmedia.player.ui.components.ChipButton
import com.carmedia.player.ui.components.KeyValueRow
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

private enum class DiagTab(@StringRes val title: Int) {
    DEVICE(R.string.diag_tab_device),
    STORAGE(R.string.diag_tab_storage),
    CODECS(R.string.diag_tab_codecs),
    PLAYBACK(R.string.diag_tab_playback),
    KEYS(R.string.diag_tab_keys),
}

@Composable
fun DiagnosticsScreen(onBack: () -> Unit, vm: DiagnosticsViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(DiagTab.DEVICE) }

    // Permission may have been granted in system Settings while we were away.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshPermissions() }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.refreshPermissions()
        vm.testVolumes()
    }
    val treeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let(vm::testTree)
    }
    val filesLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.addPickedFiles(uris)
    }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        uri?.let(vm::saveCopy)
    }
    // Some head units ship without DocumentsUI; that is itself a finding for the report.
    fun launchPicker(block: () -> Unit) = try {
        block()
    } catch (e: ActivityNotFoundException) {
        vm.onPickerResult(false)
    }

    CarPanel(Modifier.fillMaxSize(), padding = androidx.compose.foundation.layout.PaddingValues(Dimens.Gutter)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CarIconButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), onBack)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.diag_title), style = MaterialTheme.typography.headlineMedium, color = CarColors.Text)
            Spacer(Modifier.weight(1f))
            CarButton(stringResource(R.string.diag_export), vm::exportReport, icon = Icons.Outlined.Description, primary = true)
            Spacer(Modifier.width(12.dp))
            CarButton(
                stringResource(R.string.diag_save_copy),
                { launchPicker { saveLauncher.launch("device-report.md") } },
                icon = Icons.Outlined.Save,
            )
        }
        state.exportResult?.let { r ->
            Text(
                r.fold(
                    { stringResource(R.string.diag_export_done, it) },
                    { stringResource(R.string.diag_export_failed, it.message ?: it.javaClass.simpleName) },
                ),
                color = if (r.isSuccess) CarColors.Success else CarColors.Error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DiagTab.entries.forEach { t -> ChipButton(stringResource(t.title), t == tab, { tab = t }) }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxSize()) {
            when (tab) {
                DiagTab.DEVICE -> DeviceTab(state)
                DiagTab.STORAGE -> StorageTab(
                    vm = vm,
                    state = state,
                    onRequestPermission = { permissionLauncher.launch(StoragePermissions.required) },
                    onPickTree = { launchPicker { treeLauncher.launch(null) } },
                )
                DiagTab.CODECS -> CodecsTab(state)
                DiagTab.PLAYBACK -> PlaybackTab(
                    vm = vm,
                    state = state,
                    onPickFiles = { launchPicker { filesLauncher.launch(arrayOf("audio/*", "video/*")) } },
                )
                DiagTab.KEYS -> KeysTab(vm)
            }
        }
    }
}

@Composable
private fun DeviceTab(state: DiagnosticsUiState) {
    val d = state.device ?: return
    LazyColumn {
        item { VideoSupportSection(state.videoSupport, Modifier.padding(bottom = 16.dp)) }
        item {
            KeyValueRow(stringResource(R.string.diag_device_model), "${d.manufacturer} ${d.model} (${d.device})")
            KeyValueRow(stringResource(R.string.diag_android), "${d.androidRelease} · API ${d.sdkInt} · ${d.securityPatch}")
            KeyValueRow(stringResource(R.string.diag_build), d.firmware)
            KeyValueRow(stringResource(R.string.diag_abi), d.abis.joinToString())
            KeyValueRow(stringResource(R.string.diag_ram), "${d.totalRamMb} MB · free ${d.availRamMb} MB · lowRam=${d.lowRamDevice}")
            KeyValueRow(stringResource(R.string.diag_app_heap), "${d.heapLimitMb} MB / large ${d.largeHeapLimitMb} MB")
            KeyValueRow(stringResource(R.string.diag_display), "${d.displayPx} px · ${d.densityDpi} dpi · ${d.displayDp} · ${"%.0f".format(d.refreshRate)} Hz")
            KeyValueRow("Board / HW", "${d.board} / ${d.hardware}")
            KeyValueRow("Fingerprint", d.fingerprint)
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StorageTab(
    vm: DiagnosticsViewModel,
    state: DiagnosticsUiState,
    onRequestPermission: () -> Unit,
    onPickTree: () -> Unit,
) {
    val mountEvents by vm.mountEvents.collectAsStateWithLifecycle()
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            SectionTitle(stringResource(R.string.diag_perm_title))
            state.permissions.forEach { (p, ok) ->
                KeyValueRow(
                    p.substringAfterLast('.'),
                    stringResource(if (ok) R.string.diag_perm_granted else R.string.diag_perm_denied),
                    valueColor = if (ok) CarColors.Success else CarColors.Error,
                    labelWidth = 400.dp,
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.permissions.values.any { !it }) {
                    CarButton(stringResource(R.string.diag_perm_request), onRequestPermission, primary = true)
                }
                CarButton(stringResource(R.string.diag_test_rw), vm::testVolumes, icon = Icons.Outlined.Refresh, enabled = !state.testingVolumes)
                CarButton(stringResource(R.string.diag_saf_pick), onPickTree, icon = Icons.Outlined.CreateNewFolder)
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = CarColors.Border)
            SectionTitle(stringResource(R.string.diag_volumes))
        }
        items(state.volumeTests) { t ->
            val v = t.volume
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Dimens.CornerSmall)).background(CarColors.SurfaceHigh).padding(16.dp)) {
                Text(
                    "${v.description.ifEmpty { v.id }} · ${if (v.isRemovable) "removable" else "built-in"} · ${v.state}",
                    style = MaterialTheme.typography.titleSmall,
                    color = CarColors.Text,
                )
                Mono("path=${v.path ?: "—"}  uuid=${v.uuid ?: "—"}")
                Mono(
                    "list root=${t.rootListable ?: "—"} (${t.rootEntries ?: 0})  write root=${t.rootWritable ?: "—"}  " +
                        "app dir write=${t.appDirWritable ?: "—"}",
                )
                t.note?.let { Mono(it, CarColors.Warning) }
            }
        }
        item {
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = CarColors.Border)
            SectionTitle(stringResource(R.string.diag_saf_title))
            if (state.pickerAvailable == false) Mono("No document picker (DocumentsUI) on this device", CarColors.Error)
            if (state.safTests.isEmpty()) {
                Text(stringResource(R.string.diag_saf_empty), color = CarColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        items(state.safTests) { s ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Dimens.CornerSmall)).background(CarColors.SurfaceHigh).padding(16.dp)) {
                Mono(s.treeUri)
                Mono("persisted=${s.persisted}  children=${s.childCount ?: "—"}  create=${s.createOk ?: "—"}  delete=${s.deleteOk ?: "—"}")
                if (s.sampleNames.isNotEmpty()) Mono(s.sampleNames.joinToString(", "), CarColors.TextSecondary)
                s.error?.let { Mono(it, CarColors.Error) }
            }
        }
        item {
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = CarColors.Border)
            SectionTitle(stringResource(R.string.diag_mount_events))
        }
        eventLines(mountEvents)
    }
}

@Composable
private fun CodecsTab(state: DiagnosticsUiState) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            SectionTitle(stringResource(R.string.diag_codecs_summary))
            Text(stringResource(R.string.diag_codecs_all, state.decoderCount), color = CarColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
        items(state.formats) { f ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Column(Modifier.width(240.dp)) {
                    Text(f.label, style = MaterialTheme.typography.titleSmall, color = CarColors.Text)
                    Mono(f.mime, CarColors.TextSecondary)
                }
                Column(Modifier.weight(1f)) {
                    if (f.decoders.isEmpty()) {
                        Text(stringResource(R.string.diag_codec_missing), color = CarColors.Error, style = MaterialTheme.typography.bodyMedium)
                    }
                    f.decoders.forEach { Mono(decoderLine(it), if (it.hardware ?: it.hardwareGuess) CarColors.Success else CarColors.Text) }
                }
            }
            HorizontalDivider(color = CarColors.Border)
        }
    }
}

private fun decoderLine(d: DecoderInfo): String {
    val hw = when (d.hardware) {
        true -> "HW"
        false -> "SW"
        null -> if (d.hardwareGuess) "HW?" else "SW?"
    }
    val size = d.maxSize?.let { " max $it" } ?: ""
    val fullHd = d.supports1080p30?.let { if (it) " 1080p30✓" else " 1080p30✗" } ?: ""
    return "${d.name} [$hw]$size$fullHd"
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaybackTab(vm: DiagnosticsViewModel, state: DiagnosticsUiState, onPickFiles: () -> Unit) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.Gutter)) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Text(stringResource(R.string.diag_required_set), color = CarColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CarButton(stringResource(R.string.diag_pick_files), onPickFiles, icon = Icons.Outlined.FileOpen)
                CarButton(stringResource(R.string.diag_autofind), vm::autoFindSamples, icon = Icons.Outlined.ManageSearch)
                if (state.playbackRunning) {
                    CarButton(stringResource(R.string.diag_stop), vm::stopPlaybackTests, icon = Icons.Outlined.Stop)
                } else {
                    CarButton(
                        stringResource(R.string.diag_test_all),
                        { vm.runPlaybackTests() },
                        icon = Icons.Outlined.PlayArrow,
                        primary = true,
                        enabled = state.playbackItems.isNotEmpty(),
                    )
                }
                CarButton(stringResource(R.string.diag_clear), vm::clearPlaybackItems, enabled = state.playbackItems.isNotEmpty())
            }
            if (state.pickerAvailable == false) Mono(stringResource(R.string.diag_no_picker), CarColors.Warning)
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.playbackItems, key = { it.uri }) { item ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(Dimens.CornerSmall)).background(CarColors.SurfaceHigh).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleSmall, color = CarColors.Text)
                            if (item.detail.isNotEmpty()) Mono(item.detail, CarColors.TextSecondary)
                        }
                        Spacer(Modifier.width(12.dp))
                        val (label, color) = when (item.status) {
                            TestStatus.PENDING -> R.string.diag_result_pending to CarColors.TextSecondary
                            TestStatus.RUNNING -> R.string.diag_result_running to CarColors.Warning
                            TestStatus.PASS -> R.string.diag_result_pass to CarColors.Success
                            TestStatus.FAIL -> R.string.diag_result_fail to CarColors.Error
                        }
                        Text(stringResource(label), color = color, style = MaterialTheme.typography.labelLarge)
                        CarIconButton(
                            Icons.Outlined.PlayArrow,
                            stringResource(R.string.cd_play),
                            { vm.runPlaybackTests(only = item.uri) },
                            enabled = !state.playbackRunning,
                        )
                    }
                }
            }
        }
        // Video preview: always Fit with black bars, never stretched (PB-20).
        Box(
            Modifier.weight(1f).aspectRatio(16f / 9f).clip(RoundedCornerShape(Dimens.CornerSmall)).background(Color.Black),
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = vm.tester.player
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        useController = true
                        controllerAutoShow = false
                    }
                },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun KeysTab(vm: DiagnosticsViewModel) {
    val keys by vm.keyEvents.collectAsStateWithLifecycle()
    val power by vm.powerEvents.collectAsStateWithLifecycle()
    Column {
        Text(stringResource(R.string.diag_keys_hint), color = CarColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))
        // P05-01 / T12: simulate another app taking audio focus while something plays.
        val context = androidx.compose.ui.platform.LocalContext.current
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.diag_focus_title), style = MaterialTheme.typography.titleSmall, color = CarColors.Text)
            CarButton(stringResource(R.string.diag_focus_nav), { com.carmedia.player.diagnostics.FocusProbe.run(context, com.carmedia.player.diagnostics.FocusProbe.Kind.NAVIGATION) })
            CarButton(stringResource(R.string.diag_focus_call), { com.carmedia.player.diagnostics.FocusProbe.run(context, com.carmedia.player.diagnostics.FocusProbe.Kind.CALL) })
            CarButton(stringResource(R.string.diag_focus_other), { com.carmedia.player.diagnostics.FocusProbe.run(context, com.carmedia.player.diagnostics.FocusProbe.Kind.OTHER_MEDIA) })
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.Gutter)) {
            LazyColumn(Modifier.weight(1f)) {
                item { SectionTitle(stringResource(R.string.diag_keys_events)) }
                eventLines(keys)
            }
            LazyColumn(Modifier.weight(1f)) {
                item { SectionTitle(stringResource(R.string.diag_power_events)) }
                eventLines(power)
            }
        }
    }
}

private fun LazyListScope.eventLines(lines: List<String>) {
    if (lines.isEmpty()) {
        item { Text(stringResourceSafe(), color = CarColors.TextSecondary) }
    } else {
        items(lines) { Mono(it) }
    }
}

@Composable
private fun stringResourceSafe() = stringResource(R.string.diag_none_yet)

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = CarColors.Text, modifier = Modifier.padding(vertical = 6.dp))
}

@Composable
private fun Mono(text: String, color: Color = CarColors.Text) {
    Text(text, color = color, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
}
