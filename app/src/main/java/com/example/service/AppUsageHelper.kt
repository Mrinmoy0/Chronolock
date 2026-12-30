package com.example.service

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import java.util.Calendar

/**
 * Computes accurate foreground usage minutes for today using real UsageStatsManager events.
 * Requires the user to enable Usage Access permission (gracefully returns 0 when unavailable).
 */
object AppUsageHelper {

    @Volatile
    private var cachedTodayMapAtMs: Long = 0L
    @Volatile
    private var cachedTodayMapKeys: Set<String> = emptySet()
    @Volatile
    private var cachedTodayMapValue: Map<String, Int> = emptyMap()

    @Volatile
    private var cachedProfileReportAtMs: Long = 0L
    @Volatile
    private var cachedProfileReport: ProfileAppUsageReport? = null

    fun todayDayKey(): String {
        val cal = Calendar.getInstance()
        return "%04d-%02d-%02d".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun getTodayUsageMinutes(context: Context, targetPackage: String): Int {
        if (targetPackage.isBlank()) return 0
        return getTodayUsageMap(context, setOf(targetPackage))[targetPackage] ?: 0
    }

    fun getTodayUsageMap(context: Context, packages: Set<String>): Map<String, Int> {
        if (packages.isEmpty()) return emptyMap()
        if (!PermissionStatusHelper.isUsageStatsGranted(context)) return emptyMap()

        val nowMs = System.currentTimeMillis()
        if (packages == cachedTodayMapKeys && (nowMs - cachedTodayMapAtMs) < 15_000L) {
            return cachedTodayMapValue
        }

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyMap()

        val startOfDayMs = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val result = runCatching {
            val events = usm.queryEvents(startOfDayMs, nowMs) ?: return@runCatching emptyMap()
            val event = UsageEvents.Event()
            val resumedAt = mutableMapOf<String, Long>()
            val totalMs = mutableMapOf<String, Long>()

            val resumeType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            val pauseType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                UsageEvents.Event.ACTIVITY_PAUSED
            } else {
                @Suppress("DEPRECATION")
                UsageEvents.Event.MOVE_TO_BACKGROUND
            }

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                if (pkg !in packages) continue
                when (event.eventType) {
                    resumeType -> {
                        if (!resumedAt.containsKey(pkg)) {
                            resumedAt[pkg] = event.timeStamp
                        }
                    }
                    pauseType -> {
                        val started = resumedAt.remove(pkg)
                        if (started != null && event.timeStamp > started) {
                            totalMs[pkg] = (totalMs[pkg] ?: 0L) + (event.timeStamp - started)
                        }
                    }
                }
            }

            // Include any tracked app currently open in the foreground
            resumedAt.forEach { (pkg, started) ->
                if (nowMs > started) {
                    totalMs[pkg] = (totalMs[pkg] ?: 0L) + (nowMs - started)
                }
            }

            packages.associateWith { pkg ->
                ((totalMs[pkg] ?: 0L) / 60_000L).toInt().coerceAtLeast(0)
            }
        }.getOrDefault(emptyMap())
        cachedTodayMapKeys = packages.toSet()
        cachedTodayMapValue = result
        cachedTodayMapAtMs = nowMs
        return result
    }

    fun getCurrentForegroundPackage(context: Context): String? {
        if (!PermissionStatusHelper.isUsageStatsGranted(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return null
        val nowMs = System.currentTimeMillis()
        return runCatching {
            val events = usm.queryEvents(nowMs - 60_000L, nowMs) ?: return@runCatching null
            val event = UsageEvents.Event()
            val resumeType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            val pauseType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                UsageEvents.Event.ACTIVITY_PAUSED
            } else {
                @Suppress("DEPRECATION")
                UsageEvents.Event.MOVE_TO_BACKGROUND
            }
            var currentPkg: String? = null
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                when (event.eventType) {
                    resumeType -> currentPkg = pkg
                    pauseType -> if (currentPkg == pkg) currentPkg = null
                }
            }
            currentPkg
        }.getOrNull()
    }

    data class AppUsageEntry(
        val packageName: String,
        val appName: String,
        val totalMinutes: Int,
    )

    data class ProfileAppUsageReport(
        val todayApps: List<AppUsageEntry> = emptyList(),
        val todayTotalMinutes: Int = 0,
        val weekApps: List<AppUsageEntry> = emptyList(),
        val weekTotalMinutes: Int = 0,
        val usageAccessGranted: Boolean = false,
    )

    fun getProfileUsageReport(context: Context): ProfileAppUsageReport {
        if (!PermissionStatusHelper.isUsageStatsGranted(context)) {
            return ProfileAppUsageReport(usageAccessGranted = false)
        }
        val nowMs = System.currentTimeMillis()
        val existing = cachedProfileReport
        if (existing != null && existing.usageAccessGranted && (nowMs - cachedProfileReportAtMs) < 15_000L) {
            return existing
        }
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return ProfileAppUsageReport(usageAccessGranted = true)

        val startOfTodayMs = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val startOf7DaysMs = startOfTodayMs - 6L * 24L * 60L * 60L * 1000L

        val todayMs = queryEventsWindowMs(usm, startOfTodayMs, nowMs)
        val weekEventsMs = queryEventsWindowMs(usm, startOf7DaysMs, nowMs)
        val weekAggStats = runCatching {
            usm.queryAndAggregateUsageStats(startOf7DaysMs, nowMs)
        }.getOrDefault(emptyMap())

        val combinedWeekMs = weekEventsMs.toMutableMap()
        weekAggStats.forEach { (pkg, stats) ->
            val aggMs = stats.totalTimeInForeground
            val current = combinedWeekMs[pkg] ?: 0L
            if (aggMs > current) {
                combinedWeekMs[pkg] = aggMs
            }
        }
        // Guarantee 7-day usage is at least as high as today's live usage
        todayMs.forEach { (pkg, ms) ->
            val current = combinedWeekMs[pkg] ?: 0L
            if (ms > current) {
                combinedWeekMs[pkg] = ms
            }
        }

        val todayApps = buildSortedEntries(context, todayMs)
        val weekApps = buildSortedEntries(context, combinedWeekMs)

        return ProfileAppUsageReport(
            todayApps = todayApps,
            todayTotalMinutes = todayApps.sumOf { it.totalMinutes },
            weekApps = weekApps,
            weekTotalMinutes = weekApps.sumOf { it.totalMinutes },
            usageAccessGranted = true,
        ).also {
            cachedProfileReport = it
            cachedProfileReportAtMs = nowMs
        }
    }

    private fun queryEventsWindowMs(
        usm: UsageStatsManager,
        startMs: Long,
        endMs: Long,
    ): Map<String, Long> {
        return runCatching {
            val events = usm.queryEvents(startMs, endMs) ?: return@runCatching emptyMap()
            val event = UsageEvents.Event()
            val resumedAt = mutableMapOf<String, Long>()
            val totalMs = mutableMapOf<String, Long>()

            val resumeType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            val pauseType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                UsageEvents.Event.ACTIVITY_PAUSED
            } else {
                @Suppress("DEPRECATION")
                UsageEvents.Event.MOVE_TO_BACKGROUND
            }

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                when (event.eventType) {
                    resumeType -> {
                        if (!resumedAt.containsKey(pkg)) {
                            resumedAt[pkg] = event.timeStamp
                        }
                    }
                    pauseType -> {
                        val started = resumedAt.remove(pkg)
                        if (started != null && event.timeStamp > started) {
                            totalMs[pkg] = (totalMs[pkg] ?: 0L) + (event.timeStamp - started)
                        }
                    }
                }
            }

            resumedAt.forEach { (pkg, started) ->
                if (endMs > started) {
                    totalMs[pkg] = (totalMs[pkg] ?: 0L) + (endMs - started).coerceAtMost(4L * 60L * 60_000L)
                }
            }
            totalMs
        }.getOrDefault(emptyMap())
    }

    private fun buildSortedEntries(
        context: Context,
        usageMsMap: Map<String, Long>,
    ): List<AppUsageEntry> {
        val pm = context.packageManager
        val ownPkg = context.packageName
        return usageMsMap.entries
            .asSequence()
            .filter { (pkg, ms) ->
                ms >= 60_000L &&
                    pkg != ownPkg &&
                    pkg != "com.android.systemui" &&
                    pkg != "android" &&
                    !pkg.contains("launcher") &&
                    pm.getLaunchIntentForPackage(pkg) != null
            }
            .mapNotNull { (pkg, ms) ->
                val minutes = (ms / 60_000L).toInt().coerceAtLeast(1)
                val label = runCatching {
                    val ai = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(ai).toString()
                }.getOrNull() ?: return@mapNotNull null
                AppUsageEntry(
                    packageName = pkg,
                    appName = label,
                    totalMinutes = minutes,
                )
            }
            .sortedByDescending { it.totalMinutes }
            .toList()
    }
}
