package com.drivedeck.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.drivedeck.app.ui.BackgroundStyle
import com.drivedeck.app.ui.DockPosition
import com.drivedeck.app.ui.ThemeId

/**
 * Persisted settings, observable from Compose.
 *
 * Storage stays in the v1 SharedPreferences file "drivedeck" and every v1 key
 * (home, work, 24h, speedAlert, speedLimit, lat, lng) keeps its name and meaning.
 * Sulley settings are new keys; [SCHEMA] records the migration.
 */
object AppSettings {
    const val PREFS = "drivedeck"
    const val SCHEMA = 2
    const val MAX_DOCK_APPS = 6

    private lateinit var sp: SharedPreferences

    /** Defaults for Sulley Studio: the Signature look by day, its dimmed Midnight twin after sunset. */
    object Defaults {
        val theme = ThemeId.SIGNATURE
        val nightTheme = ThemeId.MIDNIGHT
        const val autoNight = true
        val accent: Color? = null
        val background = BackgroundStyle.THEME
        val dock = DockPosition.BOTTOM
    }

    // --- v1 settings (unchanged keys) ---
    var homeAddress by mutableStateOf(""); private set
    var workAddress by mutableStateOf(""); private set
    var use24h by mutableStateOf(false); private set
    var speedAlertOn by mutableStateOf(true); private set
    var speedLimit by mutableStateOf(120); private set
    var lastLat by mutableStateOf(24.7136); private set   // Riyadh fallback
    var lastLng by mutableStateOf(46.6753); private set

    // --- Sulley Studio: look ---
    var theme by mutableStateOf(Defaults.theme); private set
    var nightTheme by mutableStateOf(Defaults.nightTheme); private set
    var autoNight by mutableStateOf(Defaults.autoNight); private set
    /** null = theme default accent. */
    var accent by mutableStateOf(Defaults.accent); private set
    var background by mutableStateOf(Defaults.background); private set
    var backgroundUri by mutableStateOf<String?>(null); private set

    // --- Sulley Studio: widgets & layout ---
    var showClock by mutableStateOf(true); private set
    var showGoogle by mutableStateOf(true); private set
    var showVisualizer by mutableStateOf(true); private set
    var showDock by mutableStateOf(true); private set
    var showWeather by mutableStateOf(true); private set
    var showPrayer by mutableStateOf(true); private set
    var showSpeed by mutableStateOf(true); private set
    var showNavigation by mutableStateOf(true); private set
    /** Music on the reading-start side (left in English, right in Arabic). */
    var musicFirst by mutableStateOf(true); private set
    var speedFirst by mutableStateOf(false); private set
    var dockPosition by mutableStateOf(Defaults.dock); private set
    /** Favourite apps in the dock, as flattened ComponentNames. */
    var dockApps by mutableStateOf<List<String>>(emptyList()); private set

    // --- Music & updates ---
    /** Preferred media source package; null = automatic. */
    var mediaSource by mutableStateOf<String?>(null); private set
    /** The head unit's own Bluetooth music app, opened from the music widget. */
    var btAppPackage by mutableStateOf<String?>(null); private set
    var updateCheck by mutableStateOf(false); private set

