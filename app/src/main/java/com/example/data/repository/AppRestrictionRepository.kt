package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.example.data.database.AppRestrictionEntity
import com.example.data.database.FocusDao
import com.example.data.models.AppCategory
import com.example.data.models.InstalledAppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class AppRestrictionRepository(
    private val context: Context,
    private val focusDao: FocusDao
) {
    private val packageManager: PackageManager = context.packageManager
    private val myPackageName = context.packageName

    val restrictedAppsFlow: Flow<List<AppRestrictionEntity>> = focusDao.getRestrictedAppsFlow()

    suspend fun getInstalledApps(): List<InstalledAppItem> = withContext(Dispatchers.IO) {
        val existingInDb = focusDao.getAllAppRestrictions()
        val dbRestrictions = existingInDb.associateBy { it.packageName }
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = packageManager.queryIntentActivities(mainIntent, 0)
        val installedApps = mutableListOf<InstalledAppItem>()
        val seenPackages = mutableSetOf<String>()
        val newEntitiesToSeed = mutableListOf<AppRestrictionEntity>()

        for (resolveInfo in resolveInfos) {
            val pkg = resolveInfo.activityInfo.packageName
            if (pkg == myPackageName || seenPackages.contains(pkg)) continue
            seenPackages.add(pkg)

            val appName = try {
                resolveInfo.loadLabel(packageManager).toString()
            } catch (e: Exception) {
                pkg
            }

            val appInfo = try {
                packageManager.getApplicationInfo(pkg, 0)
            } catch (e: Exception) {
                null
            }

            val isSystem = appInfo?.let { (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0 } ?: false
            val isEssential = isEssentialPackage(pkg, appName)
            val category = categorizeApp(pkg, appName, appInfo)

            val dbEntry = dbRestrictions[pkg]
            val isRestricted: Boolean
            val isStudyAllowed: Boolean

            if (dbEntry != null) {
                isRestricted = dbEntry.isRestricted
                isStudyAllowed = dbEntry.isStudyAllowed
            } else {
                // Default recommendation: Restrict known social/entertainment/game apps (like YouTube, Instagram, Facebook), leave essentials unblocked
                isRestricted = !isEssential && (category == AppCategory.SOCIAL || category == AppCategory.GAMES || category == AppCategory.ENTERTAINMENT || pkg.contains("youtube"))
                isStudyAllowed = category == AppCategory.PRODUCTIVITY
                // Queue for database seeding
                newEntitiesToSeed.add(
                    AppRestrictionEntity(
                        packageName = pkg,
                        appName = appName,
                        isRestricted = isRestricted,
                        isStudyAllowed = isStudyAllowed,
                        category = category.name
                    )
                )
            }

            installedApps.add(
                InstalledAppItem(
                    packageName = pkg,
                    appName = appName,
                    category = category,
                    isRestricted = isRestricted,
                    isStudyAllowed = isStudyAllowed,
                    isEssential = isEssential,
                    isSystemApp = isSystem
                )
            )
        }

        if (newEntitiesToSeed.isNotEmpty()) {
            focusDao.insertOrUpdateAppRestrictions(newEntitiesToSeed)
        }

        // Sync with active Accessibility Service
        val allRestricted = focusDao.getRestrictedApps().map { it.packageName }.toSet()
        val allStudyAllowed = focusDao.getStudyAllowedApps().map { it.packageName }.toSet()
        com.example.service.FocusAccessibilityService.updateRestrictedPackages(allRestricted, allStudyAllowed)

        // Sort: Recommended distractions first, then alphabetically
        installedApps.sortedWith(
            compareBy<InstalledAppItem> { it.isEssential }
                .thenByDescending { it.isRestricted }
                .thenBy { it.appName.lowercase() }
        )
    }

    suspend fun updateAppRestriction(packageName: String, appName: String, isRestricted: Boolean, isStudyAllowed: Boolean, category: String) = withContext(Dispatchers.IO) {
        focusDao.insertOrUpdateAppRestriction(
            AppRestrictionEntity(
                packageName = packageName,
                appName = appName,
                isRestricted = isRestricted,
                isStudyAllowed = isStudyAllowed,
                category = category
            )
        )
        val allRestricted = focusDao.getRestrictedApps().map { it.packageName }.toSet()
        val allStudyAllowed = focusDao.getStudyAllowedApps().map { it.packageName }.toSet()
        com.example.service.FocusAccessibilityService.updateRestrictedPackages(allRestricted, allStudyAllowed)
    }

    suspend fun setAllRestricted(restricted: Boolean, apps: List<InstalledAppItem>) = withContext(Dispatchers.IO) {
        val updates = apps.filter { !it.isEssential || !restricted }.map { app ->
            AppRestrictionEntity(
                packageName = app.packageName,
                appName = app.appName,
                isRestricted = if (app.isEssential) false else restricted,
                isStudyAllowed = app.isStudyAllowed,
                category = app.category.name
            )
        }
        focusDao.insertOrUpdateAppRestrictions(updates)
        val allRestricted = focusDao.getRestrictedApps().map { it.packageName }.toSet()
        val allStudyAllowed = focusDao.getStudyAllowedApps().map { it.packageName }.toSet()
        com.example.service.FocusAccessibilityService.updateRestrictedPackages(allRestricted, allStudyAllowed)
    }

    suspend fun getRestrictedPackageNames(): Set<String> = withContext(Dispatchers.IO) {
        val existing = focusDao.getRestrictedApps()
        val result = if (existing.isNotEmpty()) {
            existing.map { it.packageName }.toSet()
        } else {
            getInstalledApps()
            focusDao.getRestrictedApps().map { it.packageName }.toSet()
        }
        com.example.service.FocusAccessibilityService.updateRestrictedPackages(result)
        result
    }

    suspend fun getStudyAllowedPackageNames(): Set<String> = withContext(Dispatchers.IO) {
        focusDao.getStudyAllowedApps().map { it.packageName }.toSet()
    }

    fun isEssentialPackage(packageName: String, appName: String): Boolean {
        val lowerPkg = packageName.lowercase()
        val lowerName = appName.lowercase()

        // Absolute essentials that should NEVER lock user out of phone calls, emergency, or settings recovery
        if (lowerPkg.contains("dialer") || lowerPkg.contains("telecom") || lowerPkg.contains("incallui") ||
            lowerPkg.contains("contacts") || lowerPkg.contains("settings") || lowerPkg.contains("systemui") ||
            lowerPkg.contains("launcher") || lowerPkg.contains("emergency") || lowerPkg.contains("packageinstaller") ||
            lowerPkg.contains("permissioncontroller") || lowerPkg.contains("googlequicksearchbox")
        ) {
            return true
        }

        if (lowerName.contains("phone") || lowerName.contains("emergency") || lowerName.contains("settings") || lowerName.contains("contacts")) {
            return true
        }

        return false
    }

    fun categorizeApp(packageName: String, appName: String, appInfo: ApplicationInfo?): AppCategory {
        val lowerPkg = packageName.lowercase()
        val lowerName = appName.lowercase()

        if (lowerPkg.contains("youtube") || lowerPkg.contains("netflix") || lowerPkg.contains("twitch") ||
            lowerPkg.contains("spotify") || lowerPkg.contains("disney") || lowerPkg.contains("primevideo") ||
            lowerPkg.contains("hulu") || lowerPkg.contains("tiktok")
        ) {
            return AppCategory.ENTERTAINMENT
        }

        if (lowerPkg.contains("instagram") || lowerPkg.contains("facebook") || lowerPkg.contains("twitter") ||
            lowerPkg.contains("reddit") || lowerPkg.contains("snapchat") || lowerPkg.contains("threads") ||
            lowerPkg.contains("x.android") || lowerPkg.contains("pinterest")
        ) {
            return AppCategory.SOCIAL
        }

        if (lowerPkg.contains("whatsapp") || lowerPkg.contains("telegram") || lowerPkg.contains("messenger") ||
            lowerPkg.contains("signal") || lowerPkg.contains("discord") || lowerPkg.contains("messages") ||
            lowerPkg.contains("sms")
        ) {
            return AppCategory.COMMUNICATION
        }

        if (lowerPkg.contains("game") || lowerPkg.contains("clash") || lowerPkg.contains("roblox") ||
            lowerPkg.contains("candy") || lowerPkg.contains("pubg") || lowerPkg.contains("minecraft")
        ) {
            return AppCategory.GAMES
        }

        if (lowerPkg.contains("pdf") || lowerPkg.contains("calc") || lowerPkg.contains("note") ||
            lowerPkg.contains("doc") || lowerPkg.contains("drive") || lowerPkg.contains("classroom") ||
            lowerPkg.contains("canvas") || lowerPkg.contains("duolingo") || lowerPkg.contains("anki") ||
            lowerPkg.contains("dictionary") || lowerPkg.contains("book") || lowerName.contains("calculator") ||
            lowerName.contains("notes") || lowerName.contains("pdf")
        ) {
            return AppCategory.PRODUCTIVITY
        }

        return AppCategory.OTHER
    }
}
