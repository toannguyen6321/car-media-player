package com.carmedia.player.data.fileops

import com.carmedia.player.core.util.AppLog
import com.carmedia.player.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** T19: at process start, settle operations a crash or power loss interrupted. */
@Singleton
class FileOpsReconciler @Inject constructor(
    private val engine: FileOpsEngine,
    private val locations: FileLocations,
    @ApplicationScope private val scope: CoroutineScope,
) {
    fun start() {
        scope.launch {
            // Give the volume monitor time to see USB sticks mounted at boot (ACC on).
            delay(START_DELAY_MS)
            val locs = runCatching { locations.load() }.getOrDefault(emptyList())
            val n = engine.reconcile { sid, path -> locations.rootFor(sid, path, locs) }
            if (n > 0) AppLog.i("FileOps", "Reconciled $n pending operation(s)")
        }
    }

    private companion object {
        const val START_DELAY_MS = 5_000L
    }
}
