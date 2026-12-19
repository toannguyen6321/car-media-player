package com.carmedia.player.ui.diagnostics

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carmedia.player.R
import com.carmedia.player.diagnostics.VideoFormatSupport
import com.carmedia.player.diagnostics.VideoSupport
import com.carmedia.player.diagnostics.VideoTier
import com.carmedia.player.ui.theme.CarColors

/** Largest playable video + a format × resolution table (Diagnostics › Device and Settings › About). */
@Composable
fun VideoSupportSection(formats: List<VideoFormatSupport>, modifier: Modifier = Modifier) {
    if (formats.isEmpty()) return
    val max = VideoSupport.max(formats)
    Column(modifier.fillMaxWidth()) {
        Text(stringResource(R.string.video_support_title), style = MaterialTheme.typography.titleMedium, color = CarColors.Text)
        Text(
            when {
                max == null -> stringResource(R.string.video_support_none)
                max.hardware -> stringResource(R.string.video_support_max, max.tier.label, max.fps, max.formats.joinToString())
                else -> stringResource(R.string.video_support_max_software, max.tier.label, max.fps, max.formats.joinToString())
            },
            style = MaterialTheme.typography.titleMedium,
            color = when {
                max == null -> CarColors.Error
                max.hardware -> CarColors.Success
                else -> CarColors.Warning
            },
            modifier = Modifier.padding(vertical = 6.dp),
        )
        TableRow(
            listOf(stringResource(R.string.video_support_format) to CarColors.TextSecondary) +
                VideoTier.entries.map { it.label to CarColors.TextSecondary } +
                (stringResource(R.string.video_support_ten_bit) to CarColors.TextSecondary),
        )
        HorizontalDivider(color = CarColors.Border)
        formats.forEach { f ->
            TableRow(
                listOf(f.label to CarColors.Text) +
                    VideoTier.entries.map { t ->
                        val s = f.tiers[t]
                        when {
                            s == null -> stringResource(R.string.video_support_no) to CarColors.TextSecondary
                            s.hardware -> stringResource(R.string.video_support_fps, s.fps) to CarColors.Success
                            else -> stringResource(R.string.video_support_software) to CarColors.Warning
                        }
                    } +
                    if (f.tenBit) {
                        stringResource(R.string.video_support_yes) to CarColors.Success
                    } else {
                        stringResource(R.string.video_support_no) to CarColors.TextSecondary
                    },
            )
            HorizontalDivider(color = CarColors.Border)
        }
        Text(
            stringResource(R.string.video_support_note),
            style = MaterialTheme.typography.bodySmall,
            color = CarColors.TextSecondary,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun TableRow(cells: List<Pair<String, Color>>) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        cells.forEachIndexed { i, (text, color) ->
            Text(text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.weight(if (i == 0) 1.4f else 1f).padding(end = 8.dp))
        }
    }
}
