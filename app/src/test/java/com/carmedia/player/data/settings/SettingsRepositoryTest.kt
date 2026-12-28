package com.carmedia.player.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsRepositoryTest {

    @get:Rule val tmp = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private val scope = TestScope(dispatcher)

    private fun repo() = SettingsRepository(
        PreferenceDataStoreFactory.create(scope = scope.backgroundScope) { tmp.newFile("settings.preferences_pb").also { it.delete() } },
    )

    @Test fun defaultsMatchUiSpec() = scope.runTest {
        val s = repo().settings.first()
        assertEquals(ThemeMode.DARK, s.theme)
        assertEquals(StartupScreen.LAST, s.startupScreen)
        assertEquals(PlayerLayout.SPLIT, s.playerLayout)
        assertEquals(VideoScale.FIT, s.videoScale) // PB-20
        assertFalse(s.autoBoot) // AR-07 opt-in
        assertTrue(s.autoPlayOnStart) // user decision 2026-12-11 (was off, A7): resume only if it was playing
        assertEquals(UiMode.PLAYER, s.lastMode)
        assertFalse(s.lastNowPlayingOpen)
        assertEquals(0, s.screenSaverMinutes) // screen saver off by default (docs/02)
        assertEquals(2, s.restReminderHours) // A6
        assertFalse(s.drivingModeOnStart) // D2: manual
        assertEquals(256, s.thumbnailCacheMb)
        assertEquals(FontSize.MEDIUM, s.fontSize)
        assertEquals(AppSettings.BRIGHTNESS_SYSTEM, s.brightness) // A4: follow the device
        assertEquals(null, s.lastRoute)
    }

    @Test fun themeDefaultsToDarkAndLightUsersKeepLight() = scope.runTest {
        assertEquals("dark", repo().settings.first().themeId)
        // An install from before themes (2026-12-28): only the Dark/Light mode is stored.
        val store = PreferenceDataStoreFactory.create(scope = scope.backgroundScope) { tmp.newFile("old.preferences_pb").also { it.delete() } }
        store.edit { it[stringPreferencesKey("theme")] = "LIGHT" }
        val r = SettingsRepository(store)
        assertEquals("light", r.settings.first().themeId)
        r.update { it.copy(themeId = "winter") }
        assertEquals("winter", r.settings.first().themeId)
    }

    @Test fun updatePersists() = scope.runTest {
        val r = repo()
        r.update { it.copy(videoScale = VideoScale.ZOOM, playerLayout = PlayerLayout.MINI) }
        val s = r.settings.first()
        assertEquals(VideoScale.ZOOM, s.videoScale)
        assertEquals(PlayerLayout.MINI, s.playerLayout)
        assertEquals(ThemeMode.DARK, s.theme)
    }

    @Test fun lastRouteCanBeClearedAgain() = scope.runTest {
        val r = repo()
        r.update { it.copy(lastRoute = "library", fontSize = FontSize.LARGE, brightness = 60) }
        assertEquals("library", r.settings.first().lastRoute)
        r.update { it.copy(lastRoute = null) }
        val s = r.settings.first()
        assertEquals(null, s.lastRoute)
        assertEquals(FontSize.LARGE, s.fontSize)
        assertEquals(60, s.brightness)
    }
}
