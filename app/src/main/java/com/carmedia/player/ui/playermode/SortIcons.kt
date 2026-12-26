package com.carmedia.player.ui.playermode

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.dp
import com.carmedia.player.data.settings.PlayerListSort

/**
 * Sort icons (2026-12-26, user feedback: a bare clock did not say "date added", and the
 * direction was not visible): what is sorted by + a bold ↓ (descending) or ↑ (ascending).
 */
internal object SortIcons {
    private val addedDesc by lazy { withArrow(Icons.Outlined.CalendarMonth, up = false, name = "AddedDesc") }
    private val addedAsc by lazy { withArrow(Icons.Outlined.CalendarMonth, up = true, name = "AddedAsc") }
    private val playsDesc by lazy { withArrow(Icons.Outlined.Headphones, up = false, name = "PlaysDesc") }
    private val recentDesc by lazy { withArrow(Icons.Outlined.History, up = false, name = "RecentDesc") }
    private val durationAsc by lazy { withArrow(Icons.Outlined.Timer, up = true, name = "DurationAsc") }
    private val durationDesc by lazy { withArrow(Icons.Outlined.Timer, up = false, name = "DurationDesc") }

    fun of(sort: PlayerListSort): ImageVector = when (sort) {
        PlayerListSort.NAME -> Icons.Outlined.SortByAlpha
        PlayerListSort.ADDED_NEWEST -> addedDesc
        PlayerListSort.ADDED_OLDEST -> addedAsc
        PlayerListSort.MOST_PLAYED -> playsDesc
        PlayerListSort.RECENTLY_PLAYED -> recentDesc
        PlayerListSort.SHORTEST -> durationAsc
        PlayerListSort.LONGEST -> durationDesc
    }

    /** [base] shrunk to the left, a bold ↑/↓ on the right; same 24×24 viewport, tinted like any icon. */
    private fun withArrow(base: ImageVector, up: Boolean, name: String): ImageVector {
        val b = ImageVector.Builder(name = "Sort.$name", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        // Base: 24 → 16.3 on the left (x -1..15.3), vertically centred.
        b.addGroup(scaleX = 0.68f, scaleY = 0.68f, translationX = -1f, translationY = 3.8f)
        copy(b, base.root)
        b.clearGroup()
        // A solid arrow (shaft + head) in x 17.2..23.8, y 5..19: about the base's height, with a
        // small gap after it (user feedback 2026-12-26: the first arrow was too big and too close).
        b.path(fill = SolidColor(Color.Black)) {
            if (up) {
                moveTo(20.5f, 5f); lineTo(23.8f, 10f); lineTo(21.4f, 10f); lineTo(21.4f, 19f)
                lineTo(19.6f, 19f); lineTo(19.6f, 10f); lineTo(17.2f, 10f); close()
            } else {
                moveTo(20.5f, 19f); lineTo(23.8f, 14f); lineTo(21.4f, 14f); lineTo(21.4f, 5f)
                lineTo(19.6f, 5f); lineTo(19.6f, 14f); lineTo(17.2f, 14f); close()
            }
        }
        return b.build()
    }

    private fun copy(b: ImageVector.Builder, group: VectorGroup) {
        group.forEach { node ->
            when (node) {
                is VectorPath -> b.addPath(
                    pathData = node.pathData, pathFillType = node.pathFillType, name = node.name,
                    fill = node.fill, fillAlpha = node.fillAlpha, stroke = node.stroke, strokeAlpha = node.strokeAlpha,
                    strokeLineWidth = node.strokeLineWidth, strokeLineCap = node.strokeLineCap,
                    strokeLineJoin = node.strokeLineJoin, strokeLineMiter = node.strokeLineMiter,
                )
                is VectorGroup -> {
                    b.addGroup(node.name, node.rotation, node.pivotX, node.pivotY, node.scaleX, node.scaleY, node.translationX, node.translationY, node.clipPathData)
                    copy(b, node)
                    b.clearGroup()
                }
            }
        }
    }
}
