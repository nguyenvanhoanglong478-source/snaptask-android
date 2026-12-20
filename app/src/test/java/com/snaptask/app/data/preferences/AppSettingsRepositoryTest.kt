package com.snaptask.app.data.preferences

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class AppSettingsRepositoryTest {

    private lateinit var app: Application
    private lateinit var repo: AppSettingsRepository

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences(AppSettingsRepository.PREFS_NAME, 0).edit().clear().commit()
        repo = AppSettingsRepository(app)
    }

    @Test
    fun `defaults match expected low-ram balanced profile`() {
        val defaults = repo.currentSettings()
        assertEquals(AppLanguage.SYSTEM, defaults.language)
        assertEquals(StartDestination.CAMERA, defaults.startDestination)
        assertTrue(defaults.hapticsEnabled)
        assertEquals(PhotoQualityPreset.BALANCED, defaults.photoQuality)
        assertEquals(10, defaults.defaultSnoozeMinutes)
    }

    @Test
    fun `setters persist across repository instances and update flow`() {
        repo.setLanguage(AppLanguage.EN)
        repo.setStartDestination(StartDestination.HOME)
        repo.setHapticsEnabled(false)
        repo.setPhotoQuality(PhotoQualityPreset.HIGH)
        repo.setDefaultSnoozeMinutes(60)

        val current = repo.currentSettings()
        assertEquals(AppLanguage.EN, current.language)
        assertEquals(StartDestination.HOME, current.startDestination)
        assertFalse(current.hapticsEnabled)
        assertEquals(PhotoQualityPreset.HIGH, current.photoQuality)
        assertEquals(60, current.defaultSnoozeMinutes)

        val reloaded = AppSettingsRepository(app).currentSettings()
        assertEquals(current, reloaded)
        assertEquals(PhotoQualityPreset.HIGH, AppSettingsRepository.readPhotoQuality(app))
        assertEquals(60, AppSettingsRepository.readDefaultSnoozeMinutes(app))
        assertEquals("en", AppSettingsRepository.readLanguageTag(app))
    }

    @Test
    fun `normalizeSnoozeMinutes falls back to default for unsupported durations`() {
        assertEquals(10, AppSettingsRepository.normalizeSnoozeMinutes(10))
        assertEquals(30, AppSettingsRepository.normalizeSnoozeMinutes(30))
        assertEquals(60, AppSettingsRepository.normalizeSnoozeMinutes(60))
        assertEquals(10, AppSettingsRepository.normalizeSnoozeMinutes(99))
        assertEquals(10, AppSettingsRepository.normalizeSnoozeMinutes(-5))
    }
}
