package com.ptoubekis.musicplayer.viewmodels

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.ptoubekis.musicplayer.data.PlaylistItem
import com.ptoubekis.musicplayer.data.Song
import com.ptoubekis.musicplayer.playback.PlaybackController
import com.ptoubekis.musicplayer.repositories.LibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class MusicViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private lateinit var playbackController: PlaybackController
    private lateinit var libraryRepository: LibraryRepository
    private lateinit var viewModel: MusicViewModel
    private val shuffleModeEnabledFlow = MutableStateFlow<Boolean?>(null)

    private val song = Song(1, "Song", 2000, 1L, null, "Song", "Artist", 1L)
    private val otherSong = Song(2, "Other", 3000, 2L, null, "Other", "Artist", 2L)
    private val localItem = PlaylistItem.Builder()
        .setId(10L)
        .setTitle("Song")
        .setArtist("Artist")
        .setType(PlaylistItem.TYPE_LOCAL)
        .build()

    @Before
    fun setUp() {
        // viewModelScope runs on the main dispatcher
        Dispatchers.setMain(StandardTestDispatcher())
        playbackController = mock()
        libraryRepository = mock()
        whenever(playbackController.queueFlow).thenReturn(MutableStateFlow(null))
        whenever(playbackController.playbackStateFlow).thenReturn(MutableStateFlow(null))
        whenever(playbackController.mediaMetadataFlow).thenReturn(MutableStateFlow(null))
        whenever(playbackController.repeatModeFlow).thenReturn(MutableStateFlow(null))
        whenever(playbackController.shuffleModeEnabledFlow).thenReturn(shuffleModeEnabledFlow)
        viewModel = MusicViewModel(playbackController, libraryRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun addToQueue_song_addsAndPromotesAlbum() {
        viewModel.addToQueue(song)

        verify(playbackController).addToQueue(song)
        verify(libraryRepository).promoteAlbumOf(song)
    }

    @Test
    fun addNext_song_addsAndPromotesAlbum() {
        viewModel.addNext(song)

        verify(playbackController).addNext(song)
        verify(libraryRepository).promoteAlbumOf(song)
    }

    @Test
    fun addSongsToQueue_addsWithoutPromoting() {
        viewModel.addSongsToQueue(listOf(song, otherSong))

        verify(playbackController).addSongsToQueue(listOf(song, otherSong))
        verify(libraryRepository, never()).promoteAlbumOf(any())
        verify(libraryRepository, never()).promoteAlbum(any())
    }

    @Test
    fun promoteAlbum_forwardsToRepository() {
        viewModel.promoteAlbum(2L)

        verify(libraryRepository).promoteAlbum(2L)
    }

    @Test
    fun addPlaylistItemsToQueue_addsSongsResolvedFromLibrary() {
        val items = listOf(localItem)
        whenever(libraryRepository.resolveSongs(items)).thenReturn(listOf(song))

        viewModel.addPlaylistItemsToQueue(items)

        verify(playbackController).addSongsToQueue(listOf(song))
        verify(libraryRepository, never()).promoteAlbumOf(any())
    }

    @Test
    fun addToQueue_playlistItem_addsSongResolvedFromLibrary() {
        whenever(libraryRepository.resolveSongs(listOf(localItem))).thenReturn(listOf(song))

        viewModel.addToQueue(localItem)

        verify(playbackController).addToQueue(song)
        verify(libraryRepository, never()).promoteAlbumOf(any())
    }

    @Test
    fun addNext_playlistItem_addsSongResolvedFromLibrary() {
        whenever(libraryRepository.resolveSongs(listOf(localItem))).thenReturn(listOf(song))

        viewModel.addNext(localItem)

        verify(playbackController).addNext(song)
        verify(libraryRepository, never()).promoteAlbumOf(any())
    }

    @Test
    fun addToQueue_playlistItemNotResolved_addsNothing() {
        whenever(libraryRepository.resolveSongs(listOf(localItem))).thenReturn(emptyList())

        viewModel.addToQueue(localItem)
        viewModel.addNext(localItem)

        verify(playbackController, never()).addToQueue(any<Song>())
        verify(playbackController, never()).addNext(any<Song>())
    }

    @Test
    fun queueCommands_forwardToController() {
        viewModel.playTrackAt(2)
        viewModel.removeTrackAt(3)
        viewModel.moveTrack(1, 4)
        viewModel.clearQueue()

        verify(playbackController).playTrackAt(2)
        verify(playbackController).removeTrackAt(3)
        verify(playbackController).moveTrack(1, 4)
        verify(playbackController).clearQueue()
    }

    @Test
    fun playbackCommands_forwardToController() {
        viewModel.playPause()
        viewModel.skipToPrevious()
        viewModel.skipToNext()
        viewModel.seekBack()
        viewModel.seekForward()
        viewModel.seekTo(1500)
        viewModel.switchRepeatMode()
        viewModel.switchShuffleMode()

        verify(playbackController).playPause()
        verify(playbackController).skipToPrevious()
        verify(playbackController).skipToNext()
        verify(playbackController).seekBack()
        verify(playbackController).seekForward()
        verify(playbackController).setCurrentPosition(1500)
        verify(playbackController).switchRepeatMode()
        verify(playbackController).switchShuffleMode()
    }

    @Test
    fun isAddNextAvailable_falseOnlyWithShuffleEnabled() {
        // Unknown before the first connection
        assertTrue(viewModel.isAddNextAvailable)

        shuffleModeEnabledFlow.value = false
        assertTrue(viewModel.isAddNextAvailable)

        shuffleModeEnabledFlow.value = true
        assertFalse(viewModel.isAddNextAvailable)
    }
}
