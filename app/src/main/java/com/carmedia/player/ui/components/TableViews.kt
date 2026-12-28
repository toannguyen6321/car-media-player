package com.carmedia.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

/* Table pieces shared by Folders (P04-05) and the File manager (P04-07). */

private val audioExt = setOf("mp3", "aac", "m4a", "flac", "wav", "ogg", "opus", "wma", "amr", "mka")
private val videoExt = setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "ts", "m4v", "wmv", "flv", "mpg", "mpeg")

/** Coloured extension chip: blue audio, purple video, green lossless, grey others. */
@Composable
fun ExtensionBadge(extension: String) {
    val ext = extension.lowercase()
    val color = when {
        ext == "flac" || ext == "wav" -> CarColors.Success
        ext in audioExt -> CarColors.Active
        ext in videoExt -> CarColors.VideoFile
        else -> CarColors.TextSecondary
    }
    Text(
        ext.uppercase().ifEmpty { "—" },
        style = MaterialTheme.typography.labelMedium,
        color = color,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
fun TableCheckbox(checked: Boolean, onToggle: () -> Unit, enabled: Boolean = true) {
    Checkbox(
        checked = checked,
        onCheckedChange = { onToggle() },
        enabled = enabled,
        colors = CheckboxDefaults.colors(checkedColor = CarColors.Primary, uncheckedColor = CarColors.TextSecondary),
        modifier = Modifier.size(Dimens.TouchMin),
    )
}

/** Sortable column title: tapping the active one flips the direction. */
@Composable
fun SortHeader(label: String, active: Boolean, ascending: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (active) CarColors.Text else CarColors.TextSecondary, maxLines = 1)
        if (active) {
            Spacer(Modifier.width(4.dp))
            Icon(if (ascending) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward, null, tint = CarColors.Text, modifier = Modifier.size(18.dp))
        }
    }
}

/** "USB 1 › MUSIC › Nhạc Trữ Tình"; every crumb but the last is tappable. */
@Composable
fun Breadcrumb(crumbs: List<Pair<String, () -> Unit>>, modifier: Modifier = Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
        crumbs.forEachIndexed { i, (label, onClick) ->
            val last = i == crumbs.lastIndex
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                color = if (last) CarColors.Text else CarColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !last, onClick = onClick)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 8.dp, vertical = 12.dp),
            )
            if (!last) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = CarColors.TextSecondary, modifier = Modifier.size(22.dp))
        }
    }
}

/** Fixed-width table cell, right-aligned content. */
@Composable
fun RowScope.Cell(width: Dp, content: @Composable () -> Unit) {
    Row(Modifier.width(width), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) { content() }
}

/** Indented row of a folder tree (Folders, File manager). */
@Composable
fun TreeRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    depth: Int,
    selected: Boolean,
    expanded: Boolean?,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    detail: String? = null,
    iconTint: Color = CarColors.Folder,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.TouchMin)
            .clip(RoundedCornerShape(Dimens.CornerSmall))
            .background(if (selected) CarColors.Primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = (depth * 22).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (expanded != null) {
            CarIconButton(
                if (expanded) Icons.Outlined.KeyboardArrowDown else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                null,
                onToggle,
                size = 44.dp,
                iconSize = 24.dp,
            )
        } else {
            Spacer(Modifier.width(44.dp))
        }
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = (if (selected) CarColors.OnPrimary else CarColors.Text), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        detail?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = if (selected) (if (selected) CarColors.OnPrimary else CarColors.Text) else CarColors.TextSecondary, modifier = Modifier.padding(horizontal = 10.dp))
        }
    }
}
