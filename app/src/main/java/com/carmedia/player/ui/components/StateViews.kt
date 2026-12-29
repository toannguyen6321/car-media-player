package com.carmedia.player.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.carmedia.player.ui.theme.CarColors
import androidx.compose.foundation.shape.RoundedCornerShape
import com.carmedia.player.ui.theme.itemBackground
import com.carmedia.player.ui.theme.LocalOnPanel
import com.carmedia.player.ui.theme.Dimens

/** A button of an empty/error state. */
data class StateAction(val label: String, val onClick: () -> Unit, val icon: ImageVector? = null, val primary: Boolean = false)

/**
 * P03-08: one look for empty, permission-required, waiting-for-source and error states.
 * [loading] shows a spinner instead of the icon.
 */
@Composable
fun StateView(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    detail: String? = null,
    loading: Boolean = false,
    actions: List<StateAction> = emptyList(),
) {
    // Short areas (1024×600, P03-09): smaller icon, and scroll rather than squeeze the buttons.
    BoxWithConstraints(modifier.fillMaxSize()) {
    val short = maxHeight < 320.dp
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Dimens.Gutter),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
    // Directly on the screen background (which may be an image) the message gets an item plate.
    val onPanel = LocalOnPanel.current
    Column(
        if (onPanel) Modifier else Modifier.itemBackground(RoundedCornerShape(Dimens.Corner)).padding(Dimens.GutterLarge),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when {
            loading -> CircularProgressIndicator(Modifier.size(48.dp), color = CarColors.Active, strokeWidth = 3.dp)
            icon != null -> Icon(icon, null, tint = CarColors.TextSecondary, modifier = Modifier.size(if (short) 40.dp else 72.dp))
        }
        if (loading || icon != null) Spacer(Modifier.height(Dimens.Gutter))
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            color = CarColors.Text,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 640.dp),
        )
        if (detail != null) {
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = CarColors.TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp).widthIn(max = 640.dp),
            )
        }
        if (actions.isNotEmpty()) {
            Spacer(Modifier.height(Dimens.Gutter))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                actions.forEach { CarButton(it.label, it.onClick, icon = it.icon, primary = it.primary) }
            }
        }
    }
    }
    }
}
