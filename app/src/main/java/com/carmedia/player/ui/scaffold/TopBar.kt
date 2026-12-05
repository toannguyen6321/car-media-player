package com.carmedia.player.ui.scaffold

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.carmedia.player.BuildConfig
import com.carmedia.player.R
import com.carmedia.player.data.storage.VolumeInfo
import com.carmedia.player.ui.components.CarIconButton
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun TopBar(
    volumes: List<VolumeInfo>,
    compact: Boolean,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(Dimens.TopBarHeight)
            .padding(horizontal = Dimens.GutterLarge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
        Spacer(Modifier.weight(1f))
        SourceChips(volumes)
        Spacer(Modifier.width(16.dp))
        CarIconButton(Icons.Outlined.Search, stringResource(R.string.top_search), onSearch, iconSize = 34.dp)
        CarIconButton(Icons.Outlined.Settings, stringResource(R.string.top_settings), onSettings, iconSize = 34.dp)
        Spacer(Modifier.width(16.dp))
        Clock()
    }
}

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

/** Mounted sources like the mockup's "USB 1 · USB 2 · Nội bộ" pill. Real filtering arrives in P02-08. */
@Composable
private fun SourceChips(volumes: List<VolumeInfo>) {
    val mounted = volumes.filter { it.isMounted }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = CarColors.Surface,
        border = BorderStroke(1.dp, CarColors.Border),
    ) {
        Row(
            Modifier.height(52.dp).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (mounted.isEmpty()) {
                Text(stringResource(R.string.sources_none), color = CarColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
            }
            var usbIndex = 0
            // Removable first (USB 1, USB 2…), internal last, as in the mockups.
            mounted.sortedBy { it.isPrimary }.forEach { v ->
                val label = if (v.isPrimary || !v.isRemovable) {
                    stringResource(R.string.source_internal)
                } else {
                    usbIndex++
                    stringResource(R.string.source_usb, usbIndex)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (v.isRemovable) Icons.Outlined.Usb else Icons.Outlined.PhoneAndroid,
                        null,
                        tint = CarColors.Text,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(label, style = MaterialTheme.typography.labelMedium, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun Clock() {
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
