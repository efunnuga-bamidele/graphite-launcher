package dev.graphite.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class CategorizerTest {
    private fun cat(pkg: String, label: String = "", platform: Int = -1, game: Boolean = false, system: Boolean = false) =
        Categorizer.categorize(pkg, label, platform, game, system)

    @Test
    fun knownPackagesWinOverEverythingElse() {
        // WhatsApp declares itself "social" to the platform; the table says communication.
        assertEquals(Category.COMMUNICATION, cat("com.whatsapp", "WhatsApp", platform = 4))
        assertEquals(Category.SYSTEM, cat("com.android.settings", "Settings", system = true))
        assertEquals(Category.PHOTOGRAPHY, cat("com.miui.gallery", "Gallery", system = true))
        assertEquals(Category.PRODUCTIVITY, cat("com.android.chrome", "Chrome"))
    }

    @Test
    fun declaredPlatformCategoryIsUsed() {
        assertEquals(Category.GAMES, cat("com.example.unknown", "Thing", platform = 0))
        assertEquals(Category.GAMES, cat("com.example.unknown", "Thing", game = true))
        assertEquals(Category.ENTERTAINMENT, cat("com.example.unknown", "Thing", platform = 1))
        assertEquals(Category.TRAVEL, cat("com.example.unknown", "Thing", platform = 6))
    }

    @Test
    fun keywordsInPackageOrLabel() {
        assertEquals(Category.FINANCE, cat("ng.example.app", "First Bank Mobile"))
        assertEquals(Category.SOCIAL, cat("com.facebook.pages.app", "Pages"))
        assertEquals(Category.TRAVEL, cat("com.example.taxi", "City Taxi"))
        assertEquals(Category.TOOLS, cat("com.example.calculator", "Calc"))
        assertEquals(Category.READING, cat("com.example.reader", "Daily News"))
    }

    @Test
    fun earlierRulesWinWhenWordsOverlap() {
        // "facebook" contains "book" and "booking" contains "book": neither is a reading app.
        assertEquals(Category.SOCIAL, cat("com.facebook.unknown", "Facebook Thing"))
        assertEquals(Category.TRAVEL, cat("com.example.hotelbooking", "Stay"))
    }

    @Test
    fun productivityOnlyAsALastResort() {
        assertEquals(Category.FINANCE, cat("com.example.bank", "My Bank", platform = 7))
        assertEquals(Category.PRODUCTIVITY, cat("com.example.zzz", "Zzz", platform = 7))
    }

    @Test
    fun fallbacks() {
        assertEquals(Category.SYSTEM, cat("com.vendor.zzz", "Zzz", system = true))
        assertEquals(Category.TOOLS, cat("com.vendor.zzz", "Zzz"))
    }
}
