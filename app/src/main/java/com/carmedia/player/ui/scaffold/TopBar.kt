package com.carmedia.player.ui.scaffold

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.carmedia.player.BuildConfig
import com.carmedia.player.R
import com.carmedia.player.data.storage.SourceKind
import com.carmedia.player.data.storage.StorageSource
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.itemBackground
import com.carmedia.player.ui.theme.Dimens
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun TopBar(
    sources: List<StorageSource>,
    selectedSource: Long?,
    scanning: Boolean,
    compact: Boolean,
    onSource: (Long) -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onDriving: () -> Unit,
    onPlayerMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(Dimens.TopBarHeight)
            // Plates reach 12dp past their content, so the logo and clock keep the 24dp gutter.
            .padding(horizontal = Dimens.GutterLarge - PlatePadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.itemBackground(PlateShape).padding(horizontal = PlatePadding, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            AppLogo()
            if (!compact) {
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, color = CarColors.Text)
                    Text(
                        stringResource(R.string.version_format, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.labelSmall,
                        color = CarColors.TextSecondary,
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        SourceChips(sources, selectedSource, scanning, onSource)
        Spacer(Modifier.width(16.dp))
        Row(Modifier.itemBackground(PlateShape).padding(end = PlatePadding, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            // Back to the player list (player mode, 2026-12-11).
            CarIconButton(Icons.Outlined.PlayCircle, stringResource(R.string.pm_open_player), onPlayerMode, iconSize = 34.dp)
            // P05-02: one tap into Driving Mode (manual, D2).
            CarIconButton(Icons.Outlined.DirectionsCar, stringResource(R.string.driving_enter), onDriving, iconSize = 34.dp)
            CarIconButton(Icons.Outlined.Search, stringResource(R.string.top_search), onSearch, iconSize = 34.dp)
            CarIconButton(Icons.Outlined.Settings, stringResource(R.string.top_settings), onSettings, iconSize = 34.dp)
            Spacer(Modifier.width(16.dp))
            Clock()
        }
    }
}

private val PlatePadding = 12.dp
private val PlateShape = RoundedCornerShape(Dimens.CornerSmall)

@Composable
fun AppLogo(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF8E5CF7), CarColors.Primary, Color(0xFF35C2F2)))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(40.dp))
    }
}

/**
 * Available sources like the mockup's "USB 1 · USB 2 · Nội bộ" pill (P02-08). Tapping one filters
 * the library by that source; the highlighted chip is the active filter. A spinner shows a scan.
 */
@Composable
private fun SourceChips(sources: List<StorageSource>, selected: Long?, scanning: Boolean, onSource: (Long) -> Unit) {
    val shown = sources.filter { it.available }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = CarColors.Panel,
        contentColor = CarColors.Text,
        border = BorderStroke(1.dp, CarColors.Border),
    ) {
        Row(
            Modifier.height(52.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (shown.isEmpty()) {
                Text(
                    stringResource(R.string.sources_none),
                    color = CarColors.TextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
            }
            var usbIndex = 0
            // Removable first (USB 1, USB 2…), picked folders, internal last, as in the mockups.
            shown.sortedBy { if (it.kind == SourceKind.INTERNAL) 2 else if (it.kind == SourceKind.FOLDER) 1 else 0 }.forEach { s ->
                val label = when (s.kind) {
                    SourceKind.INTERNAL -> stringResource(R.string.source_internal)
                    SourceKind.REMOVABLE -> stringResource(R.string.source_usb, ++usbIndex)
                    SourceKind.FOLDER -> s.label
                }
                val active = s.id == selected
                Row(
                    Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (active) CarColors.Primary else Color.Transparent)
                        .clickable(role = Role.Button) { onSource(s.id) }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        when (s.kind) {
                            SourceKind.INTERNAL -> Icons.Outlined.PhoneAndroid
                            SourceKind.REMOVABLE -> Icons.Outlined.Usb
                            SourceKind.FOLDER -> Icons.Outlined.Folder
                        },
                        null,
                        tint = (if (active) CarColors.OnPrimary else CarColors.Text),
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = (if (active) CarColors.OnPrimary else CarColors.Text),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 160.dp),
                    )
                }
            }
            if (scanning) {
                CircularProgressIndicator(Modifier.padding(horizontal = 8.dp).size(20.dp), color = CarColors.Active, strokeWidth = 2.dp)
            }
        }
    }
}

@Composable
internal fun Clock() {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(1_000L - System.currentTimeMillis() % 1_000L)
        }
    }
    val timePattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
    Column(horizontalAlignment = Alignment.End) {
        Text(
            now.format(DateTimeFormatter.ofPattern(timePattern, locale)),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Medium,
            color = CarColors.Text,
        )
        Text(
            now.format(DateTimeFormatter.ofPattern("EEE, dd/MM", locale)),
            style = MaterialTheme.typography.labelSmall,
            color = CarColors.TextSecondary,
        )
    }
}
