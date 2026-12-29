package com.carmedia.player.ui.components

import android.text.format.Formatter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import com.carmedia.player.ui.keyboard.KeyboardTarget
import com.carmedia.player.ui.keyboard.LocalCarKeyboard
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.carmedia.player.R
import com.carmedia.player.core.model.MediaType
import com.carmedia.player.data.database.dao.LibraryRow
import com.carmedia.player.data.metadata.MediaThumb
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.itemBackground
import com.carmedia.player.ui.theme.Dimens

/*
 * Lists shared by Library, Favorites, Playlists, History and Folders (P02-06, P04).
 * Missing media (USB out / deleted) stay visible but dimmed with a "not connected" mark (FV-06).
 */

/**
 * Search box. Uses the app's own keyboard ([CarKeyboard], Telex) when one is provided
 * (2026-12-13: the OS keyboard looked foreign and could stay up with no way to close it); tapping
 * the box opens it, [autoOpen] opens it on first composition. [systemKeyboard] keeps a normal text
 * field with the OS keyboard (dialogs, which sit above the in-app keyboard).
 */
@Composable
fun SearchField(
    text: String,
    onChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    autoOpen: Boolean = false,
    systemKeyboard: Boolean = false,
) {
    val carKeyboard = LocalCarKeyboard.current
    val shape = RoundedCornerShape(Dimens.CornerSmall)
    if (systemKeyboard || carKeyboard == null) {
        SystemSearchField(text, onChange, hint, modifier, shape)
        return
    }
    val currentText by rememberUpdatedState(text)
    val currentOnChange by rememberUpdatedState(onChange)
    val target = remember { KeyboardTarget({ currentText }, { currentOnChange(it) }) }
    val editing = carKeyboard.target === target
    DisposableEffect(target) { onDispose { carKeyboard.close(target) } }
    LaunchedEffect(target) { if (autoOpen) carKeyboard.open(target) }
    Row(
        modifier
            .height(Dimens.TouchMin)
            .clip(shape)
            .background(CarColors.Field)
            .border(if (editing) 2.dp else 1.dp, if (editing) CarColors.Active else CarColors.Border, shape)
            .clickable { carKeyboard.open(target) }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = CarColors.TextSecondary, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(10.dp))
        // Reverse scrolling keeps the end of a long query (where the cursor is) in view.
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState(), reverseScrolling = true),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (text.isNotEmpty()) {
                Text(text, style = MaterialTheme.typography.bodyLarge, color = CarColors.Text, maxLines = 1, softWrap = false)
            }
            if (editing) BlinkingCursor()
            if (text.isEmpty()) {
                Text(hint, style = MaterialTheme.typography.bodyLarge, color = CarColors.TextSecondary, maxLines = 1, softWrap = false)
            }
        }
        if (text.isNotEmpty()) {
            CarIconButton(Icons.Outlined.Close, stringResource(R.string.lib_search_clear), { onChange("") }, size = 44.dp, iconSize = 22.dp)
        }
    }
}

@Composable
private fun BlinkingCursor() {
    val blink = rememberInfiniteTransition(label = "cursor")
    val alpha by blink.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(keyframes { durationMillis = 1000; 1f at 499; 0f at 500 }),
        label = "cursorAlpha",
    )
    Box(Modifier.padding(horizontal = 1.dp).width(2.dp).height(26.dp).alpha(alpha).background(CarColors.Active))
}

