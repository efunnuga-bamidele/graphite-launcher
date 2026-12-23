package dev.graphite.launcher

import dev.graphite.launcher.Category.COMMUNICATION
import dev.graphite.launcher.Category.ENTERTAINMENT
import dev.graphite.launcher.Category.FINANCE
import dev.graphite.launcher.Category.GAMES
import dev.graphite.launcher.Category.LIFESTYLE
import dev.graphite.launcher.Category.PHOTOGRAPHY
import dev.graphite.launcher.Category.PRODUCTIVITY
import dev.graphite.launcher.Category.READING
import dev.graphite.launcher.Category.SHOPPING
import dev.graphite.launcher.Category.SOCIAL
import dev.graphite.launcher.Category.SYSTEM
import dev.graphite.launcher.Category.TOOLS
import dev.graphite.launcher.Category.TRAVEL

/**
 * Sorts an app into a [Category]. Pure Kotlin so it can be unit tested.
 *
 * Order of evidence: a table of well-known packages, then the category the
 * developer declared in the manifest, then keywords in the package name and
 * label, then whether it is a preinstalled system app.
 */
object Categorizer {

    // Values of android.content.pm.ApplicationInfo.category.
    const val PLATFORM_UNDEFINED = -1
    private const val PLATFORM_GAME = 0
    private const val PLATFORM_AUDIO = 1
    private const val PLATFORM_VIDEO = 2
    private const val PLATFORM_IMAGE = 3
    private const val PLATFORM_SOCIAL = 4
    private const val PLATFORM_NEWS = 5
    private const val PLATFORM_MAPS = 6
    private const val PLATFORM_PRODUCTIVITY = 7

