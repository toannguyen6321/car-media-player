package com.carmedia.player.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carmedia.player.R
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.diagnostics.StoragePermissions
import com.carmedia.player.ui.components.CarButton
import com.carmedia.player.ui.components.CarPanel
import com.carmedia.player.ui.components.ScreenHeader
import com.carmedia.player.ui.components.formatDuration
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

/** P01-09: temporary Library — media from MediaStore on the left, the live queue on the right. */
@Composable
fun TestLibraryScreen(viewModel: TestLibraryViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val currentEntryId by viewModel.currentEntryId.collectAsStateWithLifecycle()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.refreshPermission()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshPermission() }

    CarPanel(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.lib_test_title), Icons.Outlined.LibraryMusic, subtitle = stringResource(R.string.lib_test_desc))
        Spacer(Modifier.height(Dimens.Gutter))
        if (!ui.permissionGranted) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(stringResource(R.string.lib_test_permission), style = MaterialTheme.typography.bodyLarge, color = CarColors.Text)
                Spacer(Modifier.height(Dimens.Gutter))
                CarButton(stringResource(R.string.lib_test_grant), { permissionLauncher.launch(StoragePermissions.required) }, primary = true)
            }
            return@CarPanel
        }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Dimens.GutterLarge)) {
            // Media list
            Column(Modifier.weight(0.6f).fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(R.string.lib_test_media, ui.media.size),
                        style = MaterialTheme.typography.titleLarge,
                        color = CarColors.Text,
                        modifier = Modifier.weight(1f),
                    )
                    if (ui.loading) CircularProgressIndicator(Modifier.size(28.dp), color = CarColors.Active, strokeWidth = 3.dp)
                    CarButton(stringResource(R.string.lib_test_load), viewModel::load, icon = Icons.Outlined.Refresh, enabled = !ui.loading)
                    CarButton(
                        stringResource(R.string.lib_test_play_all),
                        { viewModel.play(0) },
                        icon = Icons.Rounded.PlayArrow,
                        primary = true,
                        enabled = ui.media.isNotEmpty(),
                    )
                }
                Spacer(Modifier.height(Dimens.Gutter))
                when {
                    ui.loadFailed -> Message(stringResource(R.string.lib_test_load_failed))
                    ui.media.isEmpty() && !ui.loading -> Message(stringResource(R.string.lib_test_empty))
                    else -> LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
                        itemsIndexed(ui.media, key = { _, m -> m.mediaId }) { index, m ->
                            Row2(
                                title = m.title,
                                subtitle = m.artist,
                                type = m.type,
                                durationMs = m.durationMs,
                                active = false,
                                onClick = { viewModel.play(index) },
                            )
                        }
                    }
                }
            }
            // Queue
            Column(Modifier.weight(0.4f).fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Outlined.QueueMusic, null, tint = CarColors.Text, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.lib_test_queue, queue.size), style = MaterialTheme.typography.titleLarge, color = CarColors.Text)
                }
                Spacer(Modifier.height(Dimens.Gutter))
                if (queue.isEmpty()) {
                    Message(stringResource(R.string.lib_test_queue_empty))
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
                        itemsIndexed(queue, key = { _, q -> q.entryId }) { _, q ->
                            Row2(
                                title = q.title,
                                subtitle = q.subtitle,
                                type = q.type,
                                durationMs = q.durationMs,
                                active = q.entryId == currentEntryId,
                                onClick = { viewModel.playEntry(q.entryId) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = CarColors.TextSecondary)
    }
}

@Composable
private fun Row2(
    title: String,
    subtitle: String?,
    type: MediaType?,
    durationMs: Long?,
    active: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.TouchMin + 8.dp)
            .clip(RoundedCornerShape(Dimens.CornerSmall))
            .background(if (active) CarColors.SurfaceHigh else CarColors.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            when {
                active -> Icons.Rounded.GraphicEq
                type == MediaType.VIDEO -> Icons.Outlined.Movie
                else -> Icons.Outlined.MusicNote
            },
            null,
            tint = if (active) CarColors.Active else CarColors.TextSecondary,
            modifier = Modifier.size(28.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                color = if (active) CarColors.Active else CarColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (durationMs != null && durationMs > 0) {
            Text(formatDuration(durationMs), style = MaterialTheme.typography.labelMedium, color = CarColors.TextSecondary)
        }
    }
}
