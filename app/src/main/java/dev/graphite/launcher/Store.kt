package dev.graphite.launcher

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** Everything the launcher remembers, kept in SharedPreferences and exposed as flows. */
class Store(context: Context) {
    private val sp = context.getSharedPreferences("graphite", Context.MODE_PRIVATE)

    val settings = MutableStateFlow(loadSettings())
    val dock = MutableStateFlow(loadList(KEY_DOCK))
    val pinned = MutableStateFlow(loadList(KEY_PINNED))
    val hidden = MutableStateFlow(loadList(KEY_HIDDEN).toSet())
    val overrides = MutableStateFlow(loadOverrides())
    val stats = MutableStateFlow(loadStats())
    val widgets = MutableStateFlow(WidgetLayout.decode(sp.getString(KEY_WIDGETS, null).orEmpty()))

    val dockSeeded: Boolean get() = sp.getBoolean(KEY_SEEDED, false)

    fun updateSettings(transform: (Settings) -> Settings) {
        val s = transform(settings.value)
        settings.value = s
        sp.edit()
            .putBoolean("useWallpaper", s.useWallpaper)
            .putBoolean("showLabels", s.showLabels)
            .putInt("columns", s.columns)
            .putString("iconSize", s.iconSize.name)
            .putString("shape", s.shape.name)
            .putString("accent", s.accent.name)
            .putBoolean("showSuggestions", s.showSuggestions)
            .putBoolean("groupDrawer", s.groupDrawer)
            .apply()
    }

    fun setDock(keys: List<String>, seeded: Boolean = false) {
        dock.value = keys
        val editor = sp.edit().putString(KEY_DOCK, JSONArray(keys).toString())
        if (seeded) editor.putBoolean(KEY_SEEDED, true)
        editor.apply()
    }

    fun setPinned(keys: List<String>) {
        pinned.value = keys
        sp.edit().putString(KEY_PINNED, JSONArray(keys).toString()).apply()
    }

    fun setWidgets(list: List<WidgetEntry>) {
        widgets.value = list
        sp.edit().putString(KEY_WIDGETS, WidgetLayout.encode(list)).apply()
    }

    fun setHidden(key: String, hide: Boolean) {
        val next = if (hide) hidden.value + key else hidden.value - key
        hidden.value = next
        sp.edit().putString(KEY_HIDDEN, JSONArray(next.toList()).toString()).apply()
    }

    fun setCategory(key: String, category: Category?) {
        val next = if (category == null) overrides.value - key else overrides.value + (key to category)
        overrides.value = next
        val json = JSONObject()
        next.forEach { (k, v) -> json.put(k, v.name) }
        sp.edit().putString(KEY_OVERRIDES, json.toString()).apply()
    }

    fun recordLaunch(key: String) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val next = stats.value + (key to Suggest.record(stats.value[key], hour, System.currentTimeMillis()))
        stats.value = next
        val json = JSONObject()
        next.forEach { (k, s) ->
            json.put(k, JSONArray().apply { put(s.total); put(s.last); s.buckets.forEach { put(it) } })
        }
        sp.edit().putString(KEY_STATS, json.toString()).apply()
    }

    private fun loadSettings(): Settings {
        val d = Settings()
        return Settings(
            useWallpaper = sp.getBoolean("useWallpaper", d.useWallpaper),
            showLabels = sp.getBoolean("showLabels", d.showLabels),
            columns = sp.getInt("columns", d.columns).coerceIn(HomeLayout.MIN_COLUMNS, HomeLayout.MAX_COLUMNS),
            iconSize = enumOr(sp.getString("iconSize", null), d.iconSize),
            shape = enumOr(sp.getString("shape", null), d.shape),
            accent = enumOr(sp.getString("accent", null), d.accent),
            showSuggestions = sp.getBoolean("showSuggestions", d.showSuggestions),
            groupDrawer = sp.getBoolean("groupDrawer", d.groupDrawer),
        )
    }

    private fun loadList(key: String): List<String> {
        val raw = sp.getString(key, null) ?: return emptyList()
        val arr = JSONArray(raw)
        return List(arr.length()) { arr.getString(it) }
    }

    private fun loadOverrides(): Map<String, Category> {
        val raw = sp.getString(KEY_OVERRIDES, null) ?: return emptyMap()
        val json = JSONObject(raw)
        val out = HashMap<String, Category>()
        for (k in json.keys()) {
            Category.entries.firstOrNull { it.name == json.getString(k) }?.let { out[k] = it }
        }
        return out
    }

    private fun loadStats(): Map<String, LaunchStat> {
        val raw = sp.getString(KEY_STATS, null) ?: return emptyMap()
        val json = JSONObject(raw)
        val out = HashMap<String, LaunchStat>()
        for (k in json.keys()) {
            val a = json.getJSONArray(k)
            out[k] = LaunchStat(
                total = a.getInt(0),
                last = a.getLong(1),
                buckets = List(Suggest.BUCKETS) { i -> a.optInt(i + 2, 0) },
            )
        }
        return out
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: fallback

    private companion object {
        const val KEY_DOCK = "dock"
        const val KEY_PINNED = "pinned"
        const val KEY_HIDDEN = "hidden"
        const val KEY_OVERRIDES = "overrides"
        const val KEY_STATS = "stats"
        const val KEY_SEEDED = "dockSeeded"
        const val KEY_WIDGETS = "widgets"
    }
}
