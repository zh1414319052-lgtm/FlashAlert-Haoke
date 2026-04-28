package fr.jnda.android.flashalert.tools

import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class ReminderWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val intent = Intent("fr.jnda.android.flashalert.CHECK_REMINDERS")
        context.sendBroadcast(intent)
        return Result.success()
    }
}
