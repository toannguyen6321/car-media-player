package com.carmedia.player.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertFalse(s.autoPlayOnStart) // A7
        assertEquals(0, s.screenSaverMinutes) // screen saver off by default (docs/02)
        assertEquals(2, s.restReminderHours) // A6
        assertFalse(s.drivingModeOnStart) // D2: manual
        assertEquals(256, s.thumbnailCacheMb)
    }

    @Test fun updatePersists() = scope.runTest {
        val r = repo()
        r.update { it.copy(videoScale = VideoScale.ZOOM, playerLayout = PlayerLayout.MINI) }
        val s = r.settings.first()
        assertEquals(VideoScale.ZOOM, s.videoScale)
        assertEquals(PlayerLayout.MINI, s.playerLayout)
        assertEquals(ThemeMode.DARK, s.theme)
    }
}
