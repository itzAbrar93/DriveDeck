package com.drivedeck.app.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors

data class NowPlaying(
    val title: String?,
    val artist: String?,
    val album: String?,
    val art: Bitmap?,
    val isPlaying: Boolean,
    val positionMs: Long,
    val positionUpdatedAt: Long,
    val speed: Float,
    val durationMs: Long,
    val appName: String,
    val packageName: String,
    val caps: MediaCaps,
    val isBluetooth: Boolean,
) {
    val hasTrack get() = !title.isNullOrBlank()
    val hasProgress get() = durationMs > 0 && positionMs >= 0

    fun currentPosition(now: Long = SystemClock.elapsedRealtime()): Long {
        if (!isPlaying || positionMs < 0) return positionMs.coerceAtLeast(0)
        val p = positionMs + ((now - positionUpdatedAt) * speed).toLong()
        return if (durationMs > 0) p.coerceIn(0, durationMs) else p
    }
}

/** One detected session for the diagnostics screen (no track titles: privacy). */
data class SessionDiag(
    val packageName: String,
    val appName: String,
    val state: String,
    val caps: MediaCaps?,
    val hasMetadata: Boolean,
    val isBluetooth: Boolean,
    val selected: Boolean,
)

/** Tracks the active player (Bluetooth music, Spotify, radio...) through MediaSession. */
object MediaRepo {
    internal val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
    val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying
    internal val _hasAccess = MutableStateFlow(false)
    val hasAccess: StateFlow<Boolean> = _hasAccess
    private val _sessions = MutableStateFlow<List<SessionDiag>>(emptyList())
    val sessions: StateFlow<List<SessionDiag>> = _sessions

    /** Seam for tests; normally the notification-listener grant. */
    internal var accessChecker: (Context) -> Boolean = { ctx ->
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
    }

