package com.brainwise.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.room.Room
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.brainwise.app.data.AppDb
import com.brainwise.app.data.SettingsStore
import com.brainwise.app.work.DailySummaryWorker
import java.util.Calendar
import java.util.concurrent.TimeUnit

class BrainWiseApp : Application() {
    lateinit var db: AppDb
        private set
    lateinit var store: SettingsStore
        private set

    override fun onCreate() {
        super.onCreate()
        db = Room.databaseBuilder(this, AppDb::class.java, "brainwise.db").build()
        store = SettingsStore(this)
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, "Daily summary", NotificationManager.IMPORTANCE_DEFAULT)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
        scheduleSummary()
    }

    private fun scheduleSummary() {
        val now = Calendar.getInstance()
        val t = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 21); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val req = PeriodicWorkRequestBuilder<DailySummaryWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(t.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(this)
            .enqueueUniquePeriodicWork("daily_summary", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    companion object { const val CHANNEL = "daily_summary" }
}
