package com.ptoubekis.musicplayer.ui

import android.content.Context
import android.net.Uri
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.lifecycle.findViewTreeLifecycleOwner
import com.google.android.material.imageview.ShapeableImageView
import com.ptoubekis.musicplayer.R
import com.ptoubekis.musicplayer.data.MediaMetadata
import com.ptoubekis.musicplayer.data.PlaybackState
import com.ptoubekis.musicplayer.ui.PlaybackProgressTicker.UpdateCallback
import kotlin.math.min

/**
 * Custom compound view for playback controls displaying song title, album art, previous,
 * play/pause, next buttons, and progress bar.
 */
class PlaybackControls @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    private val textTitle: TextView
    private val imageAlbum: ShapeableImageView

    private val progressBar: ProgressBar
    private val buttonPrevious: ImageButton
    private val buttonPlayPause: ImageButton
    private val buttonNext: ImageButton

    private var albumArtUri: Uri? = null

    private val playbackProgressTicker: PlaybackProgressTicker

    init {
        LayoutInflater.from(context).inflate(R.layout.view_playback_controls, this, true)

        textTitle = findViewById(R.id.text_title)
        imageAlbum = findViewById(R.id.image_album)
        progressBar = findViewById(R.id.progress_bar)
        buttonPrevious = findViewById(R.id.button_previous)
        buttonPlayPause = findViewById(R.id.button_play_pause)
        buttonNext = findViewById(R.id.button_next)

        val handlerCallback = UpdateCallback { currentPosition: Int ->
            progressBar.progress = min(currentPosition, progressBar.max)
        }
        playbackProgressTicker = PlaybackProgressTicker(handlerCallback)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Progress updates follow the lifecycle of the hosting fragment's view
        findViewTreeLifecycleOwner()?.let { playbackProgressTicker.attach(it) }
    }

    override fun onDetachedFromWindow() {
        playbackProgressTicker.detach()
        super.onDetachedFromWindow()
    }

    fun setOnPreviousClickListener(listener: OnClickListener?) {
        buttonPrevious.setOnClickListener(listener)
    }

    fun setOnPlayPauseClickListener(listener: OnClickListener?) {
        buttonPlayPause.setOnClickListener(listener)
    }

    fun setOnNextClickListener(listener: OnClickListener?) {
        buttonNext.setOnClickListener(listener)
    }

    fun setMediaMetadata(metadata: MediaMetadata?) {
        if (metadata == null) {
            textTitle.text = resources.getString(R.string.no_items_in_queue)
            this.albumArtUri = null
            imageAlbum.setImageResource(R.drawable.album_art_sample)
            progressBar.max = 0
            return
        }
        textTitle.text = metadata.title ?: resources.getString(R.string.untitled)
        if (metadata.albumArtUri != this.albumArtUri) {
            this.albumArtUri = metadata.albumArtUri
            AlbumArt.load(imageAlbum, metadata.albumArtUri)
        }
        if (metadata.duration >= 0) {
            progressBar.max = metadata.duration
        } else {
            progressBar.max = 0
        }
        // The position may have been set before the duration and limited by the previous maximum
        playbackProgressTicker.refresh()
    }

    /**
     * Updates the UI given a {@code PlaybackState} object.
     *
     * @param state the new playback state. If it is null, the UI is set to a default state.
     */
    fun setPlaybackState(state: PlaybackState?) {
        if (state == null) {
            playbackProgressTicker.setState(null)

            val playPauseIcon = R.drawable.ic_round_play_arrow_32
            buttonPlayPause.setImageResource(playPauseIcon)
            val contentDescription = R.string.play
            buttonPlayPause.contentDescription = context.getString(contentDescription)
            buttonPlayPause.isEnabled = false
            buttonPrevious.isEnabled = false
            buttonNext.isEnabled = false
        } else {
            playbackProgressTicker.setState(state)
            val playPauseIcon = if (state.isToPlay) {
                R.drawable.ic_round_pause_32
            } else {
                R.drawable.ic_round_play_arrow_32
            }
            buttonPlayPause.setImageResource(playPauseIcon)
            val contentDescription = if (state.isToPlay) {
                R.string.pause
            } else {
                R.string.play
            }
            buttonPlayPause.contentDescription = context.getString(contentDescription)
            buttonPlayPause.isEnabled = state.playEnabled
            buttonPrevious.isEnabled = state.skipToPreviousEnabled
            buttonNext.isEnabled = state.skipToNextEnabled
        }
    }

}
