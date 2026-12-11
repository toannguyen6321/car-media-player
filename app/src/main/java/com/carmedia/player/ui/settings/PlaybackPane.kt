package com.carmedia.player.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.carmedia.player.R
import com.carmedia.player.data.settings.AppSettings
import com.carmedia.player.data.settings.SettingsRepository
import com.carmedia.player.data.settings.VideoScale
import com.carmedia.player.playback.queue.RepeatMode
import com.carmedia.player.playback.session.PlaybackStateHolder
import com.carmedia.player.playback.session.PlayerUiState
import com.carmedia.player.ui.components.TabButton
import com.carmedia.player.ui.theme.CarColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A5: "Chế độ phát mặc định" maps onto the queue's repeat/shuffle. */
enum class PlayMode(val label: Int) { SEQUENTIAL(R.string.mode_sequential), REPEAT_ONE(R.string.mode_repeat_one), REPEAT_ALL(R.string.mode_repeat_all), SHUFFLE(R.string.mode_shuffle) }

@HiltViewModel
class PlaybackSettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
    private val holder: PlaybackStateHolder,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val player: StateFlow<PlayerUiState> = holder.state

    fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repo.update(transform) }
    }

    fun setMode(mode: PlayMode) = when (mode) {
        PlayMode.SEQUENTIAL -> holder.setPlayMode(Player.REPEAT_MODE_OFF, false)
        PlayMode.REPEAT_ONE -> holder.setPlayMode(Player.REPEAT_MODE_ONE, false)
        PlayMode.REPEAT_ALL -> holder.setPlayMode(Player.REPEAT_MODE_ALL, false)
        // Shuffle keeps the current repeat (shuffle + repeat-all reuses the permutation, PB).
        PlayMode.SHUFFLE -> holder.setPlayMode(
            if (player.value.repeatMode == RepeatMode.ONE) Player.REPEAT_MODE_OFF else player.value.repeatMode.media3,
            true,
        )
    }
}

/** P06-01 (Settings_Playback.png, A5): lyrics and "quality" are dropped; aspect is Fit/Zoom only (D5). */
@Composable
fun PlaybackPane(vm: PlaybackSettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val p by vm.player.collectAsStateWithLifecycle()
    val mode = when {
        p.shuffleEnabled -> PlayMode.SHUFFLE
        p.repeatMode == RepeatMode.ONE -> PlayMode.REPEAT_ONE
        p.repeatMode == RepeatMode.ALL -> PlayMode.REPEAT_ALL
        else -> PlayMode.SEQUENTIAL
    }
    PaneColumn(R.string.settings_playback) {
        SettingRow(Icons.AutoMirrored.Outlined.PlaylistPlay, stringResource(R.string.set_play_mode), stringResource(R.string.set_play_mode_desc)) {}
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PlayMode.entries.forEach { m ->
                val icon = when (m) {
                    PlayMode.SEQUENTIAL -> Icons.AutoMirrored.Outlined.PlaylistPlay
                    PlayMode.REPEAT_ONE -> Icons.Outlined.RepeatOne
                    PlayMode.REPEAT_ALL -> Icons.Outlined.Repeat
                    PlayMode.SHUFFLE -> Icons.Outlined.Shuffle
                }
                TabButton(stringResource(m.label), if (m == mode) Icons.Outlined.CheckCircle else icon, m == mode, { vm.setMode(m) })
            }
        }
        Divider()
        ToggleRow(Icons.Outlined.History, stringResource(R.string.set_exact_resume), stringResource(R.string.set_exact_resume_desc), s.exactResume) { v ->
            vm.update { it.copy(exactResume = v) }
        }
        Divider()
        ToggleRow(Icons.Outlined.ErrorOutline, stringResource(R.string.set_skip_errors), stringResource(R.string.set_skip_errors_desc), s.skipErrors) { v ->
            vm.update { it.copy(skipErrors = v) }
        }
        Divider()
        Text(stringResource(R.string.set_video_section), style = MaterialTheme.typography.titleMedium, color = CarColors.Text)
        SettingRow(Icons.Outlined.Tune, stringResource(R.string.set_video_scale), stringResource(R.string.set_video_scale_desc)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TabButton(stringResource(R.string.scale_fit), if (s.videoScale == VideoScale.FIT) Icons.Outlined.CheckCircle else Icons.Outlined.AspectRatio, s.videoScale == VideoScale.FIT, {
                    vm.update { it.copy(videoScale = VideoScale.FIT) }
                })
                TabButton(stringResource(R.string.scale_zoom), if (s.videoScale == VideoScale.ZOOM) Icons.Outlined.CheckCircle else Icons.Outlined.CropFree, s.videoScale == VideoScale.ZOOM, {
                    vm.update { it.copy(videoScale = VideoScale.ZOOM) }
                })
            }
        }
        Divider()
        ToggleRow(Icons.Outlined.Swipe, stringResource(R.string.set_gestures), stringResource(R.string.set_gestures_desc), s.gesturesEnabled) { v ->
            vm.update { it.copy(gesturesEnabled = v) }
        }
        Divider()
        ToggleRow(Icons.Outlined.PictureInPicture, stringResource(R.string.set_live_mini), stringResource(R.string.set_live_mini_desc), s.liveMiniVideo) { v ->
            vm.update { it.copy(liveMiniVideo = v) }
        }
    }
}
