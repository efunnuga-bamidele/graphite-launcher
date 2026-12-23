package dev.graphite.launcher

import android.content.ComponentName
import android.content.pm.LauncherActivityInfo
import android.os.UserHandle

/** App groups shown in the drawer, in display order. */
enum class Category(val title: String) {
    COMMUNICATION("Communication"),
    SOCIAL("Social"),
    PRODUCTIVITY("Productivity"),
    ENTERTAINMENT("Entertainment"),
    PHOTOGRAPHY("Photos & Camera"),
    GAMES("Games"),
    FINANCE("Finance"),
    SHOPPING("Shopping & Food"),
    TRAVEL("Travel & Maps"),
    LIFESTYLE("Health & Lifestyle"),
    READING("News & Reading"),
    TOOLS("Tools"),
    SYSTEM("System"),
}

enum class IconShape(val title: String) {
    SQUIRCLE("Squircle"),
    ROUNDED("Rounded"),
    CIRCLE("Circle"),
}

/** Icon edge length in dp, before [HomeLayout] caps it for dense grids. */
enum class IconSize(val title: String, val dp: Int) {
    SMALL("Small", 44),
    MEDIUM("Medium", 48),
    LARGE("Large", 56),
}

enum class Accent(val title: String, val argb: Long) {
    AZURE("Azure", 0xFF3D8BFF),
    MINT("Mint", 0xFF22D3A0),
    AMBER("Amber", 0xFFFFB020),
    CORAL("Coral", 0xFFFF5A5F),
    VIOLET("Violet", 0xFF9B7BFF),
    ICE("Ice", 0xFFE6ECF2),
}

data class Settings(
    val useWallpaper: Boolean = true,
    val showLabels: Boolean = true,
    val columns: Int = 4,
    val iconSize: IconSize = IconSize.MEDIUM,
    val shape: IconShape = IconShape.SQUIRCLE,
    val accent: Accent = Accent.AZURE,
    val showSuggestions: Boolean = true,
    val groupDrawer: Boolean = true,
)

/** One launchable activity. [key] is stable across restarts and unique per profile. */
data class AppEntry(
    val key: String,
    val info: LauncherActivityInfo,
    val label: String,
    val category: Category,
    val isSystem: Boolean,
) {
    val component: ComponentName get() = info.componentName
    val packageName: String get() = info.componentName.packageName
    val user: UserHandle get() = info.user
}
