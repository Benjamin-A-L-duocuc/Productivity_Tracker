package com.benchmon.productivity.notify

import com.benchmon.productivity.data.FakeSettingDao
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyReminderControllerTest {
    private class FakeScheduler : ReminderScheduler {
        var scheduleCalls = 0
        var cancelCalls = 0

        override fun schedule() {
            scheduleCalls++
        }

        override fun cancel() {
            cancelCalls++
        }
    }

    @Test
    fun offByDefault() = runBlocking {
        val controller = DailyReminderController(FakeSettingDao(), FakeScheduler())
        assertFalse(controller.isEnabled())
    }

    @Test
    fun enablingSchedulesExactlyOncePerDay() = runBlocking {
        val settings = FakeSettingDao()
        val scheduler = FakeScheduler()
        val controller = DailyReminderController(settings, scheduler)

        controller.setEnabled(true)

        assertTrue(controller.isEnabled())
        assertEquals("1", settings.values[DailyReminderController.KEY])
        assertEquals(1, scheduler.scheduleCalls)
        assertEquals(0, scheduler.cancelCalls)
    }

    @Test
    fun disablingCancelsTheAlarm() = runBlocking {
        val scheduler = FakeScheduler()
        val controller = DailyReminderController(FakeSettingDao(), scheduler)

        controller.setEnabled(true)
        controller.setEnabled(false)

        assertFalse(controller.isEnabled())
        assertEquals(1, scheduler.scheduleCalls)
        assertEquals(1, scheduler.cancelCalls)
    }

    @Test
    fun restoreOnlySchedulesWhenEnabled() = runBlocking {
        val enabledScheduler = FakeScheduler()
        val enabled = DailyReminderController(FakeSettingDao(), enabledScheduler)
        enabled.setEnabled(true)
        enabledScheduler.scheduleCalls = 0

        enabled.restoreIfEnabled()
        assertEquals(1, enabledScheduler.scheduleCalls)

        val disabledScheduler = FakeScheduler()
        val disabled = DailyReminderController(FakeSettingDao(), disabledScheduler)
        disabled.restoreIfEnabled()
        assertEquals(0, disabledScheduler.scheduleCalls)
    }
}
