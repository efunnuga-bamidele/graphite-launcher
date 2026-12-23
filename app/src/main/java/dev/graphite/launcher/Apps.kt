package dev.graphite.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Loads every launchable app (all profiles) and keeps the list fresh as packages change. */
class AppRepository(private val context: Context, private val scope: CoroutineScope) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)

    val apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val loaded = MutableStateFlow(false)

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)
        override fun onPackagesAvailable(names: Array<out String>, user: UserHandle, replacing: Boolean) =
            names.forEach(::changed)

        override fun onPackagesUnavailable(names: Array<out String>, user: UserHandle, replacing: Boolean) =
            names.forEach(::changed)
    }

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        reload()
    }

    fun close() = launcherApps.unregisterCallback(callback)

    private fun changed(packageName: String) {
        IconCache.evict(packageName)
        reload()
    }

    fun reload() {
        scope.launch(Dispatchers.IO) {
            val me = Process.myUserHandle()
            val list = ArrayList<AppEntry>()
            for (user in userManager.userProfiles) {
                val suffix = if (user == me) "" else "#" + userManager.getSerialNumberForUser(user)
                for (info in launcherApps.getActivityList(null, user)) {
                    if (info.componentName.packageName == context.packageName) continue
                    list += entry(info, suffix)
                }
            }
            list.sortBy { it.label.lowercase() }
            apps.value = list
            loaded.value = true
        }
    }

    private fun entry(info: LauncherActivityInfo, suffix: String): AppEntry {
        val ai = info.applicationInfo
        val label = info.label?.toString()?.trim().orEmpty().ifEmpty { info.componentName.packageName }
        val isSystem = ai.flags and ApplicationInfo.FLAG_SYSTEM != 0
        @Suppress("DEPRECATION")
        val isGame = ai.flags and ApplicationInfo.FLAG_IS_GAME != 0
        return AppEntry(
            key = info.componentName.flattenToShortString() + suffix,
            info = info,
            label = label,
            category = Categorizer.categorize(ai.packageName, label, ai.category, isGame, isSystem),
            isSystem = isSystem,
        )
    }

    /** App shortcuts ("New message", "Incognito tab"…). Only granted to the default launcher. */
    fun shortcuts(app: AppEntry): List<ShortcutInfo> {
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        val query = LauncherApps.ShortcutQuery()
            .setPackage(app.packageName)
            .setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST,
            )
        return launcherApps.getShortcuts(query, app.user).orEmpty()
            .filter { it.isEnabled }
            .sortedBy { it.rank }
            .take(4)
    }

    fun startShortcut(shortcut: ShortcutInfo) = launcherApps.startShortcut(shortcut, null, null)

    /** Packages that handle calls, messages, the web and the camera, for a sensible first dock. */
    fun defaultDockPackages(): List<String> {
        val pm = context.packageManager
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        )
        return intents.mapNotNull { intent ->
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
                ?.takeIf { it != "android" }
        }.distinct()
    }
}