    private val known: Map<String, Category> = buildMap {
        fun put(c: Category, vararg pkgs: String) = pkgs.forEach { put(it, c) }
        put(
            COMMUNICATION,
            "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "org.thoughtcrime.securesms",
            "com.google.android.apps.messaging", "com.google.android.dialer", "com.google.android.contacts",
            "com.google.android.gm", "com.microsoft.office.outlook", "com.android.mms", "com.android.contacts",
            "com.android.dialer", "com.truecaller", "com.discord", "com.Slack", "com.microsoft.teams",
            "us.zoom.videomeetings", "com.google.android.apps.tachyon", "com.google.android.apps.meetings",
            "com.skype.raider", "com.viber.voip", "com.facebook.orca", "com.facebook.mlite",
            "com.imo.android.imoim", "jp.naver.line.android", "com.tencent.mm", "ch.protonmail.android",
            "com.yahoo.mobile.client.android.mail", "com.android.phone",
        )
        put(
            SOCIAL,
            "com.facebook.katana", "com.facebook.lite", "com.instagram.android", "com.instagram.barcelona",
            "com.instagram.lite", "com.twitter.android", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
            "com.snapchat.android", "com.linkedin.android", "com.reddit.frontpage", "com.pinterest",
            "com.tumblr", "org.joinmastodon.android", "xyz.blueskyweb.app", "com.bereal.ft",
        )
        put(
            PRODUCTIVITY,
            "com.android.chrome", "org.mozilla.firefox", "com.brave.browser", "com.microsoft.emmx",
            "com.opera.browser", "com.opera.mini.native", "com.mi.globalbrowser", "com.duckduckgo.mobile.android",
            "com.google.android.apps.docs", "com.google.android.apps.docs.editors.docs",
            "com.google.android.apps.docs.editors.sheets", "com.google.android.apps.docs.editors.slides",
            "com.google.android.keep", "com.google.android.calendar", "com.google.android.apps.tasks",
            "com.microsoft.office.word", "com.microsoft.office.excel", "com.microsoft.office.powerpoint",
            "com.microsoft.office.officehubrow", "notion.id", "com.todoist", "com.evernote",
            "com.dropbox.android", "com.microsoft.skydrive", "com.adobe.reader",
            "com.google.android.googlequicksearchbox", "com.openai.chatgpt", "com.anthropic.claude",
            "com.google.android.apps.bard", "com.github.android", "com.trello", "com.miui.notes",
            "com.xiaomi.calendar", "com.android.calendar", "md.obsidian", "com.canva.editor",
            "com.android.browser",
        )
        put(
            ENTERTAINMENT,
            "com.google.android.youtube", "com.google.android.apps.youtube.music", "com.spotify.music",
            "com.netflix.mediaclient", "com.amazon.avod.thirdpartyclient", "com.disney.disneyplus",
            "com.apple.android.music", "com.audiomack", "com.afmobi.boomplayer", "deezer.android.app",
            "com.soundcloud.android", "tv.twitch.android.app", "org.videolan.vlc", "com.mxtech.videoplayer.ad",
            "com.miui.player", "com.miui.videoplayer", "com.miui.video", "com.miui.fm", "com.shazam.android",
            "com.showmax.app", "com.dstv.now.android", "com.google.android.videos",
            "com.google.android.apps.podcasts", "com.google.android.apps.youtube.kids",
        )
        put(
            PHOTOGRAPHY,
            "com.android.camera", "com.miui.gallery", "com.google.android.apps.photos",
            "com.google.android.GoogleCamera", "com.miui.mediaeditor", "com.adobe.lrmobile",
            "com.niksoftware.snapseed", "com.picsart.studio", "com.lemon.lvoverseas",
            "com.camerasideas.instashot", "com.vsco.cam", "com.android.camera2",
        )
        put(
            FINANCE,
            "com.paypal.android.p2pmobile", "com.google.android.apps.walletnfcrel",
            "com.google.android.apps.nbu.paisa.user", "com.binance.dev", "com.coinbase.android",
            "com.revolut.revolut", "com.transferwise.android", "team.opay.pay", "com.transsnet.palmpay",
            "com.kudabank.app", "com.moniepoint.personal", "com.bybit.app", "com.chippercash",
        )
        put(
            SHOPPING,
            "com.amazon.mShop.android.shopping", "com.jumia.android", "com.alibaba.aliexpresshd",
            "com.ebay.mobile", "com.zzkko", "com.einnovation.temu", "com.ubercab.eats",
            "com.mi.global.shop", "com.xiaomi.shop", "com.chowdeck.android",
        )
        put(
            TRAVEL,
            "com.google.android.apps.maps", "com.waze", "com.ubercab", "ee.mtakso.client", "com.booking",
            "com.airbnb.android", "com.tripadvisor.tripadvisor", "sinet.startup.inDriver",
            "com.google.earth", "com.here.app.maps", "net.skyscanner.android.main",
        )
        put(
            LIFESTYLE,
            "com.google.android.apps.fitness", "com.mi.health", "com.xiaomi.wearable",
            "com.xiaomi.hm.health", "com.strava", "com.fitbit.FitbitMobile", "com.calm.android",
            "com.getsomeheadspace.android", "com.myfitnesspal.android", "com.xiaomi.smarthome",
            "com.google.android.apps.chromecast.app", "com.tinder", "com.bumble.app", "com.duolingo",
        )
        put(
            READING,
            "com.google.android.apps.magazines", "com.amazon.kindle", "com.medium.reader",
            "com.google.android.apps.books", "flipboard.app", "com.audible.application",
            "bbc.mobile.news.ww", "com.cnn.mobile.android.phone", "com.opera.app.news", "wp.wattpad",
        )
        put(
            TOOLS,
            "com.miui.calculator", "com.android.deskclock", "com.google.android.deskclock",
            "com.google.android.calculator", "com.mi.android.globalFileexplorer", "com.android.fileexplorer",
            "com.google.android.apps.nbu.files", "com.miui.compass", "com.miui.weather2",
            "com.android.soundrecorder", "com.xiaomi.scanner", "com.miui.screenrecorder",
            "com.google.android.apps.translate", "com.google.ar.lens", "com.xiaomi.midrop",
            "com.google.android.apps.authenticator2", "com.azure.authenticator", "com.termux",
            "com.google.android.documentsui", "com.android.documentsui",
        )
        put(
            SYSTEM,
            "com.android.settings", "com.miui.securitycenter", "com.android.vending", "com.xiaomi.mipicks",
            "com.android.thememanager", "com.android.updater", "com.miui.miservice", "com.xiaomi.account",
            "com.miui.bugreport", "com.miui.cleaner", "com.android.providers.downloads.ui",
            "com.mi.android.globalminusscreen", "com.xiaomi.discover", "com.miui.huanji", "com.android.stk",
            "com.miui.backup", "com.google.android.apps.safetyhub", "com.google.android.apps.wellbeing",
            "com.google.android.gms",
        )
    }

