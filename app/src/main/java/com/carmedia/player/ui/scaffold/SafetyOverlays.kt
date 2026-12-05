package com.carmedia.player.ui.scaffold

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carmedia.player.R
import com.carmedia.player.ui.player.NowPlayingUi
import com.carmedia.player.ui.theme.CarColors
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * P05-05: black screen with a dim clock and the current title. Moves a little every minute
 * (no burn-in on the head unit panel). Any touch closes it and is not passed through.
 */
@Composable
fun ScreenSaver(ui: NowPlayingUi, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val now by produceState(LocalTime.now()) {
        while (true) {
            value = LocalTime.now()
            delay(1_000L - System.currentTimeMillis() % 1_000L)
        }
    }
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
    ) {
        val m = now.hour * 60 + now.minute
        val dx = ((m * 37) % 200 - 100).dp
        val dy = ((m * 53) % 120 - 60).dp
        Column(Modifier.align(Alignment.Center).offset(dx, dy), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                now.format(DateTimeFormatter.ofPattern(pattern, locale)),
                color = Color(0xFF8A94A6),
                fontSize = 120.sp,
                fontWeight = FontWeight.Light,
            )
            ui.title?.let {
                Text(
                    it,
                    color = Color(0xFF5E6878),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** P05-05 (A6): "take a break" after N hours of continuous use. */
@Composable
fun RestReminderDialog(hours: Int, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Coffee, null, tint = CarColors.Warning, modifier = Modifier.size(40.dp)) },
        title = { Text(stringResource(R.string.rest_title), style = MaterialTheme.typography.headlineSmall) },
        text = {
            Text(
                pluralStringResource(R.plurals.rest_body, hours, hours),
                style = MaterialTheme.typography.titleMedium,
                color = CarColors.TextSecondary,
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok), style = MaterialTheme.typography.titleMedium) }
        },
        containerColor = CarColors.Surface,
    )
}
