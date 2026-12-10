package com.brainwise.app.work

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.brainwise.app.BrainWiseApp
import com.brainwise.app.MainActivity
import com.brainwise.app.R
import com.brainwise.app.data.Dates
import kotlinx.coroutines.flow.first

class DailySummaryWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as BrainWiseApp
        val s = app.store.flow.first()
        if (!s.reminders) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        val total = app.db.dao().totalForDay(Dates.today())
        val text = when {
            total == 0 -> "No short videos counted today. Great focus!"
            total <= s.dailyLimit -> "$total today, within your limit of ${s.dailyLimit}. Nice work!"
            else -> "$total today, over your limit of ${s.dailyLimit}. Tomorrow is a fresh start."
        }
        val open = PendingIntent.getActivity(
            app, 0, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(app, BrainWiseApp.CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Your BrainWise day")
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(app).notify(1, n) } catch (_: SecurityException) { }
        return Result.success()
    }
}
