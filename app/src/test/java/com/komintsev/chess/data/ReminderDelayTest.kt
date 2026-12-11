package com.komintsev.chess.data

import com.komintsev.chess.notifications.WorkManagerReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

/** Расчёт задержки до ближайшего времени напоминания. */
class ReminderDelayTest {
    private fun at(hour: Int, minute: Int) = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 8, hour, minute, 0)
        set(Calendar.MILLISECOND, 0)
    }

    @Test
    fun laterToday() {
        assertEquals(2 * 60 * 60 * 1000L, WorkManagerReminderScheduler.delayUntil(19, 0, at(17, 0)))
    }

    @Test
    fun alreadyPassed_scheduledTomorrow() {
        assertEquals(22 * 60 * 60 * 1000L, WorkManagerReminderScheduler.delayUntil(17, 0, at(19, 0)))
    }
}
