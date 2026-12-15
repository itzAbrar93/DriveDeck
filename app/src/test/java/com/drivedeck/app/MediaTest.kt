package com.drivedeck.app

import android.media.session.PlaybackState
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import com.drivedeck.app.data.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

class MediaPolicyTest {
    @Test fun bluetoothDetection() {
        assertTrue(MediaPolicy.isBluetoothPlayer("com.android.bluetooth"))
        assertTrue(MediaPolicy.isBluetoothPlayer("com.syu.bt"))
        assertTrue(MediaPolicy.isBluetoothPlayer("com.vendor.btmusic.player"))
        assertTrue(MediaPolicy.isBluetoothPlayer("com.vendor.custom", userBtApp = "com.vendor.custom"))
        assertFalse(MediaPolicy.isBluetoothPlayer("com.spotify.music"))
    }

    @Test fun sourceSelection() {
        val s = listOf(SessionInfo("com.spotify.music", false), SessionInfo("com.android.bluetooth", false), SessionInfo("fm.radio", true))
        assertEquals("playing wins", 2, MediaPolicy.pick(s, null, null, null))
        assertEquals("user choice wins", 0, MediaPolicy.pick(s, "com.spotify.music", null, null))
        assertEquals("missing choice falls back", 2, MediaPolicy.pick(s, "not.there", null, null))
        val paused = s.map { it.copy(playing = false) }
        assertEquals("keep current when paused", 0, MediaPolicy.pick(paused, null, null, "com.spotify.music"))
        assertEquals("then Bluetooth", 1, MediaPolicy.pick(paused, null, null, null))
        val twoPlaying = listOf(SessionInfo("com.spotify.music", true), SessionInfo("com.android.bluetooth", true))
        assertEquals("Bluetooth first among playing", 1, MediaPolicy.pick(twoPlaying, null, null, null))
        assertEquals(-1, MediaPolicy.pick(emptyList(), null, null, null))
    }

    @Test fun textCleanupNeverInvents() {
        assertEquals("Song Name", MediaPolicy.clean("  Song   Name \n"))
        assertNull(MediaPolicy.clean("<unknown>"))
        assertNull(MediaPolicy.clean("Unknown Artist"))
        assertNull(MediaPolicy.clean("   "))
        assertNull(MediaPolicy.clean(null))
        assertEquals("Artist - Title", MediaPolicy.clean("Artist - Title")) // not split into guessed fields
    }

    @Test fun capabilitiesFollowAdvertisedActions() {
        val noSeek = MediaCaps.fromActions(PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT)
        assertTrue(noSeek.playPause); assertTrue(noSeek.next)
        assertFalse(noSeek.previous); assertFalse(noSeek.seek)
        assertTrue(MediaCaps.fromActions(PlaybackState.ACTION_SEEK_TO).seek)
        assertFalse("media-key fallback can never seek", MediaCaps.KEYS_ONLY.seek)
    }
}

@RunWith(RobolectricTestRunner::class)
class MediaRepoTest {
    private fun sample(caps: MediaCaps) = NowPlaying("T", "A", null, null, true, 1_000, SystemClock.elapsedRealtime(), 1f,
        200_000, "Bluetooth", "com.android.bluetooth", caps, true)

    @Test fun revokingNotificationAccessClearsEverything() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        AppSettings.init(ctx)
        MediaRepo.accessChecker = { false }
        MediaRepo._hasAccess.value = true
        MediaRepo._nowPlaying.value = sample(MediaCaps.KEYS_ONLY)
        MediaRepo.refresh(ctx)
        assertFalse(MediaRepo.hasAccess.value)
        assertNull("no stale track after revocation", MediaRepo.nowPlaying.value)
        assertTrue(MediaRepo.sessions.value.isEmpty())
    }

    @Test fun seekIsRefusedWhenUnsupported() {
        MediaRepo._nowPlaying.value = sample(MediaCaps(playPause = true, next = true, previous = true, seek = false))
        assertFalse(MediaRepo.seekTo(50_000))
    }

    @Test fun progressIsClampedToDuration() {
        val np = sample(MediaCaps.KEYS_ONLY).copy(positionMs = 199_000, positionUpdatedAt = 0)
        assertEquals(200_000, np.currentPosition(now = 60_000))
        assertFalse(np.copy(durationMs = 0).hasProgress)
    }
}
