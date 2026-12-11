package com.komintsev.chess.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/** Фоновая задача WorkManager: раз в сутки показывает напоминание решить задачу дня. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        ReminderNotifications.show(applicationContext)
        return Result.success()
    }
}
