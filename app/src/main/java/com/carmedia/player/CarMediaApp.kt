package com.carmedia.player

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.carmedia.player.data.metadata.ThumbnailFetcher
import com.carmedia.player.data.fileops.FileOpsReconciler
import com.carmedia.player.data.scanner.MediaScanner
import com.carmedia.player.data.scanner.MetadataExtractor
import com.carmedia.player.data.storage.StorageRegistry
import com.carmedia.player.core.util.AppLog
import com.carmedia.player.diagnostics.BootTracker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class CarMediaApp : Application(), ImageLoaderFactory {

    @Inject lateinit var bootTracker: BootTracker
    @Inject lateinit var storageRegistry: StorageRegistry
    @Inject lateinit var scanner: MediaScanner
    @Inject lateinit var metadataExtractor: MetadataExtractor
    @Inject lateinit var drivingMode: com.carmedia.player.ui.driving.DrivingMode
    @Inject lateinit var fileOpsReconciler: FileOpsReconciler

    override fun onCreate() {
        super.onCreate()
        AppLog.init(this)
        AppLog.i(TAG, "Process start, version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        bootTracker.start()
        // P02-02/03/04: follow volumes, scan in the background, read tags lazily.
        metadataExtractor.start()
        scanner.start()
        storageRegistry.start()
        // P04-06 / T19: finish or roll back file operations cut short by a crash.
        fileOpsReconciler.start()
        // P05-02: Driving Mode flag (optionally on at start) and its audio-only video track.
        drivingMode.start()
    }

    /** P02-05: one image loader with the thumbnail fetcher and a 256 MB disk LRU. */
    override fun newImageLoader(): ImageLoader = ThumbnailFetcher.imageLoader(this)

    private companion object {
        const val TAG = "App"
    }
}
