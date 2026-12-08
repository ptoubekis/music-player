package com.ptoubekis.musicplayer.media3

import android.view.KeyEvent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MyMediaSessionServiceTest {

    @Test
    fun playKeys_startInForeground() {
        assertTrue(MyMediaSessionService.isForegroundStartKey(KeyEvent.KEYCODE_MEDIA_PLAY))
        assertTrue(MyMediaSessionService.isForegroundStartKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        assertTrue(MyMediaSessionService.isForegroundStartKey(KeyEvent.KEYCODE_HEADSETHOOK))
    }

    @Test
    fun otherKeys_doNotStartInForeground() {
        assertFalse(MyMediaSessionService.isForegroundStartKey(KeyEvent.KEYCODE_MEDIA_PAUSE))
        assertFalse(MyMediaSessionService.isForegroundStartKey(KeyEvent.KEYCODE_MEDIA_NEXT))
        assertFalse(MyMediaSessionService.isForegroundStartKey(KeyEvent.KEYCODE_MEDIA_STOP))
    }
}
