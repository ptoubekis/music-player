package com.ptoubekis.musicplayer.repositories

import com.ptoubekis.musicplayer.data.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaStoreRepositoryTest {

    @Test
    fun positiveDuration_isKept() {
        assertEquals(215_000, MediaStoreRepository.toSongDuration(215_000L))
    }

    @Test
    fun zeroDuration_isUnknown() {
        assertEquals(Song.DURATION_UNKNOWN, MediaStoreRepository.toSongDuration(0L))
    }

    @Test
    fun negativeDuration_isUnknown() {
        assertEquals(Song.DURATION_UNKNOWN, MediaStoreRepository.toSongDuration(-5L))
    }
}