    /** Checked top to bottom; the first rule with a matching keyword wins. */
    private val rules: List<Pair<Category, List<String>>> = listOf(
        GAMES to listOf(
            "game", "supercell", "rovio", "gameloft", "activision", "mihoyo", "garena", "roblox",
            "mojang", "minecraft", "nianticlabs", "zynga", "playrix", "miniclip", "outfit7",
            "halfbrick", "imangi", "puzzle", "arcade", "casino", "chess", "sudoku", "solitaire",
        ),
        SOCIAL to listOf(
            "social", "facebook", "instagram", "twitter", "tiktok", "snapchat", "linkedin", "reddit",
            "pinterest", "mastodon",
        ),
        COMMUNICATION to listOf(
            "messag", "messenger", "dialer", "contacts", "mail", "chat", "whatsapp", "telegram",
            "voip", "sms", "mms",
        ),
        FINANCE to listOf(
            "bank", "wallet", "financ", "payment", "paypal", "money", "invest", "trading", "crypto",
            "coin", "broker", "loan", "credit", "insur", "budget", "expense", "mpesa", "opay",
            "palmpay", "paystack", "flutterwave", "binance", "piggyvest", "cowrywise",
        ),
        SHOPPING to listOf(
            "shop", "mall", "market", "food", "delivery", "restaurant", "pizza", "grocery", "jumia",
            "aliexpress", "ebay", "coupon",
        ),
        TRAVEL to listOf(
            "maps", "navigation", "gps", "travel", "flight", "airline", "airways", "hotel", "booking",
            "taxi", "transit", "airbnb", "uber",
        ),
        PHOTOGRAPHY to listOf(
            "camera", "gallery", "photo", "snapseed", "lightroom", "picsart", "collage", "selfie",
            "capcut", "inshot",
        ),
        ENTERTAINMENT to listOf(
            "music", "video", "player", "radio", "podcast", "stream", "movie", "netflix", "spotify",
            "youtube", "audio", "anime", "karaoke", "cinema",
        ),
        LIFESTYLE to listOf(
            "health", "fitness", "workout", "yoga", "meditat", "sleep", "diet", "calorie", "medical",
            "doctor", "pharma", "wearable", "smarthome", "dating", "recipe",
        ),
        PRODUCTIVITY to listOf(
            "office", "docs", "sheets", "slides", "note", "calendar", "todo", "task", "pdf", "browser",
            "chrome", "firefox", "cloud", "excel", "powerpoint", "notion", "planner", "chatgpt",
            "claude", "gemini", "copilot",
        ),
        READING to listOf(
            "news", "book", "magazine", "kindle", "comic", "manga", "novel", "bible", "quran",
            "dictionary", "education", "course",
        ),
        TOOLS to listOf(
            "calculator", "clock", "alarm", "file", "weather", "compass", "recorder", "flashlight",
            "torch", "scanner", "translate", "vpn", "keyboard", "launcher", "clean", "battery",
            "authenticator", "remote", "wifi", "bluetooth", "converter", "timer", "terminal", "backup",
        ),
        SYSTEM to listOf("settings", "security", "updater", "setup", "feedback"),
    )

    fun categorize(
        packageName: String,
        label: String,
        platformCategory: Int = PLATFORM_UNDEFINED,
        isGame: Boolean = false,
        isSystem: Boolean = false,
    ): Category {
        known[packageName]?.let { return it }
        if (isGame) return GAMES
        when (platformCategory) {
            PLATFORM_GAME -> return GAMES
            PLATFORM_AUDIO, PLATFORM_VIDEO -> return ENTERTAINMENT
            PLATFORM_IMAGE -> return PHOTOGRAPHY
            PLATFORM_SOCIAL -> return SOCIAL
            PLATFORM_NEWS -> return READING
            PLATFORM_MAPS -> return TRAVEL
        }
        val text = packageName.lowercase() + " " + label.lowercase()
        for ((category, words) in rules) {
            if (words.any { it in text }) return category
        }
        // Many unrelated apps declare "productivity", so it only counts when nothing else matched.
        if (platformCategory == PLATFORM_PRODUCTIVITY) return PRODUCTIVITY
        return if (isSystem) SYSTEM else TOOLS
    }
}