    private lateinit var appCtx: Context
    private val handler = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private var manager: MediaSessionManager? = null
    private var controller: MediaController? = null
    private var listening = false
    private var lastArtKey: String? = null
    private var uriArt: Bitmap? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(list.orEmpty()) }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            // A paused source may have been overtaken by one that started playing.
            if (state?.state != PlaybackState.STATE_PLAYING) refreshSessions() else publish()
        }
        override fun onSessionDestroyed() = refreshSessions()
    }

    fun init(ctx: Context) {
        appCtx = ctx.applicationContext
        refresh(appCtx)
    }

    private fun component() = ComponentName(appCtx, MediaListenerService::class.java)

    fun checkAccess(ctx: Context): Boolean = accessChecker(ctx)

    /** Call on resume and when the listener (re)connects; handles grants and revocations. */
    fun refresh(ctx: Context) {
        if (!::appCtx.isInitialized) appCtx = ctx.applicationContext
        val access = checkAccess(appCtx)
        _hasAccess.value = access
        if (!access) { teardown(); return }
        try {
            val m = manager ?: appCtx.getSystemService(MediaSessionManager::class.java).also { manager = it }
            if (!listening) {
                m.addOnActiveSessionsChangedListener(sessionsListener, component(), handler)
                listening = true
            }
            refreshSessions()
        } catch (_: SecurityException) {
            // Access was revoked between the check and the call.
            _hasAccess.value = false
            teardown()
        }
    }

    /** Releases everything tied to notification access. */
    internal fun teardown() {
        if (listening) {
            try { manager?.removeOnActiveSessionsChangedListener(sessionsListener) } catch (_: Exception) {}
            listening = false
        }
        controller?.unregisterCallback(callback)
        controller = null
        uriArt = null; lastArtKey = null
        _nowPlaying.value = null
        _sessions.value = emptyList()
    }

    private fun refreshSessions() {
        val m = manager ?: return
        try { pick(m.getActiveSessions(component())) } catch (_: SecurityException) { _hasAccess.value = false; teardown() }
    }

    private fun pick(list: List<MediaController>) {
        val infos = list.map { SessionInfo(it.packageName, it.playbackState?.state == PlaybackState.STATE_PLAYING) }
        val idx = MediaPolicy.pick(infos, AppSettings.mediaSource, AppSettings.btAppPackage, controller?.packageName)
        val best = list.getOrNull(idx)
        if (best?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(callback)
            controller = best
            best?.registerCallback(callback, handler)
        }
        _sessions.value = list.map { c ->
            SessionDiag(
                packageName = c.packageName,
                appName = label(c.packageName),
                state = stateName(c.playbackState?.state),
                caps = c.playbackState?.let { MediaCaps.fromActions(it.actions) },
                hasMetadata = c.metadata != null,
                isBluetooth = MediaPolicy.isBluetoothPlayer(c.packageName, AppSettings.btAppPackage),
                selected = c.sessionToken == best?.sessionToken,
            )
        }
        publish()
    }

    /** Re-applies the source choice after the user changes it. */
    fun reselect() = refreshSessions()

    private fun label(pkg: String) = try {
        val pm = appCtx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) { pkg }

    private fun stateName(s: Int?) = when (s) {
        PlaybackState.STATE_PLAYING -> "playing"
        PlaybackState.STATE_PAUSED -> "paused"
        PlaybackState.STATE_STOPPED -> "stopped"
        PlaybackState.STATE_BUFFERING -> "buffering"
        PlaybackState.STATE_CONNECTING -> "connecting"
        PlaybackState.STATE_ERROR -> "error"
        PlaybackState.STATE_NONE, null -> "none"
        else -> "other"
    }

    private fun publish() {
        val c = controller
        if (c == null) { _nowPlaying.value = null; return }
        val md = c.metadata
        val st = c.playbackState
        val title = MediaPolicy.clean(md?.getString(MediaMetadata.METADATA_KEY_TITLE))
            ?: MediaPolicy.clean(md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE))
        val artist = MediaPolicy.clean(md?.getString(MediaMetadata.METADATA_KEY_ARTIST))
            ?: MediaPolicy.clean(md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST))
            ?: MediaPolicy.clean(md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE))
        val album = MediaPolicy.clean(md?.getString(MediaMetadata.METADATA_KEY_ALBUM))
        val bitmap = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val artKey = "${c.packageName}|$title|$artist"
        if (artKey != lastArtKey) { lastArtKey = artKey; uriArt = null }
        if (bitmap == null && uriArt == null) loadArtUri(md, artKey)

        val duration = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        _nowPlaying.value = NowPlaying(
            title = title, artist = artist, album = album,
            art = bitmap ?: uriArt,
            isPlaying = st?.state == PlaybackState.STATE_PLAYING,
            positionMs = st?.position ?: -1L,
            positionUpdatedAt = st?.lastPositionUpdateTime ?: SystemClock.elapsedRealtime(),
            speed = st?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            durationMs = duration,
            appName = label(c.packageName),
            packageName = c.packageName,
            // Some players publish no actions at all; then let the user try the basics.
            caps = (st?.actions?.takeIf { it != 0L }?.let { MediaCaps.fromActions(it) } ?: MediaCaps.KEYS_ONLY).let { caps ->
                val custom = st?.customActions.orEmpty().map { it.action to it.name.toString() }
                caps.copy(shuffleAction = findCustomAction(custom, "shuffle"), repeatAction = findCustomAction(custom, "repeat"))
            },
            isBluetooth = MediaPolicy.isBluetoothPlayer(c.packageName, AppSettings.btAppPackage),
        )
    }

    /** Artwork given only as a URI (common for streaming apps): decode off the main thread. */
    private fun loadArtUri(md: MediaMetadata?, key: String) {
        val uri = md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: md?.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI) ?: return
        val scheme = Uri.parse(uri).scheme
        if (scheme != "content" && scheme != "file" && scheme != "android.resource") return // no network fetches
        io.execute {
            val bmp = try {
                val cr = appCtx.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                cr.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 512) sample *= 2
                cr.openInputStream(Uri.parse(uri))?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                }
            } catch (_: Exception) { null }
            if (bmp != null) handler.post { if (lastArtKey == key) { uriArt = bmp; publish() } }
        }
    }

    // --- Controls: only actions the player supports; media keys when there is no session. ---
    fun playPause() {
        val c = controller
        if (c == null) { sendKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); return }
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play()
    }

    fun next() { controller?.transportControls?.skipToNext() ?: sendKey(KeyEvent.KEYCODE_MEDIA_NEXT) }
    fun previous() { controller?.transportControls?.skipToPrevious() ?: sendKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }

    /** Sends one of the player's own custom actions (shuffle / repeat). */
    fun customAction(action: String?) {
        if (action != null) controller?.transportControls?.sendCustomAction(action, null)
    }

    /** Ignored unless the player advertises ACTION_SEEK_TO. */
    fun seekTo(ms: Long): Boolean {
        val np = _nowPlaying.value ?: return false
        if (!np.caps.seek) return false
        controller?.transportControls?.seekTo(ms.coerceIn(0, np.durationMs.coerceAtLeast(0)))
        return true
    }

    private fun sendKey(code: Int) {
        val am = appCtx.getSystemService(AudioManager::class.java)
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }
}