    fun init(ctx: Context) = init(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE))

    fun init(prefs: SharedPreferences) {
        sp = prefs
        migrate()
        homeAddress = sp.getString("home", "") ?: ""
        workAddress = sp.getString("work", "") ?: ""
        use24h = sp.getBoolean("24h", false)
        speedAlertOn = sp.getBoolean("speedAlert", true)
        speedLimit = sp.getInt("speedLimit", 120)
        lastLat = sp.getFloat("lat", 24.7136f).toDouble()
        lastLng = sp.getFloat("lng", 46.6753f).toDouble()
        loadStudio()
        mediaSource = sp.getString("mediaSource", null)
        btAppPackage = sp.getString("btApp", null)
        updateCheck = sp.getBoolean("updateCheck", false)
    }

    private fun loadStudio() {
        theme = enumOr(sp.getString("theme", null), Defaults.theme)
        nightTheme = enumOr(sp.getString("nightTheme", null), Defaults.nightTheme)
        autoNight = sp.getBoolean("autoNight", Defaults.autoNight)
        accent = when {
            !sp.contains("accent") -> Defaults.accent
            sp.getInt("accent", 0) == 0 -> null
            else -> Color(sp.getInt("accent", 0))
        }
        background = enumOr(sp.getString("bg", null), Defaults.background)
        backgroundUri = sp.getString("bgUri", null)
        showClock = sp.getBoolean("showClock", true)
        showGoogle = sp.getBoolean("showGoogle", true)
        showVisualizer = sp.getBoolean("showVisualizer", true)
        showDock = sp.getBoolean("showDock", true)
        showWeather = sp.getBoolean("showWeather", true)
        showPrayer = sp.getBoolean("showPrayer", true)
        showSpeed = sp.getBoolean("showSpeed", true)
        showNavigation = sp.getBoolean("showNavigation", true)
        musicFirst = sp.getBoolean("musicFirst", true)
        speedFirst = sp.getBoolean("speedFirst", false)
        dockPosition = enumOr(sp.getString("dockPos", null), Defaults.dock)
        dockApps = (sp.getString("dockApps", "") ?: "").split('\n').filter { it.isNotBlank() }
    }

    /** v1 (no schema key) → v2: only stamps the schema; legacy keys are kept as they are. */
    private fun migrate() {
        val from = sp.getInt("schema", 1)
        if (from < SCHEMA) sp.edit().putInt("schema", SCHEMA).apply()
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, def: T): T =
        name?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: def

    private fun edit(block: SharedPreferences.Editor.() -> Unit) = sp.edit().apply(block).apply()

    // v1
    fun updateHome(v: String) { homeAddress = v; edit { putString("home", v) } }
    fun updateWork(v: String) { workAddress = v; edit { putString("work", v) } }
    fun updateUse24h(v: Boolean) { use24h = v; edit { putBoolean("24h", v) } }
    fun updateSpeedAlert(v: Boolean) { speedAlertOn = v; edit { putBoolean("speedAlert", v) } }
    fun updateSpeedLimit(v: Int) { speedLimit = v; edit { putInt("speedLimit", v) } }
    fun updateLocation(lat: Double, lng: Double) {
        lastLat = lat; lastLng = lng
        edit { putFloat("lat", lat.toFloat()); putFloat("lng", lng.toFloat()) }
    }

    // Studio
    fun updateTheme(v: ThemeId) { theme = v; edit { putString("theme", v.name) } }
    fun updateNightTheme(v: ThemeId) { nightTheme = v; edit { putString("nightTheme", v.name) } }
    fun updateAutoNight(v: Boolean) { autoNight = v; edit { putBoolean("autoNight", v) } }
    fun updateAccent(v: Color?) { accent = v; edit { putInt("accent", v?.toArgb() ?: 0) } }
    fun updateBackground(v: BackgroundStyle, uri: String? = backgroundUri) {
        background = v; backgroundUri = uri
        edit { putString("bg", v.name); putString("bgUri", uri) }
    }
    fun updateShowClock(v: Boolean) { showClock = v; edit { putBoolean("showClock", v) } }
    fun updateShowGoogle(v: Boolean) { showGoogle = v; edit { putBoolean("showGoogle", v) } }
    fun updateShowVisualizer(v: Boolean) { showVisualizer = v; edit { putBoolean("showVisualizer", v) } }
    fun updateShowDock(v: Boolean) { showDock = v; edit { putBoolean("showDock", v) } }
    fun updateShowWeather(v: Boolean) { showWeather = v; edit { putBoolean("showWeather", v) } }
    fun updateShowPrayer(v: Boolean) { showPrayer = v; edit { putBoolean("showPrayer", v) } }
    fun updateShowSpeed(v: Boolean) { showSpeed = v; edit { putBoolean("showSpeed", v) } }
    fun updateShowNavigation(v: Boolean) { showNavigation = v; edit { putBoolean("showNavigation", v) } }
    fun updateMusicFirst(v: Boolean) { musicFirst = v; edit { putBoolean("musicFirst", v) } }
    fun updateSpeedFirst(v: Boolean) { speedFirst = v; edit { putBoolean("speedFirst", v) } }
    fun updateDockPosition(v: DockPosition) { dockPosition = v; edit { putString("dockPos", v.name) } }

    fun isDocked(component: String) = component in dockApps
    /** Adds or removes a favourite. Returns false when the dock is already full. */
    fun toggleDock(component: String): Boolean {
        val list = dockApps.toMutableList()
        if (!list.remove(component)) {
            if (list.size >= MAX_DOCK_APPS) return false
            list += component
        }
        setDock(list); return true
    }
    fun moveDockApp(component: String, delta: Int) {
        val list = dockApps.toMutableList()
        val i = list.indexOf(component); val j = i + delta
        if (i < 0 || j !in list.indices) return
        list.add(j, list.removeAt(i)); setDock(list)
    }
    private fun setDock(list: List<String>) { dockApps = list; edit { putString("dockApps", list.joinToString("\n")) } }

    fun updateMediaSource(pkg: String?) { mediaSource = pkg; edit { putString("mediaSource", pkg) } }
    fun updateBtApp(pkg: String?) { btAppPackage = pkg; edit { putString("btApp", pkg) } }
    fun updateUpdateCheck(v: Boolean) { updateCheck = v; edit { putBoolean("updateCheck", v) } }

    /** Sulley Studio "Reset to defaults": look, widgets, layout and dock only. */
    fun resetStudio() {
        edit {
            listOf("theme", "nightTheme", "autoNight", "accent", "bg", "bgUri", "showClock", "showGoogle",
                "showVisualizer", "showDock", "showWeather", "showPrayer", "showSpeed", "showNavigation",
                "musicFirst", "speedFirst", "dockPos", "dockApps").forEach { remove(it) }
        }
        loadStudio()
    }
}
