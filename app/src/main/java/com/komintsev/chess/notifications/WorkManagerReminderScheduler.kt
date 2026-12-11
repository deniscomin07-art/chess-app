package com.komintsev.chess.notifications

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.komintsev.chess.domain.repository.ReminderScheduler
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Ежедневное напоминание через WorkManager: PeriodicWork с периодом 24 часа
 * и начальной задержкой до ближайшего выбранного времени (ЧЧ:ММ).
 */
class WorkManagerReminderScheduler(private val context: Context) : ReminderScheduler {

    override fun schedule(hour: Int, minute: Int) {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delayUntil(hour, minute), TimeUnit.MILLISECONDS)
            .build()
        // CANCEL_AND_REENQUEUE — при смене времени старое расписание заменяется новым
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request
        )
    }

    override fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    companion object {
        private const val WORK_NAME = "daily_puzzle_reminder"

        /** Сколько миллисекунд осталось до ближайших ЧЧ:ММ (сегодня или завтра). */
        fun delayUntil(hour: Int, minute: Int, now: Calendar = Calendar.getInstance()): Long {
            val target = (now.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (!after(now)) add(Calendar.DAY_OF_MONTH, 1)
            }
            return target.timeInMillis - now.timeInMillis
        }
    }
}