@Composable
private fun SystemSearchField(text: String, onChange: (String) -> Unit, hint: String, modifier: Modifier, shape: RoundedCornerShape) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    Row(
        modifier
            .height(Dimens.TouchMin)
            .clip(shape)
            .background(CarColors.Field)
            .border(1.dp, CarColors.Border, shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = CarColors.TextSecondary, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (text.isEmpty()) {
                Text(hint, style = MaterialTheme.typography.bodyLarge, color = CarColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BasicTextField(
                value = text,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = CarColors.Text),
                cursorBrush = SolidColor(CarColors.Active),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); keyboard?.hide() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (text.isNotEmpty()) {
            CarIconButton(Icons.Outlined.Close, stringResource(R.string.lib_search_clear), { onChange("") }, size = 44.dp, iconSize = 22.dp)
        }
    }
}

@Composable
fun Segmented(items: List<Triple<ImageVector, Boolean, () -> Unit>>) {
    val shape = RoundedCornerShape(Dimens.CornerSmall)
    Row(Modifier.clip(shape).border(1.dp, CarColors.Border, shape).background(CarColors.Control)) {
        items.forEach { (icon, selected, onClick) ->
            Box(
                Modifier
                    .size(width = 64.dp, height = Dimens.TouchMin)
                    .background(if (selected) CarColors.Primary else Color.Transparent)
                    .clickable(role = Role.Tab, onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = (if (selected) CarColors.OnPrimary else CarColors.Text), modifier = Modifier.size(26.dp))
            }
        }
    }
}

/** Tab buttons with an icon and a label (Library / Favorites / History tabs). */
@Composable
fun TabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    paddingH: Dp = 18.dp,
    gap: Dp = 10.dp,
    textStyle: TextStyle = MaterialTheme.typography.labelLarge,
) {
    val shape = RoundedCornerShape(Dimens.CornerSmall)
    Row(
        modifier
            .height(Dimens.TouchMin)
            .clip(shape)
            .background(if (selected) CarColors.Primary else CarColors.Control)
            .border(1.dp, if (selected) CarColors.Primary else CarColors.Border, shape)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = paddingH),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = (if (selected) CarColors.OnPrimary else CarColors.Text), modifier = Modifier.size(iconSize))
        if (label.isNotEmpty()) {
            Spacer(Modifier.width(gap))
            Text(label, style = textStyle, color = (if (selected) CarColors.OnPrimary else CarColors.Text), maxLines = 1)
        }
    }
}

@Composable
fun FilterDropdown(label: String, active: Boolean, options: List<Pair<String, () -> Unit>>, icon: ImageVector? = null) {
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CarColors.Surface,
            border = BorderStroke(1.dp, if (active) CarColors.Active else CarColors.Border),
            modifier = Modifier.clip(RoundedCornerShape(24.dp)).clickable(role = Role.DropdownList) { open = true },
        ) {
            Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, null, tint = CarColors.Text, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(label, style = MaterialTheme.typography.labelLarge, color = CarColors.Text, maxLines = 1)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Outlined.KeyboardArrowDown, null, tint = CarColors.Text, modifier = Modifier.size(22.dp))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = CarColors.SurfaceHigh) {
            options.forEach { (text, action) ->
                DropdownMenuItem(
                    text = { Text(text, style = MaterialTheme.typography.bodyLarge, color = CarColors.Text) },
                    onClick = { open = false; action() },
                    modifier = Modifier.heightIn(min = Dimens.TouchMin),
                )
            }
        }
    }
}

/** Title tag, else the file name (ML: fallback filename). */
fun displayTitle(r: LibraryRow) = r.title?.takeIf { it.isNotBlank() } ?: r.fileName

@Composable
fun mediaSubtitle(r: LibraryRow): String {
    if (!r.available) return stringResource(R.string.media_unavailable)
    val type = stringResource(if (r.mediaType == MediaType.VIDEO) R.string.lib_tab_video else R.string.lib_tab_audio)
    return "$type • ${Formatter.formatShortFileSize(LocalContext.current, r.fileSize)}"
}

