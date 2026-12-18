package com.carmedia.player.ui.home

import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carmedia.player.R
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.dao.RecentRow
import com.carmedia.player.data.repository.LibraryTab
import com.carmedia.player.ui.components.CarButton
import com.carmedia.player.ui.components.formatDuration
import com.carmedia.player.ui.player.ArtShape
import com.carmedia.player.ui.player.MediaArt
import com.carmedia.player.ui.scaffold.AppLogo
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens

data class HomeNav(
    val openLibrary: () -> Unit,
    val openFavorites: () -> Unit,
    val openPlaylists: () -> Unit,
    val openHistory: () -> Unit,
    val openStats: () -> Unit,
)

/** P03-01 Home (Dashboard.png). */
@Composable
fun HomeScreen(nav: HomeNav, vm: HomeViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        Hero(ui, vm::resume, Modifier.fillMaxWidth().weight(1f))
        Spacer(Modifier.height(Dimens.Gutter))
        Row(Modifier.fillMaxWidth().height(80.dp), horizontalArrangement = Arrangement.spacedBy(Dimens.Gutter)) {
            val cards = listOf(
                Shortcut(R.string.home_all_media, Icons.Outlined.VideoLibrary, Color(0xFF3B5FD9), Color(0xFF2A3F94)) { vm.openLibrary(LibraryTab.ALL); nav.openLibrary() },
                Shortcut(R.string.lib_tab_video, Icons.Rounded.PlayArrow, Color(0xFFD9475F), Color(0xFF8E2A44)) { vm.openLibrary(LibraryTab.VIDEO); nav.openLibrary() },
                Shortcut(R.string.lib_tab_audio, Icons.Outlined.MusicNote, Color(0xFF2FA35A), Color(0xFF1C6B3D)) { vm.openLibrary(LibraryTab.AUDIO); nav.openLibrary() },
                Shortcut(R.string.nav_favorites, Icons.Outlined.FavoriteBorder, Color(0xFFE08A2B), Color(0xFF9C5513), nav.openFavorites),
                Shortcut(R.string.nav_playlists, Icons.AutoMirrored.Outlined.QueueMusic, Color(0xFF8E4BD9), Color(0xFF5B2A99), nav.openPlaylists),
                // 2026-12-18: play counts (the rail has no room for a 10th item).
                Shortcut(R.string.nav_stats, Icons.Outlined.BarChart, Color(0xFF2A9FB0), Color(0xFF176675), nav.openStats),
            )
            cards.forEach { ShortcutCard(it, Modifier.weight(1f).fillMaxHeight()) }
        }
        Spacer(Modifier.height(Dimens.Gutter))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.History, null, tint = CarColors.Text, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.home_recent), style = MaterialTheme.typography.titleLarge, color = CarColors.Text, modifier = Modifier.weight(1f))
            Row(
                Modifier.clip(RoundedCornerShape(Dimens.CornerSmall)).clickable(role = Role.Button, onClick = nav.openHistory).padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.home_see_all), style = MaterialTheme.typography.labelLarge, color = CarColors.TextSecondary)
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = CarColors.TextSecondary)
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(196.dp)) {
            if (ui.recent.isEmpty()) {
                Text(
                    stringResource(R.string.home_recent_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = CarColors.TextSecondary,
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp),
                )
            } else {
                val rowState = rememberLazyListState()
                // A newly played item is prepended: show it instead of keeping the old anchor.
                LaunchedEffect(ui.recent.first().id) { rowState.scrollToItem(0) }
                LazyRow(state = rowState, horizontalArrangement = Arrangement.spacedBy(Dimens.Gutter), contentPadding = PaddingValues(end = 8.dp)) {
                    itemsIndexed(ui.recent, key = { _, r -> r.id }) { index, r ->
                        RecentCard(r, ui.now) { vm.playRecent(index) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Hero(ui: HomeUi, onResume: () -> Unit, modifier: Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(Dimens.Corner))
            .background(Brush.verticalGradient(listOf(Color(0xFF1D2A5C), Color(0xFF6B3A7A), Color(0xFFD9774A)))),
    ) {
        // Decorative hills + road (no bitmap asset; cheap to draw).
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val far = Path().apply {
                moveTo(w * 0.35f, h); lineTo(w * 0.5f, h * 0.62f); lineTo(w * 0.62f, h * 0.7f); lineTo(w * 0.78f, h * 0.45f)
                lineTo(w * 0.9f, h * 0.58f); lineTo(w, h * 0.5f); lineTo(w, h); close()
            }
            drawPath(far, Color(0xFF3A2A55))
            val near = Path().apply {
                moveTo(w * 0.45f, h); lineTo(w * 0.7f, h * 0.78f); lineTo(w * 0.85f, h * 0.7f); lineTo(w, h * 0.75f); lineTo(w, h); close()
            }
            drawPath(near, Color(0xFF241B38))
            val road = Path().apply {
                moveTo(w * 0.62f, h); lineTo(w * 0.8f, h * 0.76f); lineTo(w * 0.82f, h * 0.76f); lineTo(w * 0.74f, h); close()
            }
            drawPath(road, Color(0xFF15131F))
        }
        Row(Modifier.fillMaxSize().padding(horizontal = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            AppLogo(Modifier.size(72.dp))
            Spacer(Modifier.width(28.dp))
            Column {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall, color = Color.White)
                Text(stringResource(R.string.home_tagline), style = MaterialTheme.typography.titleLarge, color = Color.White.copy(alpha = 0.85f))
                ui.resumeTitle?.let { title ->
                    Spacer(Modifier.height(10.dp))
                    CarButton(stringResource(R.string.home_resume, title), onResume, icon = Icons.Rounded.PlayArrow, primary = true)
                }
            }
        }
    }
}

private data class Shortcut(val label: Int, val icon: ImageVector, val from: Color, val to: Color, val onClick: () -> Unit)

@Composable
private fun ShortcutCard(s: Shortcut, modifier: Modifier) {
    // Narrow cards (1024×600, P03-09) drop the chevron and shrink the icon so labels don't break.
    BoxWithConstraints(modifier) {
    val narrow = maxWidth < 220.dp
    Row(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(Dimens.Corner))
            .background(Brush.horizontalGradient(listOf(s.from, s.to)))
            .clickable(role = Role.Button, onClick = s.onClick)
            .padding(horizontal = if (narrow) 10.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(if (narrow) 36.dp else 44.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Icon(s.icon, null, tint = Color.White, modifier = Modifier.size(if (narrow) 22.dp else 28.dp))
        }
        Spacer(Modifier.width(if (narrow) 8.dp else 12.dp))
        Text(
            stringResource(s.label),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!narrow) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(24.dp))
    }
    }
}

@Composable
private fun RecentCard(r: RecentRow, now: Long, onClick: () -> Unit) {
    val isVideo = r.mediaType == MediaType.VIDEO
    Column(Modifier.width(240.dp).clip(ArtShape).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(ArtShape)) {
            MediaArt(r.contentUri, r.mediaType, Modifier.fillMaxSize(), version = r.fileSize)
            Box(
                Modifier.align(Alignment.BottomStart).padding(8.dp).size(36.dp).clip(CircleShape).background(Color(0x99000000)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (isVideo) Icons.Rounded.PlayArrow else Icons.Outlined.MusicNote, null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            r.durationMs?.takeIf { it > 0 && isVideo }?.let {
                Text(
                    formatDuration(it),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x99000000))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            r.title?.takeIf { it.isNotBlank() } ?: r.fileName,
            style = MaterialTheme.typography.titleSmall,
            color = CarColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val type = stringResource(if (isVideo) R.string.lib_tab_video else R.string.lib_tab_audio)
        val ago = if (now - r.lastPlayed < DateUtils.MINUTE_IN_MILLIS) {
            stringResource(R.string.home_just_now)
        } else {
            DateUtils.getRelativeTimeSpanString(r.lastPlayed, now, DateUtils.MINUTE_IN_MILLIS).toString()
        }
        Text("$type • $ago", style = MaterialTheme.typography.bodySmall, color = CarColors.TextSecondary, maxLines = 1)
    }
}
