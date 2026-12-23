package dev.graphite.launcher

import android.app.ActivityOptions
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.graphite.launcher.ui.LauncherRoot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        setContent { LauncherRoot(vm) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home pressed while the launcher is already in front: return to the home page.
        if (intent.hasCategory(Intent.CATEGORY_HOME)) vm.goHome()
    }
}

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    val store = Store(app)
    val repo = AppRepository(app, viewModelScope)
    private val launcherApps = app.getSystemService(LauncherApps::class.java)

    /** Every app with the user's category choices applied, including hidden ones. */
    val allApps: StateFlow<List<AppEntry>> =
        combine(repo.apps, store.overrides) { apps, overrides ->
            if (overrides.isEmpty()) apps else apps.map { a -> overrides[a.key]?.let { a.copy(category = it) } ?: a }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val apps: StateFlow<List<AppEntry>> =
        combine(allApps, store.hidden) { apps, hidden ->
            if (hidden.isEmpty()) apps else apps.filter { it.key !in hidden }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Bumped each time Home is pressed so the UI can close whatever is open. */
    val homeSignal = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            repo.loaded.first { it }
            if (!store.dockSeeded) {
                val byPackage = repo.apps.value.groupBy { it.packageName }
                val keys = repo.defaultDockPackages().mapNotNull { byPackage[it]?.firstOrNull()?.key }
                store.setDock(keys.take(DOCK_MAX), seeded = true)
            }
        }
    }

    override fun onCleared() = repo.close()

    fun goHome() {
        homeSignal.value++
    }

    fun launch(app: AppEntry, view: View, bounds: Rect?) {
        val options = bounds?.let {
            ActivityOptions.makeScaleUpAnimation(view, it.left, it.top, it.width(), it.height()).toBundle()
        }
        try {
            launcherApps.startMainActivity(app.component, app.user, bounds, options)
            store.recordLaunch(app.key)
        } catch (e: Exception) {
            // The app can be uninstalled or disabled between listing and tapping.
            toast("Couldn't open ${app.label}")
            repo.reload()
        }
    }

    fun appInfo(app: AppEntry) = launcherApps.startAppDetailsActivity(app.component, app.user, null, null)

    fun uninstall(app: AppEntry) = start(
        Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
            .putExtra(Intent.EXTRA_USER, app.user),
    )

    fun start(intent: Intent) {
        try {
            getApplication<Application>().startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            toast("No app on this phone can do that")
        }
    }

    fun toggleDock(app: AppEntry, currentDockSize: Int) {
        val dock = store.dock.value
        when {
            app.key in dock -> store.setDock(dock - app.key)
            currentDockSize >= DOCK_MAX -> toast("The dock holds $DOCK_MAX apps. Remove one first.")
            else -> store.setDock(dock + app.key)
        }
    }

    fun togglePinned(app: AppEntry) {
        val pinned = store.pinned.value
        store.setPinned(if (app.key in pinned) pinned - app.key else pinned + app.key)
    }

    /** Shifts an app one place left or right within the dock or the pinned grid. */
    fun move(app: AppEntry, delta: Int) {
        fun shifted(list: List<String>): List<String>? {
            val from = list.indexOf(app.key)
            val to = from + delta
            if (from < 0 || to !in list.indices) return null
            return list.toMutableList().apply { add(to, removeAt(from)) }
        }
        shifted(store.dock.value)?.let { store.setDock(it) }
        shifted(store.pinned.value)?.let { store.setPinned(it) }
    }

    /** Drops [key] into the place [anchorKey] holds, in the dock or the pinned grid. */
    fun reorder(inDock: Boolean, key: String, anchorKey: String) {
        if (inDock) {
            store.setDock(Reorder.moveKey(store.dock.value, key, anchorKey))
        } else {
            store.setPinned(Reorder.moveKey(store.pinned.value, key, anchorKey))
        }
    }

    private fun toast(text: String) = Toast.makeText(getApplication(), text, Toast.LENGTH_SHORT).show()

    companion object {
        const val DOCK_MAX = 5
    }
}
