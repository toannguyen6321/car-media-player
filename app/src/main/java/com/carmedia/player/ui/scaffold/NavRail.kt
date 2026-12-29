package com.carmedia.player.ui.scaffold

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.carmedia.player.ui.navigation.RailDestination
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.itemBackground
import com.carmedia.player.ui.theme.Dimens

private val ItemGap = 4.dp
private val DividerSpace = 17.dp

@Composable
fun NavRail(
    selected: RailDestination?,
    compact: Boolean,
    onSelect: (RailDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier
            .width(if (compact) Dimens.RailWidthCompact else Dimens.RailWidth)
            .fillMaxHeight()
            .padding(horizontal = 8.dp)
            // One plate for the whole rail (user decision 2026-12-29), not one per item.
            .itemBackground(RoundedCornerShape(Dimens.CornerSmall)),
    ) {
        // Fit all 9 items without scrolling when possible; never go below the 48dp touch target.
        val count = RailDestination.entries.size
        val itemHeight = ((maxHeight - DividerSpace - ItemGap * count) / count).coerceIn(Dimens.RailItemMin, Dimens.RailItemMax)
        Column {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(ItemGap),
            ) {
                RailDestination.main.forEach { dest ->
                    RailItem(dest, dest == selected, compact, itemHeight) { onSelect(dest) }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp, horizontal = 12.dp), color = CarColors.Border)
            RailItem(RailDestination.SETTINGS, selected == RailDestination.SETTINGS, compact, itemHeight) {
                onSelect(RailDestination.SETTINGS)
            }
            Spacer(Modifier.height(ItemGap))
        }
    }
}

@Composable
private fun RailItem(dest: RailDestination, selected: Boolean, compact: Boolean, height: Dp, onClick: () -> Unit) {
    val label = stringResource(dest.label)
    Row(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(Dimens.CornerSmall))
            // Transparent when not selected: the rail has one plate behind all items.
            .background(if (selected) CarColors.Primary else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(role = Role.Tab, onClickLabel = label, onClick = onClick)
            .padding(horizontal = if (compact) 0.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (compact) Arrangement.Center else Arrangement.Start,
    ) {
        Icon(dest.icon, contentDescription = if (compact) label else null, tint = (if (selected) CarColors.OnPrimary else CarColors.Text), modifier = Modifier.size(30.dp))
        if (!compact) {
            Spacer(Modifier.width(18.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, color = (if (selected) CarColors.OnPrimary else CarColors.Text), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
