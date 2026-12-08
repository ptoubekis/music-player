package com.ptoubekis.musicplayer.media3

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MyMediaButtonReceiverTest {

    @Test
    fun startsAtCurrentSong_andWrapsAround() {
        assertEquals(listOf(8, 9, 0, 1, 2), MyMediaButtonReceiver.getIndicesToCheck(10, 8, 5))
    }

    @Test
    fun checksAtMostMaxCount() {
        assertEquals(listOf(2, 3, 4), MyMediaButtonReceiver.getIndicesToCheck(100, 2, 3))
    }

    @Test
    fun shortQueue_checksEachSongOnce() {
        assertEquals(listOf(1, 2, 0), MyMediaButtonReceiver.getIndicesToCheck(3, 1, 5))
    }

    @Test
    fun invalidCurrentIndex_startsAtFirstSong() {
        assertEquals(listOf(0, 1), MyMediaButtonReceiver.getIndicesToCheck(2, -1, 5))
        assertEquals(listOf(0, 1), MyMediaButtonReceiver.getIndicesToCheck(2, 2, 5))
    }

    @Test
    fun emptyQueue_checksNothing() {
        assertEquals(emptyList<Int>(), MyMediaButtonReceiver.getIndicesToCheck(0, 0, 5))
    }

    @Test
    fun httpAndHttps_areNetworkSchemes() {
        assertTrue(MyMediaButtonReceiver.isNetworkScheme("http"))
        assertTrue(MyMediaButtonReceiver.isNetworkScheme("HTTPS"))
    }

    @Test
    fun localSchemes_areNotNetworkSchemes() {
        assertFalse(MyMediaButtonReceiver.isNetworkScheme("content"))
        assertFalse(MyMediaButtonReceiver.isNetworkScheme("file"))
        assertFalse(MyMediaButtonReceiver.isNetworkScheme(null))
    }
}
