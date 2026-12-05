@file:OptIn(UnstableApi::class)

package com.carmedia.player.ui.player

import android.graphics.Color as AndroidColor
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.carmedia.player.R
import com.carmedia.player.playback.session.PlaybackStateHolder
import com.carmedia.player.playback.session.PlayerUiState
import com.carmedia.player.ui.components.CarPanel
import com.carmedia.player.ui.components.ScreenHeader
import com.carmedia.player.ui.theme.CarColors
import com.carmedia.player.ui.theme.Dimens
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class VideoTestViewModel @Inject constructor(holder: PlaybackStateHolder) : ViewModel() {
    val player: StateFlow<Player?> = holder.player
    val state: StateFlow<PlayerUiState> = holder.state
}

/**
 * P01-09: shows the service's video on a surface that is attached while this screen is visible
 * and detached when leaving it — the player itself is never recreated (T10). Fit with black bars,
 * never stretched (PB-20). Phase 03 replaces this with PlayerSurfaceHost (Split/Mini/fullscreen).
 */
@Composable
fun VideoTestScreen(viewModel: VideoTestViewModel = hiltViewModel()) {
    val player by viewModel.player.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    CarPanel(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.nav_video), Icons.Outlined.Movie)
        Spacer(Modifier.height(Dimens.Gutter))
        Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(Dimens.CornerSmall)).background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(AndroidColor.BLACK)
                        setKeepContentOnPlayerReset(true)
                        setBackgroundColor(AndroidColor.BLACK)
                    }
                },
                update = { it.player = player },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize(),
            )
            if (!state.hasMedia || !state.isVideo) {
                Text(
                    stringResource(if (state.hasMedia) R.string.video_test_audio else R.string.video_test_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = CarColors.TextSecondary,
                    modifier = Modifier.padding(32.dp),
                )
            }
        }
    }
}
