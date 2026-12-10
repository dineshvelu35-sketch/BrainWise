package com.brainwise.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.flow.Flow

/** Detection keywords are matched against view-id names; tune them here if an app update changes its ids. */
enum class Platform(val pkg: String, val label: String, val keys: List<String>) {
    INSTAGRAM("com.instagram.android", "Instagram Reels", listOf("clips_viewer", "clips_media", "root_clips_layout")),
    YOUTUBE("com.google.android.youtube", "YouTube Shorts", listOf("reel_player", "reel_recycler", "shorts")),
    FACEBOOK("com.facebook.katana", "Facebook Reels", listOf("reels_viewer", "reel_viewer", "fb_reels")),
    SNAPCHAT("com.snapchat.android", "Snapchat Spotlight", listOf("spotlight"));

    companion object {
        fun fromPkg(p: String?): Platform? = entries.firstOrNull { it.pkg == p }
    }
}

@Entity(tableName = "daily_counts", primaryKeys = ["date", "platform"])
data class DailyCount(val date: String, val platform: String, val count: Int)

@Dao
abstract class CountDao {
    @Query("INSERT OR IGNORE INTO daily_counts(date, platform, count) VALUES(:date, :platform, 0)")
    abstract suspend fun ensure(date: String, platform: String)

    @Query("UPDATE daily_counts SET count = count + 1 WHERE date = :date AND platform = :platform")
    abstract suspend fun increment(date: String, platform: String)

    @Transaction
    open suspend fun bump(date: String, platform: String) {
        ensure(date, platform)
        increment(date, platform)
    }

    @Query("SELECT * FROM daily_counts ORDER BY date DESC")
    abstract fun observeAll(): Flow<List<DailyCount>>

    @Query("SELECT * FROM daily_counts ORDER BY date ASC")
    abstract suspend fun all(): List<DailyCount>

    @Query("SELECT COALESCE(SUM(count), 0) FROM daily_counts WHERE date = :date")
    abstract suspend fun totalForDay(date: String): Int

    @Query("DELETE FROM daily_counts")
    abstract suspend fun clear()
}

@Database(entities = [DailyCount::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): CountDao
}

object Dates {
    private fun fmt() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    fun daysAgo(n: Int): String {
        val c = Calendar.getInstance()
        c.add(Calendar.DAY_OF_YEAR, -n)
        return fmt().format(c.time)
    }
    fun today(): String = daysAgo(0)
    fun label(date: String): String {
        val d = fmt().parse(date) ?: return date
        return SimpleDateFormat("EEE", Locale.getDefault()).format(d)
    }
}
