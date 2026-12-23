package dev.graphite.launcher

import android.app.Activity
import android.app.ActivityOptions
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.util.Log

/** A widget that an installed app offers, ready to show in the picker. */
class WidgetChoice(
    val info: AppWidgetProviderInfo,
    val label: String,
    val appLabel: String,
    val minHeightDp: Int,
)

/**
 * The launcher's side of Android's widget system: it lists what apps offer, reserves ids,
 * asks for permission to bind, and creates the views that draw each widget.
 */
class WidgetController(private val context: Context) {
    private val manager: AppWidgetManager? = AppWidgetManager.getInstance(context)
    private val host = AppWidgetHost(context, HOST_ID)
    private var listening = false

    /** Widgets only receive updates while the host is listening. Called from onStart. */
    fun startListening() {
        if (listening) return
        try {
            host.startListening()
            listening = true
        } catch (e: RuntimeException) {
            // Seen on some builds when the widget service is still starting; widgets stay static.
            Log.w(TAG, "Could not start listening for widget updates", e)
        }
    }

    fun stopListening() {
        if (!listening) return
        try {
            host.stopListening()
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not stop listening for widget updates", e)
        }
        listening = false
    }

    /** Every widget offered by apps in this profile, sorted by app then widget name. */
    fun choices(): List<WidgetChoice> {
        val manager = manager ?: return emptyList()
        val pm = context.packageManager
        val density = context.resources.displayMetrics.density
        return manager.getInstalledProvidersForProfile(Process.myUserHandle())
            .map { info ->
                val appLabel = try {
                    pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
                } catch (e: Exception) {
                    info.provider.packageName
                }
                WidgetChoice(
                    info = info,
                    label = info.loadLabel(pm) ?: appLabel,
                    appLabel = appLabel,
                    minHeightDp = (info.minHeight / density).toInt(),
                )
            }
            .sortedWith(compareBy({ it.appLabel.lowercase() }, { it.label.lowercase() }))
    }

    fun allocateId(): Int = host.allocateAppWidgetId()

    /** True when the system lets this launcher bind the widget without asking the user. */
    fun bind(id: Int, info: AppWidgetProviderInfo): Boolean = try {
        manager?.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null) == true
    } catch (e: RuntimeException) {
        Log.w(TAG, "Binding widget $id failed", e)
        false
    }

    /** The system dialog that asks the user to let this launcher add widgets. */
    fun permissionIntent(id: Int, info: AppWidgetProviderInfo): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)

    /** Whether the widget has a setup screen that must run before it can be shown. */
    fun needsSetup(info: AppWidgetProviderInfo): Boolean {
        if (info.configure == null) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val optional = AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL or
                AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE
            if (info.widgetFeatures and optional == optional) return false
        }
        return true
    }

    /** Opens the widget's own setup screen. The result arrives in the activity's onActivityResult. */
    fun startSetup(activity: Activity, id: Int, requestCode: Int) {
        // From Android 14 the system blocks this launch unless the caller opts in explicitly.
        val options = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                .toBundle()
        } else {
            null
        }
        host.startAppWidgetConfigureActivityForResult(activity, id, 0, requestCode, options)
    }

    fun info(id: Int): AppWidgetProviderInfo? = manager?.getAppWidgetInfo(id)

    fun label(id: Int): String? = info(id)?.loadLabel(context.packageManager)

    /** The view that draws widget [id], or null when its app has been removed. */
    fun createView(viewContext: Context, id: Int): AppWidgetHostView? {
        val info = info(id) ?: return null
        return try {
            host.createView(viewContext, id, info)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not create a view for widget $id", e)
            null
        }
    }

    /** Tells the widget how much room it has, so it can pick the right layout. Sizes in dp. */
    @Suppress("DEPRECATION")
    fun resize(view: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        val size = widthDp to heightDp
        if (view.tag == size) return
        view.tag = size
        try {
            view.updateAppWidgetSize(Bundle(), widthDp, heightDp, widthDp, heightDp)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not pass the size to a widget", e)
        }
    }

    /** Releases the id so the widget's app stops updating it. */
    fun delete(id: Int) {
        try {
            host.deleteAppWidgetId(id)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not release widget $id", e)
        }
    }

    private companion object {
        const val TAG = "GraphiteWidgets"
        const val HOST_ID = 0x47524150 // "GRAP"
    }
}