@Composable
fun MediaThumbnail(r: LibraryRow, modifier: Modifier, showBadges: Boolean, favorite: Boolean = false) {
    val isVideo = r.mediaType == MediaType.VIDEO
    Box(modifier.clip(RoundedCornerShape(Dimens.CornerSmall)).background(CarColors.SurfaceHigh)) {
        if (r.available) {
            SubcomposeAsyncImage(
                model = MediaThumb(r.contentUri, r.mediaType, r.fileSize),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { ThumbPlaceholder(isVideo) },
                error = { ThumbPlaceholder(isVideo) },
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.LinkOff, null, tint = CarColors.TextSecondary, modifier = Modifier.size(32.dp))
            }
        }
        if (favorite) {
            Icon(
                Icons.Rounded.Favorite,
                stringResource(R.string.cd_unfavorite),
                tint = CarColors.Favorite,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(28.dp),
            )
        }
        if (showBadges) {
            Box(
                Modifier.align(Alignment.BottomStart).padding(8.dp).size(36.dp).clip(CircleShape).background(Color(0x99000000)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (isVideo) Icons.Rounded.PlayArrow else Icons.Outlined.MusicNote, null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            r.durationMs?.takeIf { it > 0 }?.let {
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
    }
}

@Composable
private fun ThumbPlaceholder(isVideo: Boolean) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(if (isVideo) Icons.Outlined.Movie else Icons.Outlined.MusicNote, null, tint = CarColors.Border, modifier = Modifier.size(40.dp))
    }
}

@Composable
fun MediaGrid(
    rows: List<LibraryRow>,
    onPlay: (Int) -> Unit,
    menu: @Composable (Int, LibraryRow) -> List<MenuItem>,
    favorites: Set<Long> = emptySet(),
    key: (Int, LibraryRow) -> Any = { _, r -> r.id },
    minCell: Dp = 210.dp,
    highlight: (LibraryRow) -> Boolean = { false },
    state: androidx.compose.foundation.lazy.grid.LazyGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState(),
) {
    LazyVerticalGrid(
        state = state,
        columns = GridCells.Adaptive(minCell),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 8.dp),
    ) {
        itemsIndexed(rows, key = key) { index, r ->
            Column(
                Modifier
                    .itemBackground(RoundedCornerShape(Dimens.CornerSmall), selected = highlight(r))
                    .clickable { onPlay(index) }
                    .padding(start = 10.dp, top = 10.dp, end = 10.dp, bottom = 6.dp) // title/thumb off the highlight edge
                    .alpha(if (r.available) 1f else 0.55f),
            ) {
                MediaThumbnail(r, Modifier.fillMaxWidth().aspectRatio(16f / 9f), showBadges = true, favorite = r.id in favorites)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(displayTitle(r), style = MaterialTheme.typography.titleSmall, color = CarColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(mediaSubtitle(r), style = MaterialTheme.typography.bodySmall, color = if (highlight(r)) CarColors.Text else CarColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    MenuButton(menu(index, r))
                }
            }
        }
    }
}

@Composable
fun MediaList(
    rows: List<LibraryRow>,
    onPlay: (Int) -> Unit,
    menu: @Composable (Int, LibraryRow) -> List<MenuItem>,
    favorites: Set<Long> = emptySet(),
    key: (Int, LibraryRow) -> Any = { _, r -> r.id },
    highlight: (LibraryRow) -> Boolean = { false },
    leading: (@Composable RowScope.(Int, LibraryRow) -> Unit)? = null,
    trailingText: @Composable (LibraryRow) -> String? = { r -> r.durationMs?.takeIf { it > 0 }?.let(::formatDuration) },
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
        itemsIndexed(rows, key = key) { index, r ->
            MediaListRow(r, { onPlay(index) }, menu(index, r), favorite = r.id in favorites, highlighted = highlight(r), trailingText = trailingText(r)) {
                leading?.invoke(this, index, r)
            }
        }
    }
}

@Composable
fun MediaListRow(
    r: LibraryRow,
    onClick: () -> Unit,
    menu: List<MenuItem>,
    favorite: Boolean = false,
    highlighted: Boolean = false,
    trailingText: String? = null,
    /** Thumbnail width (16:9); null = titles only. */
    thumbWidth: Dp? = 112.dp,
    leading: @Composable RowScope.() -> Unit = {},
) {
    val large = (thumbWidth ?: 0.dp) > 150.dp
    // The highlight tint lowers the contrast of the secondary colour.
    val secondary = if (highlighted) CarColors.Text else CarColors.TextSecondary
    Row(
        Modifier
            .fillMaxWidth()
            .itemBackground(RoundedCornerShape(Dimens.CornerSmall), selected = highlighted)
            .clickable(onClick = onClick)
            .padding(vertical = if (thumbWidth == null) 8.dp else 10.dp, horizontal = 12.dp)
            .alpha(if (r.available) 1f else 0.55f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        if (thumbWidth != null) {
            MediaThumbnail(r, Modifier.size(width = thumbWidth, height = thumbWidth * 9f / 16f), showBadges = large)
            Spacer(Modifier.width(if (large) 24.dp else 16.dp))
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    displayTitle(r),
                    style = if (large || thumbWidth == null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                    color = CarColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (favorite) {
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.Favorite, stringResource(R.string.cd_unfavorite), tint = CarColors.Favorite, modifier = Modifier.size(20.dp))
                }
            }
            Text(
                listOfNotNull(mediaSubtitle(r), r.artist, r.album).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailingText?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = secondary) }
        Spacer(Modifier.width(4.dp))
        MenuButton(menu)
    }
}
