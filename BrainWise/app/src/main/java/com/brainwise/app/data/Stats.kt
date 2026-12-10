package com.brainwise.app.data

data class DayTotal(val date: String, val label: String, val total: Int)
data class Achievement(val title: String, val desc: String, val unlocked: Boolean)

enum class BrainState(val title: String, val blurb: String) {
    FRESH("Fresh mind", "Your brain is rested. Keep it up!"),
    WARM("Warming up", "You're scrolling. Stay aware."),
    TIRED("Getting tired", "Close to your limit. Time for a break?"),
    OVERLOADED("Overloaded", "Limit reached. Put the phone down!"),
}

fun brainState(today: Int, limit: Int): BrainState {
    val r = today.toFloat() / limit.coerceAtLeast(1)
    return when {
        r >= 1f -> BrainState.OVERLOADED
        r >= 0.8f -> BrainState.TIRED
        r >= 0.5f -> BrainState.WARM
        else -> BrainState.FRESH
    }
}

data class Summary(
    val today: Int,
    val todayBy: Map<Platform, Int>,
    val last7: List<DayTotal>,
    val avg7: Int,
    val total30: Int,
    val by30: Map<Platform, Int>,
    val streak: Int,
    val bestStreak: Int,
    val xp: Int,
    val level: Int,
    val levelProgress: Float,
    val totalReels: Int,
    val achievements: List<Achievement>,
)

fun summarize(rows: List<DailyCount>, limit: Int, focus: Int): Summary {
    val byDate = rows.groupBy { it.date }.mapValues { e -> e.value.sumOf { it.count } }
    val today = Dates.today()
    val todayBy = Platform.entries.associateWith { p ->
        rows.firstOrNull { it.date == today && it.platform == p.name }?.count ?: 0
    }
    val last7 = (6 downTo 0).map { i ->
        val d = Dates.daysAgo(i)
        DayTotal(d, Dates.label(d), byDate[d] ?: 0)
    }
    val d30 = (0..29).map { Dates.daysAgo(it) }.toSet()
    val by30 = Platform.entries.associateWith { p ->
        rows.filter { it.platform == p.name && it.date in d30 }.sumOf { it.count }
    }

    var streak = 0
    var best = 0
    var run = 0
    var counting = true
    val earliest = rows.minOfOrNull { it.date }
    if (earliest != null) {
        var i = 0
        while (i < 3650) {
            val d = Dates.daysAgo(i)
            if (d < earliest) break
            if ((byDate[d] ?: 0) <= limit) {
                run++
                if (counting) streak++
            } else {
                counting = false
                run = 0
            }
            if (run > best) best = run
            i++
        }
    }

    val okDays = byDate.count { it.value <= limit }
    val xp = okDays * 10 + focus * 15 + streak * 5
    val ach = listOf(
        Achievement("First Step", "Track your first day", byDate.isNotEmpty()),
        Achievement("Mindful Day", "Finish a day within your limit", okDays >= 1),
        Achievement("3-Day Streak", "Stay within your limit 3 days in a row", best >= 3),
        Achievement("Week Warrior", "7-day streak", best >= 7),
        Achievement("Month Master", "30-day streak", best >= 30),
        Achievement("Honest Tracker", "Track 7 different days", byDate.size >= 7),
        Achievement("Focus Starter", "Complete a focus session", focus >= 1),
        Achievement("Focus Hero", "Complete 10 focus sessions", focus >= 10),
    )
    return Summary(
        today = byDate[today] ?: 0,
        todayBy = todayBy,
        last7 = last7,
        avg7 = last7.sumOf { it.total } / 7,
        total30 = by30.values.sum(),
        by30 = by30,
        streak = streak,
        bestStreak = best,
        xp = xp,
        level = xp / 100 + 1,
        levelProgress = (xp % 100) / 100f,
        totalReels = rows.sumOf { it.count },
        achievements = ach,
    )
}
