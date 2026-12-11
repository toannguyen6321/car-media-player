package com.carmedia.player.ui.scaffold

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carmedia.player.data.scanner.MediaScanner
import com.carmedia.player.data.scanner.ScanProgress
import com.carmedia.player.data.settings.LibraryPrefs
import com.carmedia.player.data.storage.StorageRegistry
import com.carmedia.player.data.storage.StorageSource
import androidx.media3.common.Player
import com.carmedia.player.playback.session.PlaybackStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ScaffoldViewModel @Inject constructor(
    private val registry: StorageRegistry,
    scanner: MediaScanner,
    private val libraryPrefs: LibraryPrefs,
    playback: PlaybackStateHolder,
    private val settingsRepo: com.carmedia.player.data.settings.SettingsRepository,
    private val drivingMode: com.carmedia.player.ui.driving.DrivingMode,
) : ViewModel() {
    /** Only to attach the activity's video surface (P03-07). */
    val player: StateFlow<Player?> = playback.player

    val sources: StateFlow<List<StorageSource>> = registry.sources
    val scan: StateFlow<ScanProgress> = scanner.progress
    val sourceFilter: StateFlow<Long?> = libraryPrefs.state.map { it.storageId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Re-check on foreground: some OEMs mount USB without a broadcast we can see. */
    fun onForeground() = registry.refresh()

    val settings: StateFlow<com.carmedia.player.data.settings.AppSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, com.carmedia.player.data.settings.AppSettings())

    /** P05-02: Driving Mode replaces the whole scaffold while on. */
    val driving: StateFlow<Boolean> = drivingMode.active
    fun setDriving(on: Boolean) = drivingMode.set(on)

    /** P05-05 (A6): survives rotation/recreation, not process death (a new drive anyway). */
    val restTimer = RestTimer()

    suspend fun loadSettings(): com.carmedia.player.data.settings.AppSettings = settingsRepo.settings.first()

    fun rememberRoute(route: String) {
        viewModelScope.launch { settingsRepo.update { if (it.lastRoute == route) it else it.copy(lastRoute = route) } }
    }

    fun rememberUi(mode: com.carmedia.player.data.settings.UiMode, nowPlayingOpen: Boolean) {
        viewModelScope.launch {
            settingsRepo.update {
                if (it.lastMode == mode && it.lastNowPlayingOpen == nowPlayingOpen) it
                else it.copy(lastMode = mode, lastNowPlayingOpen = nowPlayingOpen)
            }
        }
    }

    fun toggleSource(id: Long) {
        viewModelScope.launch { libraryPrefs.update { it.copy(storageId = if (it.storageId == id) null else id) } }
    }
}
