package com.carmedia.player.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.carmedia.player.R
import com.carmedia.player.ui.theme.CarColors
import androidx.compose.runtime.CompositionLocalProvider
import com.carmedia.player.ui.theme.LocalOnPanel
import com.carmedia.player.ui.theme.Dimens
import java.util.Locale

/** Rounded panel used for every content block (mockups: surface #1B2330, thin border). */
@Composable
fun CarPanel(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(Dimens.GutterLarge),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(Dimens.Corner),
        color = CarColors.Panel,
        // Explicit: a translucent colour is not a scheme colour, so the default would be black.
        contentColor = CarColors.Text,
        border = BorderStroke(1.dp, CarColors.Border),
    ) {
        CompositionLocalProvider(LocalOnPanel provides true) {
            Column(Modifier.padding(padding), content = content)
        }
    }
}

/** Large touch button. [primary] = filled blue like "Phát tất cả" in the mockups. */
@Composable
fun CarButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
    iconSize: Dp = 24.dp,
) {
    val shape = RoundedCornerShape(Dimens.CornerSmall)
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = Dimens.TouchMin)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .background(if (primary) CarColors.Primary else CarColors.Control)
            .border(1.dp, if (primary) CarColors.Primary else CarColors.Border, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (primary) CarColors.OnPrimary else CarColors.Text, modifier = Modifier.size(iconSize))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = (if (primary) CarColors.OnPrimary else CarColors.Text), maxLines = 1)
    }
}

/** Icon-only touch target, 56dp by default. */
@Composable
fun CarIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = Dimens.TouchMin,
    iconSize: Dp = 30.dp,
    tint: Color = CarColors.Text,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Selectable pill (filter tabs, settings options). */
@Composable
fun ChipButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val shape = RoundedCornerShape(Dimens.CornerSmall)
    Row(
        modifier = modifier
            .height(Dimens.TouchMin)
            .clip(shape)
            .background(if (selected) CarColors.Primary else CarColors.Control)
            .border(1.dp, if (selected) CarColors.Primary else CarColors.Border, shape)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = (if (selected) CarColors.OnPrimary else CarColors.Text), modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = (if (selected) CarColors.OnPrimary else CarColors.Text), maxLines = 1)
    }
}

@Composable
fun ScreenHeader(title: String, icon: ImageVector, modifier: Modifier = Modifier, subtitle: String? = null) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = CarColors.Text, modifier = Modifier.size(40.dp))
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = CarColors.Text)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary)
            }
        }
    }
}

@Composable
fun KeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = CarColors.Text,
    labelWidth: Dp = 220.dp,
) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = CarColors.TextSecondary,
            modifier = Modifier.width(labelWidth),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, color = valueColor, modifier = Modifier.weight(1f))
    }
}

/** Placeholder body for screens that later phases implement. */
@Composable
fun PlaceholderScreen(title: String, icon: ImageVector, phase: String, modifier: Modifier = Modifier) {
    CarPanel(modifier.fillMaxSize()) {
        ScreenHeader(title, icon)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(icon, null, tint = CarColors.Border, modifier = Modifier.size(120.dp))
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.placeholder_phase, phase),
                    style = MaterialTheme.typography.titleLarge,
                    color = CarColors.TextSecondary,
                )
                Text(
                    stringResource(R.string.placeholder_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = CarColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 3:05 / 1:02:03 — playback times in the player bars. */
/**
 * "mm:ss", or "hh:mm:ss" from one hour up. [withHours] forces the hour field, so a position in a
 * file of 1 h or more reads "00:45:12" next to "01:20:00" (same format, no width jump at 1 h).
 */
fun formatDuration(ms: Long, withHours: Boolean = false): String {
    val total = (ms.coerceAtLeast(0) / 1000)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0 || withHours) String.format(Locale.ROOT, "%02d:%02d:%02d", h, m, s) else String.format(Locale.ROOT, "%02d:%02d", m, s)
}

/** Total length of a list: "1 h 05 min" / "12 min" (playlist header). */
fun formatLongDuration(ms: Long): String {
    if (ms < 60_000) return formatDuration(ms)
    val minutes = (ms.coerceAtLeast(0) + 30_000) / 60_000
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) String.format(Locale.ROOT, "%d h %02d min", h, m) else "$m min"
}
