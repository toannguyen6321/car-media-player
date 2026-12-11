package com.carmedia.player.ui.components

import androidx.compose.runtime.compositionLocalOf
import com.carmedia.player.data.settings.AppSettings

/** Current [AppSettings] for leaf composables (gestures, live mini video), provided by AppScaffold. */
val LocalAppSettings = compositionLocalOf { AppSettings() }
