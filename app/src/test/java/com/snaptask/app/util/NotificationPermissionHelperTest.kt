package com.snaptask.app.util

import android.app.Application
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificationPermissionHelperTest {

    @Test
    fun `isIgnoringBatteryOptimizations runs safely on API 34`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val result = NotificationPermissionHelper.isIgnoringBatteryOptimizations(context)
        assertNotNull(result)
    }

    @Test
    fun `openBatteryOptimizationSettings launches battery settings intent`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        NotificationPermissionHelper.openBatteryOptimizationSettings(context)
        val started = Shadows.shadowOf(context).nextStartedActivity
        assertNotNull(started)
        assertEquals(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, started.action)
    }

    @Test
    fun `openExactAlarmSettings launches exact alarm settings intent on API 34`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        NotificationPermissionHelper.openExactAlarmSettings(context)
        val started = Shadows.shadowOf(context).nextStartedActivity
        assertNotNull(started)
        assertEquals(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, started.action)
    }

    @Test
    fun `openNotificationSettings launches app notification settings intent`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        NotificationPermissionHelper.openNotificationSettings(context)
        val started = Shadows.shadowOf(context).nextStartedActivity
        assertNotNull(started)
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, started.action)
    }
}
