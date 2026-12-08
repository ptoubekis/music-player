package com.ptoubekis.musicplayer.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.widget.TooltipCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.imageview.ShapeableImageView
import com.ptoubekis.musicplayer.R
import com.ptoubekis.musicplayer.data.MediaMetadata
import com.ptoubekis.musicplayer.data.PlaybackState
import com.ptoubekis.musicplayer.data.RepeatMode
import com.ptoubekis.musicplayer.viewmodels.MusicViewModel

class PlayingFragmentPart : Fragment() {

    private lateinit var infoLayout: View
    private lateinit var albumImage: ShapeableImageView
    private lateinit var titleTextView: TextView
    private lateinit var artistTextView: TextView
    private lateinit var emptyText: TextView
    private lateinit var seekBackButton: ImageButton
    private lateinit var repeatButton: ImageButton
    private lateinit var queueButton: ImageButton
    private lateinit var shuffleButton: ImageButton
    private lateinit var seekForwardButton: ImageButton

    private lateinit var untitledText: String
    private lateinit var unknownText: String

    companion object {
        fun newInstance(): PlayingFragmentPart = PlayingFragmentPart()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_playing_part, container, false)

        untitledText = getString(R.string.untitled)
        unknownText = getString(R.string.unknown)

        infoLayout = view.findViewById(R.id.layout_info)
        albumImage = view.findViewById(R.id.image_album)
        titleTextView = view.findViewById(R.id.text_title)
        artistTextView = view.findViewById(R.id.text_artist)
        emptyText = view.findViewById(R.id.text_empty)
        seekBackButton = view.findViewById(R.id.button_seek_back)
        repeatButton = view.findViewById(R.id.button_repeat)
        queueButton = view.findViewById(R.id.button_queue)
        shuffleButton = view.findViewById(R.id.button_shuffle)
        seekForwardButton = view.findViewById(R.id.button_seek_forward)

        val musicViewModel = ViewModelProvider(requireActivity(), MusicViewModel.FACTORY)[MusicViewModel::class.java]

        seekBackButton.setOnClickListener {
            musicViewModel.seekBack()
        }
        seekForwardButton.setOnClickListener {
            musicViewModel.seekForward()
        }
        repeatButton.setOnClickListener {
            musicViewModel.switchRepeatMode()
        }
        shuffleButton.setOnClickListener {
            musicViewModel.switchShuffleMode()
        }
        queueButton.setOnClickListener {
            (parentFragment as? PlayingQueueFragment)?.scrollToQueue()
        }

        TooltipCompat.setTooltipText(seekBackButton, getString(R.string.rewind))
        TooltipCompat.setTooltipText(queueButton, getString(R.string.queue))
        TooltipCompat.setTooltipText(seekForwardButton, getString(R.string.skip_forward))

        updatePlaybackState(null)
        musicViewModel.playbackState.observe(viewLifecycleOwner) { state ->
            updatePlaybackState(state)
        }
        musicViewModel.mediaMetadata.observe(viewLifecycleOwner) { metadata ->
            updateMetadata(metadata)
        }
        musicViewModel.repeatMode.observe(viewLifecycleOwner) { repeatMode ->
            setRepeatMode(repeatMode)
        }
        musicViewModel.shuffleModeEnabled.observe(viewLifecycleOwner) { shuffleEnabled ->
            setShuffleMode(shuffleEnabled)
        }

        return view
    }

    private fun updatePlaybackState(state: PlaybackState?) {
        seekBackButton.isEnabled = state?.seekBackEnabled ?: false
        seekForwardButton.isEnabled = state?.seekForwardEnabled ?: false
    }

    private fun updateMetadata(metadata: MediaMetadata?) {
        val noItem = metadata == null
        if (metadata == null) {
            titleTextView.text = ""
            artistTextView.text = ""
            albumImage.setImageDrawable(null)
        } else {
            val title = metadata.title
            titleTextView.text = if (title.isNullOrBlank()) untitledText else title
            val artist = metadata.artist
            artistTextView.text = if (artist.isNullOrBlank()) unknownText else artist
            AlbumArt.load(albumImage, metadata.albumArtUri)
        }
        if (noItem) {
            infoLayout.visibility = View.GONE
            emptyText.visibility = View.VISIBLE
        } else {
            infoLayout.visibility = View.VISIBLE
            emptyText.visibility = View.GONE
        }
    }

    private fun setRepeatMode(repeatMode: RepeatMode?) {
        val imageResId: Int
        val textResId: Int
        when (repeatMode) {
            RepeatMode.REPEAT_ONE -> {
                imageResId = R.drawable.round_repeat_one_24
                textResId = R.string.repeat_mode_one
            }

            RepeatMode.REPEAT_ALL -> {
                imageResId = R.drawable.round_repeat_dot_24
                textResId = R.string.repeat_mode_all
            }

            else -> {
                imageResId = R.drawable.round_repeat_24
                textResId = R.string.repeat_mode_none
            }
        }
        repeatButton.setImageResource(imageResId)
        val text = getString(textResId)
        TooltipCompat.setTooltipText(repeatButton, text)
        repeatButton.contentDescription = text
    }

    private fun setShuffleMode(shuffleModeEnabled: Boolean) {
        shuffleButton.isSelected = shuffleModeEnabled
        val resourceId =
            if (shuffleModeEnabled) R.string.shuffle_mode_enabled else R.string.shuffle_mode_disabled
        val imageResourceId =
            if (shuffleModeEnabled) R.drawable.ic_round_shuffle_dot_24 else R.drawable.ic_round_shuffle_24
        shuffleButton.setImageResource(imageResourceId)
        val text = getString(resourceId)
        TooltipCompat.setTooltipText(shuffleButton, text)
        shuffleButton.contentDescription = text
    }
}
