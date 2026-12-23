package dev.graphite.launcher

import android.app.ActivityOptions
import android.app.Application
import android.appwidget.AppWidgetProviderInfo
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
import androidx.activity.result.contract.ActivityResultContracts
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
        setContent { LauncherRoot(vm, onAddWidget = { info -> advance(vm.beginAddWidget(info)) }) }
    }

    override fun onStart() {
        super.onStart()
        vm.widgetHost.startListening()
    }

    override fun onStop() {
        vm.widgetHost.stopListening()
        super.onStop()
    }

    // The system "allow Graphite to add widgets" dialog.
    private val widgetPermission =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            advance(vm.onWidgetPermission(result.resultCode == RESULT_OK))
        }

    /** Carries out whatever the add-widget flow needs from the activity next. */
    private fun advance(step: WidgetStep) {
        when (step) {
            is WidgetStep.AskPermission -> try {
                widgetPermission.launch(step.intent)
            } catch (e: ActivityNotFoundException) {
                vm.onWidgetSetup(false)
            }
            is WidgetStep.Setup -> try {
                vm.widgetHost.startSetup(this, step.id, REQUEST_WIDGET_SETUP)
            } catch (e: RuntimeException) {
                // The setup screen is missing or not open to other apps.
                vm.onWidgetSetup(false)
            }
            WidgetStep.Done -> Unit
        }
    }

    // AppWidgetHost can only report a setup result through this older callback.
    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_WIDGET_SETUP) vm.onWidgetSetup(resultCode == RESULT_OK)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home pressed while the launcher is already in front: return to the home page.
        if (intent.hasCategory(Intent.CATEGORY_HOME)) vm.goHome()
    }

    private companion object {
        const val REQUEST_WIDGET_SETUP = 4101
    }
}

/** What the activity has to do next while a widget is being added. */
sealed interface WidgetStep {
    data object Done : WidgetStep
    class AskPermission(val intent: Intent) : WidgetStep
    class Setup(val id: Int) : WidgetStep
}

class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    val store = Store(app)
    val widgetHost = WidgetController(app)

    // The widget being added, between reserving its id and it landing on the home screen.
    private var pendingWidget: Pair<Int, AppWidgetProviderInfo>? = null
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

    /** Starts adding a widget: reserves an id and binds it, asking the user first if Android requires. */
    fun beginAddWidget(info: AppWidgetProviderInfo): WidgetStep {
        abandonPendingWidget()
        val id = widgetHost.allocateId()
        pendingWidget = id to info
        return if (widgetHost.bind(id, info)) afterBind() else WidgetStep.AskPermission(widgetHost.permissionIntent(id, info))
    }

    fun onWidgetPermission(granted: Boolean): WidgetStep {
        if (!granted) {
            abandonPendingWidget()
            return WidgetStep.Done
        }
        return afterBind()
    }

    private fun afterBind(): WidgetStep {
        val (id, info) = pendingWidget ?: return WidgetStep.Done
        if (widgetHost.needsSetup(info)) return WidgetStep.Setup(id)
        placePendingWidget()
        return WidgetStep.Done
    }

    /** Called when the widget's own setup screen closes, or could not be opened. */
    fun onWidgetSetup(completed: Boolean) {
        if (completed) placePendingWidget() else abandonPendingWidget()
    }

    private fun placePendingWidget() {
        val (id, info) = pendingWidget ?: return
        pendingWidget = null
        val density = getApplication<Application>().resources.displayMetrics.density
        val rows = WidgetLayout.defaultRows((info.minHeight / density).toInt())
        store.setWidgets(store.widgets.value + WidgetEntry(id, info.provider.flattenToString(), rows))
    }

    private fun abandonPendingWidget() {
        val (id, _) = pendingWidget ?: return
        pendingWidget = null
        widgetHost.delete(id)
    }

    fun removeWidget(id: Int) {
        widgetHost.delete(id)
        store.setWidgets(store.widgets.value.filterNot { it.id == id })
    }

    fun resizeWidget(id: Int, delta: Int) {
        store.setWidgets(store.widgets.value.map { if (it.id == id) WidgetLayout.resized(it, delta) else it })
    }

    fun moveWidget(id: Int, delta: Int) {
        val list = store.widgets.value
        val from = list.indexOfFirst { it.id == id }
        store.setWidgets(Reorder.move(list, from, from + delta))
    }

    private fun toast(text: String) = Toast.makeText(getApplication(), text, Toast.LENGTH_SHORT).show()

    companion object {
        const val DOCK_MAX = 5
    }
}
