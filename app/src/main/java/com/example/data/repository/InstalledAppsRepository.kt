package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import com.example.data.db.BlockedAppEntity
import com.example.data.model.AppCategory
import com.example.data.model.KNOWN_SOCIAL_CATALOG
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class InstalledAppsRepository(private val context: Context) {

    private val knownMap = KNOWN_SOCIAL_CATALOG.associateBy { it.packageName }

    suspend fun discoverLaunchableApps(): List<BlockedAppEntity> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val myPkg = context.packageName
        val discovered = mutableMapOf<String, BlockedAppEntity>()

        for (info in resolveInfos) {
            val pkg = info.activityInfo.packageName ?: continue
            if (pkg == myPkg || pkg == "com.android.settings" || pkg.contains("launcher")) continue
            if (discovered.containsKey(pkg)) continue

            val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
            val appInfo = info.activityInfo.applicationInfo
            val category = classifyApp(pkg, label, appInfo)
            val known = knownMap[pkg]
            val shouldDefaultBlock = known?.defaultBlocked ?: (category == AppCategory.SOCIAL)

            discovered[pkg] = BlockedAppEntity(
                packageName = pkg,
                displayName = known?.displayName ?: label,
                categoryName = (known?.category ?: category).name,
                isBlocked = shouldDefaultBlock,
                isInstalled = true,
            )
        }
        discovered.values.toList()
    }

    fun getAppIcon(packageName: String): Drawable? {
        return runCatching {
            context.packageManager.getApplicationIcon(packageName)
        }.getOrNull()
    }

    private fun classifyApp(
        packageName: String,
        label: String,
        appInfo: ApplicationInfo?,
    ): AppCategory {
        val known = knownMap[packageName]
        if (known != null) return known.category

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo != null) {
            when (appInfo.category) {
                ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL
                ApplicationInfo.CATEGORY_VIDEO -> return AppCategory.VIDEO
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
                ApplicationInfo.CATEGORY_ACCESSIBILITY,
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_IMAGE,
                ApplicationInfo.CATEGORY_MAPS,
                ApplicationInfo.CATEGORY_NEWS,
                ApplicationInfo.CATEGORY_PRODUCTIVITY,
                ApplicationInfo.CATEGORY_UNDEFINED -> Unit
                else -> Unit
            }
        }

        val lower = "$packageName $label".lowercase()
        return when {
            lower.contains("insta") || lower.contains("tiktok") || lower.contains("musically") ||
                lower.contains("twitter") || lower.contains("reddit") || lower.contains("facebook") ||
                lower.contains("snapchat") || lower.contains("discord") || lower.contains("telegram") ||
                lower.contains("whatsapp") || lower.contains("threads") || lower.contains("pinterest") ||
                lower.contains("social") || lower.contains("chat") -> AppCategory.SOCIAL

            lower.contains("youtube") || lower.contains("netflix") || lower.contains("twitch") ||
                lower.contains("video") || lower.contains("stream") || lower.contains("hulu") ||
                lower.contains("primevideo") || lower.contains("disney") -> AppCategory.VIDEO

            lower.contains("game") || lower.contains("clash") || lower.contains("roblox") ||
                lower.contains("minecraft") || lower.contains("pubg") -> AppCategory.GAMES

            else -> AppCategory.OTHER
        }
    }
}
