package com.carmedia.player.ui.settings

import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.carmedia.player.R
import com.carmedia.player.data.database.entity.ExcludedDirectoryEntity
import com.carmedia.player.data.database.entity.ScanDirectoryEntity
import com.carmedia.player.data.scanner.MediaScanner
import com.carmedia.player.data.storage.SourceKind
import com.carmedia.player.data.storage.StorageRegistry
import com.carmedia.player.ui.components.CarButton
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.theme.CarColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import javax.inject.Inject

@HiltViewModel
class StorageSettingsViewModel @Inject constructor(
    private val registry: StorageRegistry,
    private val scanner: MediaScanner,
) : ViewModel() {
    val sources = registry.sources
    val folders = registry.scanDirectories
    val excluded = registry.excludedDirectories
    val progress = scanner.progress

    fun rescan() = scanner.requestScan()
    fun cancelScan() = scanner.cancel()
    fun addFolder(uri: Uri) = viewModelScope.launch { registry.addTree(uri); scanner.requestScan() }
    fun removeFolder(dir: ScanDirectoryEntity) = viewModelScope.launch { registry.removeTree(dir) }
    fun addExcluded(uri: Uri) = viewModelScope.launch { registry.addExcluded(uri) }
    fun removeExcluded(dir: ExcludedDirectoryEntity) = viewModelScope.launch { registry.removeExcluded(dir) }
}

/** P02-07: Settings › Storage — sources, rescan with progress, picked folders (SAF), excluded folders. */
@Composable
fun StoragePane(vm: StorageSettingsViewModel = hiltViewModel()) {
    val sources by vm.sources.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val excluded by vm.excluded.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let(vm::addFolder) }
    val pickExcluded = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let(vm::addExcluded) }
    val nf = NumberFormat.getIntegerInstance()
    val labelById = sources.associate { it.id to it.label }

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.settings_storage), style = MaterialTheme.typography.titleLarge, color = CarColors.Text, modifier = Modifier.weight(1f))
            if (progress.running) {
                CarButton(stringResource(R.string.storage_stop_scan), vm::cancelScan, icon = Icons.Outlined.Stop)
            } else {
                CarButton(stringResource(R.string.lib_rescan), vm::rescan, icon = Icons.Outlined.Refresh, primary = true)
            }
        }
        if (progress.running) {
            LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp), color = CarColors.Active, trackColor = CarColors.Border)
            Text(
                stringResource(R.string.lib_scanning, progress.storage ?: "", nf.format(progress.filesFound)),
                style = MaterialTheme.typography.bodySmall,
                color = CarColors.TextSecondary,
            )
        } else if (progress.failedStorages.isNotEmpty()) {
            Text(
                stringResource(R.string.storage_scan_failed, progress.failedStorages.joinToString()),
                style = MaterialTheme.typography.bodySmall,
                color = CarColors.Warning,
            )
        }

        SectionTitle(stringResource(R.string.storage_sources))
        if (sources.isEmpty()) Hint(stringResource(R.string.sources_none))
        sources.forEach { s ->
            Line(
                icon = when (s.kind) {
                    SourceKind.INTERNAL -> Icons.Outlined.PhoneAndroid
                    SourceKind.REMOVABLE -> Icons.Outlined.Usb
                    SourceKind.FOLDER -> Icons.Outlined.Folder
                },
                title = s.label,
                subtitle = listOf(
                    stringResource(if (s.available) R.string.storage_connected else R.string.storage_disconnected),
                    pluralStringResource(R.plurals.lib_items, s.mediaCount, nf.format(s.mediaCount)),
                    s.lastScanAt?.let {
                        stringResource(R.string.storage_last_scan, DateUtils.getRelativeTimeSpanString(it).toString())
                    },
                ).filterNotNull().joinToString(" • "),
                dim = !s.available,
            )
        }

        HorizontalDivider(Modifier.padding(vertical = 6.dp), color = CarColors.Border)
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(stringResource(R.string.storage_folders), Modifier.weight(1f))
            CarButton(stringResource(R.string.storage_add_folder), { pickFolder.launch(null) }, icon = Icons.Outlined.CreateNewFolder)
        }
        Hint(stringResource(R.string.storage_folders_hint))
        folders.forEach { d ->
            Line(
                Icons.Outlined.Folder,
                title = d.relativePath.ifEmpty { "/" },
                subtitle = labelById[d.storageId] ?: "",
                onRemove = { vm.removeFolder(d) },
            )
        }

        HorizontalDivider(Modifier.padding(vertical = 6.dp), color = CarColors.Border)
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(stringResource(R.string.storage_excluded), Modifier.weight(1f))
            CarButton(stringResource(R.string.storage_add_excluded), { pickExcluded.launch(null) }, icon = Icons.Outlined.Block)
        }
        Hint(stringResource(R.string.storage_excluded_hint))
        excluded.forEach { d ->
            Line(Icons.Outlined.Block, d.relativePath, labelById[d.storageId] ?: "", onRemove = { vm.removeExcluded(d) })
        }

        HorizontalDivider(Modifier.padding(vertical = 6.dp), color = CarColors.Border)
        LibraryCacheSection()
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = CarColors.Text, modifier = modifier.padding(top = 6.dp))
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary)
}

@Composable
private fun Line(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    dim: Boolean = false,
    onRemove: (() -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (dim) CarColors.TextSecondary else CarColors.Text, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (dim) CarColors.TextSecondary else CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary, maxLines = 1)
        }
        if (onRemove != null) CarIconButton(Icons.Outlined.Close, stringResource(R.string.action_remove), onRemove, iconSize = 26.dp)
    }
}
