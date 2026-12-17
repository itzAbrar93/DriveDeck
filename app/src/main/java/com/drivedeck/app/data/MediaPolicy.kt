package com.drivedeck.app.data

import android.media.session.PlaybackState

/** What the current player actually supports (from PlaybackState.getActions()). */
data class MediaCaps(
    val playPause: Boolean,
    val next: Boolean,
    val previous: Boolean,
    val seek: Boolean,
    /** Custom action ids the player itself offers for shuffle / repeat (null = not offered). */
    val shuffleAction: String? = null,
    val repeatAction: String? = null,
) {
    companion object {
        /** No session: media-key fallback can try play/pause/skip, never seek. */
        val KEYS_ONLY = MediaCaps(playPause = true, next = true, previous = true, seek = false)

        fun fromActions(actions: Long): MediaCaps {
            fun has(a: Long) = actions and a != 0L
            return MediaCaps(
                playPause = has(PlaybackState.ACTION_PLAY_PAUSE) || has(PlaybackState.ACTION_PLAY) || has(PlaybackState.ACTION_PAUSE),
                next = has(PlaybackState.ACTION_SKIP_TO_NEXT),
                previous = has(PlaybackState.ACTION_SKIP_TO_PREVIOUS),
                seek = has(PlaybackState.ACTION_SEEK_TO),
            )
        }
    }
}

/** Finds a player's own shuffle / repeat custom actions by their id or label. Never guesses one that is not there. */
fun findCustomAction(actions: List<Pair<String, String>>, word: String): String? =
    actions.firstOrNull { (id, name) -> id.contains(word, ignoreCase = true) || name.contains(word, ignoreCase = true) }?.first

/** Minimal session description, so selection can be tested without Android objects. */
data class SessionInfo(val packageName: String, val playing: Boolean)

/** Pure media decisions (unit-tested). */
object MediaPolicy {
    /** Packages of Bluetooth audio players found on AOSP and common head-unit firmwares. */
    private val knownBluetoothPlayers = setOf(
        "com.android.bluetooth",            // AOSP A2DP sink / AVRCP controller
        "com.android.car.media",            // AAOS media center
        "com.syu.bt", "com.syu.music",      // FYT/UIS units
        "com.microntek.bluetooth", "com.microntek.btmusic", // MTC units
        "com.ts.bt", "com.ts.MainUI",
        "com.nwd.bt.music", "com.hzbhd.bluetooth",
    )

    fun isBluetoothPlayer(pkg: String, userBtApp: String? = null): Boolean {
        if (pkg == userBtApp) return true
        if (pkg in knownBluetoothPlayers) return true
        val p = pkg.lowercase()
        return "bluetooth" in p || p.endsWith(".bt") || ".bt." in p || "btmusic" in p || "a2dp" in p
    }

    /**
     * Chooses the session to show:
     * 1. the user's chosen source, if it has a session;
     * 2. a playing session (Bluetooth first);
     * 3. the session already shown (no jumping around when paused);
     * 4. a Bluetooth player; 5. the first one.
     */
    fun pick(sessions: List<SessionInfo>, preferred: String?, btApp: String?, current: String?): Int {
        if (sessions.isEmpty()) return -1
        preferred?.let { p -> sessions.indexOfFirst { it.packageName == p }.let { if (it >= 0) return it } }
        sessions.indexOfFirst { it.playing && isBluetoothPlayer(it.packageName, btApp) }.let { if (it >= 0) return it }
        sessions.indexOfFirst { it.playing }.let { if (it >= 0) return it }
        current?.let { c -> sessions.indexOfFirst { it.packageName == c }.let { if (it >= 0) return it } }
        sessions.indexOfFirst { isBluetoothPlayer(it.packageName, btApp) }.let { if (it >= 0) return it }
        return 0
    }

    private val placeholders = setOf("<unknown>", "unknown", "null", "unknown artist", "unknown album", "-", "")

    /** Trims, collapses whitespace and drops placeholder values players send. Never invents text. */
    fun clean(s: CharSequence?): String? {
        val t = s?.toString()?.replace(Regex("\\s+"), " ")?.trim() ?: return null
        return if (t.lowercase() in placeholders) null else t
    }
}
