package com.carmedia.player.ui.scaffold

import androidx.lifecycle.ViewModel
import com.carmedia.player.data.storage.VolumeInfo
import com.carmedia.player.data.storage.VolumeMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class ScaffoldViewModel @Inject constructor(
    private val volumeMonitor: VolumeMonitor,
) : ViewModel() {
    val volumes: StateFlow<List<VolumeInfo>> = volumeMonitor.volumes

    /** Re-check on foreground: some OEMs mount USB without a broadcast we can see. */
    fun onForeground() = volumeMonitor.refresh()
}
