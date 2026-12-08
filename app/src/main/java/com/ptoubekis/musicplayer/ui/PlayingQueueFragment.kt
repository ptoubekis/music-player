package com.ptoubekis.musicplayer.ui

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.ColorInt
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.TooltipCompat
import androidx.core.view.MenuProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.palette.graphics.Palette
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import coil3.request.Disposable
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.ptoubekis.musicplayer.ColorUtils
import com.ptoubekis.musicplayer.ColorUtils.Companion.withWhiteness
import com.ptoubekis.musicplayer.R
import com.ptoubekis.musicplayer.data.MediaMetadata
import com.ptoubekis.musicplayer.data.PlaybackState
import com.ptoubekis.musicplayer.data.Song
import com.ptoubekis.musicplayer.viewmodels.CreatePlaylistState
import com.ptoubekis.musicplayer.viewmodels.LoadPlaylistEvent
import com.ptoubekis.musicplayer.viewmodels.LoadPlaylistState
import com.ptoubekis.musicplayer.viewmodels.MusicViewModel
import com.ptoubekis.musicplayer.viewmodels.OverwritePlaylistState
import com.ptoubekis.musicplayer.viewmodels.PlayingQueueViewModel
import com.ptoubekis.musicplayer.viewmodels.SavePlaylistEvent
import kotlinx.coroutines.launch
import kotlin.math.min

class PlayingQueueFragment : Fragment() {

    private lateinit var rootView: View
    private lateinit var viewPager: ViewPager2
    private lateinit var seekBar: SeekBar
    private lateinit var playPauseButton: ImageButton
    private lateinit var previousButton: ImageButton
    private lateinit var nextButton: ImageButton
    private lateinit var currentTextView: TextView
    private lateinit var durationTextView: TextView

    private var albumArtRequest: Disposable? = null
    private var currentDialog: PlaylistNameDialog? = null
    private var overwriteDialog: AlertDialog? = null
    private var loadPlaylistDialog: AlertDialog? = null
    private var loadConfirmationDialog: AlertDialog? = null
    private var saveQueueDialog: AlertDialog? = null

    private lateinit var playbackProgressTicker: PlaybackProgressTicker
    private var seekBarTracking: Boolean = false
    private var queueEmpty: Boolean = true

    private lateinit var playingQueueViewModel: PlayingQueueViewModel
    private lateinit var musicViewModel: MusicViewModel

    // Colors
    private var darkMode: Boolean = false

    @ColorInt
    private var primaryColor: Int = 0
    private var backgroundDrawable: GradientDrawable? = null
    private var backgroundAnimator: ValueAnimator? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_playing_queue, container, false)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        childFragmentManager.registerFragmentLifecycleCallbacks(
            object : FragmentManager.FragmentLifecycleCallbacks() {
                override fun onFragmentViewCreated(
                    fm: FragmentManager,
                    f: Fragment,
                    v: View,
                    savedInstanceState: Bundle?
                ) {
                    if (f is QueueFragment) updateSheetScrollingChild()
                }
            }, false
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val activity = requireActivity()
        musicViewModel =
            ViewModelProvider(activity, MusicViewModel.FACTORY)[MusicViewModel::class.java]

        // Toolbar. The menu is added to it rather than to the activity, as the fragment is
        // resumed even while the bottom sheet is collapsed.
        val toolbar: MaterialToolbar = view.findViewById(R.id.toolbar_queue)
        toolbar.addMenuProvider(getMenuProvider(), viewLifecycleOwner)
        // Handled like a back press, see handleBackPressed()
        toolbar.setNavigationOnClickListener {
            activity.onBackPressedDispatcher.onBackPressed()
        }

        rootView = view.findViewById(R.id.layout_root)
        viewPager = view.findViewById(R.id.viewPager)
        seekBar = view.findViewById(R.id.seekBar)
        playPauseButton = view.findViewById(R.id.button_play_pause)
        previousButton = view.findViewById(R.id.button_previous)
        nextButton = view.findViewById(R.id.button_next)
        currentTextView = view.findViewById(R.id.text_current)
        durationTextView = view.findViewById(R.id.text_duration)

        // Colors
        darkMode = MainActivity.isInDarkMode(context)
        primaryColor = MaterialColors.getColor(rootView, R.attr.colorPrimary)

        // Insets. The background is drawn behind the padding, so it fills the area of the system
        // bars when the bottom sheet is expanded.
        val insetsMask = (WindowInsetsCompat.Type.systemBars()
                or WindowInsetsCompat.Type.displayCutout())
        ViewCompat.setOnApplyWindowInsetsListener(
            view
        ) { _: View?, windowInsets: WindowInsetsCompat? ->
            val insets = windowInsets!!.getInsets(insetsMask)
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom)
            windowInsets.inset(insets.left, insets.top, insets.right, insets.bottom)
        }

        TooltipCompat.setTooltipText(previousButton, getString(R.string.previous))
        TooltipCompat.setTooltipText(nextButton, getString(R.string.next))

        playPauseButton.setOnClickListener { musicViewModel.playPause() }
        previousButton.setOnClickListener { musicViewModel.skipToPrevious() }
        nextButton.setOnClickListener { musicViewModel.skipToNext() }

        // A drag in progress when the previous view was destroyed never ended
        seekBarTracking = false
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                if (seekBarTracking) {
                    // Seeks once the drag ends, see onStopTrackingTouch
                    currentTextView.text = Song.millisToString(progress)
                } else {
                    // Keyboard or accessibility changes have no drag
                    musicViewModel.seekTo(progress)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) {
                seekBarTracking = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar) {
                seekBarTracking = false
                musicViewModel.seekTo(seekBar.progress)
            }
        })

        val handlerCallback = PlaybackProgressTicker.UpdateCallback { currentPosition ->
            // While the user drags the thumb, it and the position text show the dragged position
            if (seekBarTracking) return@UpdateCallback
            currentTextView.text = Song.millisToString(currentPosition)
            val currentPositionMn = minOf(currentPosition, seekBar.max)
            seekBar.progress = currentPositionMn
        }
        playbackProgressTicker = PlaybackProgressTicker(viewLifecycleOwner, handlerCallback)

        viewPager.isUserInputEnabled = false
        val adapter = PlayingQueueAdapter(this)
        viewPager.adapter = adapter
        // The pager's internal RecyclerView only scrolls horizontally. If it is picked as the
        // bottom sheet's scrolling child, the sheet ignores vertical drags on the whole pager.
        (viewPager.getChildAt(0) as? RecyclerView)?.isNestedScrollingEnabled = false
        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                updateSheetScrollingChild()
                // The navigation button goes to the playing page from the queue page, otherwise
                // it collapses the sheet
                toolbar.navigationContentDescription = getString(
                    if (position == 1) R.string.back_to_now_playing else R.string.collapse
                )
            }
        })

        musicViewModel.playbackState.observe(viewLifecycleOwner) { state ->
            updatePlaybackState(state)
        }
        musicViewModel.mediaMetadata.observe(viewLifecycleOwner) { metadata ->
            updateMetadata(metadata)
        }
        musicViewModel.queueItems.observe(viewLifecycleOwner) { items ->
            val empty = items.isNullOrEmpty()
            if (empty != queueEmpty) {
                queueEmpty = empty
                updateQueueMenuItems(toolbar.menu)
            }
        }

        playingQueueViewModel =
            ViewModelProvider(
                this,
                PlayingQueueViewModel.FACTORY
            )[PlayingQueueViewModel::class.java]

        playingQueueViewModel.createPlaylistState.observe(viewLifecycleOwner) { state ->
            handleCreatePlaylistState(state)
        }

        playingQueueViewModel.overwritePlaylistState.observe(viewLifecycleOwner) { state ->
            handleOverwritePlaylistState(state)
        }

        playingQueueViewModel.palette.observe(viewLifecycleOwner) { palette ->
            updateBackground(palette)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                playingQueueViewModel.savePlaylistFlow.collect { handleSavePlaylistEvent(it) }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                playingQueueViewModel.loadPlaylistState.collect { handleLoadPlaylistState(it) }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                playingQueueViewModel.loadPlaylistEvent.collect { handleLoadPlaylistEvent(it) }
            }
        }
    }

    /**
     * Allows only the queue list of the current page to take part in nested scrolling, so that a
     * containing BottomSheetBehavior picks it as its scrolling child. When the playing page is
     * shown there is no scrolling child and vertical drags anywhere move the sheet, while
     * horizontal drags are left to the pager.
     */
    private fun updateSheetScrollingChild() {
        if (view == null) return
        val queueList = childFragmentManager.fragments
            .filterIsInstance<QueueFragment>()
            .firstOrNull()
            ?.view
            ?.findViewById<View>(R.id.recycler_view)
        queueList?.isNestedScrollingEnabled = viewPager.currentItem == 1
        // BottomSheetBehavior looks up its scrolling child on layout
        viewPager.requestLayout()
    }

    /**
     * Called by the containing sheet on a back press while it is expanded. Goes to the playing
     * page if the queue page is shown.
     *
     * @return true if the back press was consumed, false if the sheet should collapse
     */
    fun handleBackPressed(): Boolean {
        if (view == null || viewPager.currentItem == 0) return false
        scrollToPlaying()
        return true
    }

    fun scrollToPlaying() {
        viewPager.currentItem = 0
    }

    fun scrollToQueue() {
        viewPager.currentItem = 1
    }

    private fun updateBackground(palette: Palette?) {
        val color = if (palette == null) {
            primaryColor
        } else {
            val vibrantColor = palette.getVibrantColor(primaryColor)
            if (vibrantColor == primaryColor) {
                palette.getDominantColor(primaryColor)
            } else {
                vibrantColor
            }
            /*if (darkMode) {
                val darkMutedColor = palette.getDarkMutedColor(primaryColor)
                if (darkMutedColor == primaryColor) {
                    palette.getDarkVibrantColor(primaryColor)
                } else {
                    darkMutedColor
                }
            } else {
                val lightMutedColor = palette.getLightMutedColor(primaryColor)
                if (lightMutedColor == primaryColor) {
                    palette.getLightVibrantColor(primaryColor)
                } else {
                    lightMutedColor
                }
            }*/
        }
        val hsl = ColorUtils.toHsl(ColorUtils.Rgb.fromInt(color))
        val colorRgb = ColorUtils.fromHsl(hsl.hue, min(hsl.saturation, 0.3), hsl.lightness)
        @ColorInt val bottomColor = if (darkMode) {
            withWhiteness(colorRgb, 0.02)
        } else {
            withWhiteness(colorRgb, 0.6)
        }.toInt()
        @ColorInt val topColor = if (darkMode) {
            withWhiteness(colorRgb, 0.006)
        } else {
            withWhiteness(colorRgb, 0.9)
        }.toInt()
        val colors = intArrayOf(topColor, bottomColor)
        val drawable = backgroundDrawable
        if (drawable == null) {
            // First background of this view, set without animation
            val newDrawable = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors)
            rootView.background = newDrawable
            backgroundDrawable = newDrawable
            return
        }
        backgroundAnimator?.cancel()
        // Start from the current colors, so that an interrupted animation continues smoothly
        val startColors = drawable.colors ?: colors
        val evaluator = ArgbEvaluator()
        backgroundAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = resources.getInteger(android.R.integer.config_mediumAnimTime).toLong()
            addUpdateListener { animator ->
                val fraction = animator.animatedFraction
                drawable.colors = intArrayOf(
                    evaluator.evaluate(fraction, startColors[0], colors[0]) as Int,
                    evaluator.evaluate(fraction, startColors[1], colors[1]) as Int
                )
            }
            start()
        }
    }

    private fun setDuration(millis: Int) {
        durationTextView.text = Song.millisToString(millis)
        seekBar.max = millis
    }

    private fun setDurationUnknown() {
        durationTextView.text = "--:--"
        seekBar.max = 0
    }

    private fun updatePlaybackState(state: PlaybackState?) {
        if (state == null) {
            playbackProgressTicker.setState(null)
            setPlayPauseState(false)
            playPauseButton.isEnabled = false
            previousButton.isEnabled = false
            nextButton.isEnabled = false
        } else {
            playbackProgressTicker.setState(state)
            setPlayPauseState(state.isToPlay)
            playPauseButton.isEnabled = state.playEnabled
            previousButton.isEnabled = state.skipToPreviousEnabled
            nextButton.isEnabled = state.skipToNextEnabled
        }
    }

    private fun setPlayPauseState(isToPlay: Boolean) {
        val imageResId: Int
        val textResId: Int
        if (isToPlay) {
            imageResId = R.drawable.ic_filled_round_pause_circle_48
            textResId = R.string.pause
        } else {
            imageResId = R.drawable.ic_filled_round_play_circle_48
            textResId = R.string.play
        }
        playPauseButton.setImageResource(imageResId)
        val text = getString(textResId)
        playPauseButton.contentDescription = text
        TooltipCompat.setTooltipText(playPauseButton, text)
    }

    private fun updateMetadata(metadata: MediaMetadata?) {
        if (metadata != null) {
            val duration = metadata.duration
            if (duration < 0) {
                setDurationUnknown()
            } else {
                setDuration(duration)
            }
            // The position may have been set before the duration and limited by the previous maximum
            // of the seek bar, e.g. when the view is recreated. If paused, nothing else updates it.
            playbackProgressTicker.refresh()
            albumArtRequest?.dispose()
            albumArtRequest =
                AlbumArt.loadBitmap(requireContext(), metadata.albumArtUri) { bitmap ->
                    playingQueueViewModel.updateAlbumArt(bitmap)
                }
        } else {
            setDurationUnknown()
            albumArtRequest?.dispose()
            albumArtRequest = null
            playingQueueViewModel.updateAlbumArt(null)
        }
    }

    override fun onDestroyView() {
        // Close the dialogs without cancelling their flows; the view model state
        // recreates them along with the view.
        currentDialog?.let { dialog ->
            dialog.setOnDismissListener(null)
            dialog.dismiss()
        }
        currentDialog = null
        overwriteDialog?.let { dialog ->
            dialog.setOnDismissListener(null)
            dialog.dismiss()
        }
        overwriteDialog = null
        loadConfirmationDialog?.let { dialog ->
            dialog.setOnDismissListener(null)
            dialog.dismiss()
        }
        loadConfirmationDialog = null
        // dismiss() does not trigger the cancel listener
        loadPlaylistDialog?.dismiss()
        loadPlaylistDialog = null
        saveQueueDialog?.dismiss()
        saveQueueDialog = null
        backgroundAnimator?.cancel()
        backgroundAnimator = null
        backgroundDrawable = null
        super.onDestroyView()
    }

    private fun handleCreatePlaylistState(state: CreatePlaylistState) {
        when (state) {
            is CreatePlaylistState.Idle -> {
                currentDialog?.let { dialog ->
                    if (dialog.isShowing) dialog.dismiss()
                }
                currentDialog = null
            }

            is CreatePlaylistState.PendingPlaylistName,
            is CreatePlaylistState.InProgress -> {
                val inProgress = state is CreatePlaylistState.InProgress
                val formState = when (state) {
                    is CreatePlaylistState.InProgress -> state.formState
                    is CreatePlaylistState.PendingPlaylistName -> state.formState
                }
                val context = requireContext()
                if (currentDialog == null) {
                    val builder = PlaylistNameDialogBuilder(context)
                    val dialog = builder.setTitle(R.string.save_queue_to_playlist)
                        .setMessage(getString(R.string.choose_a_name_for_playlist))
                        .setPositiveButtonTextId(R.string.save)
                        .setCallbacks(getCreatePlaylistDialogCallbacks())
                        .setDefaultText(formState.name)
                        .build()
                    dialog.setOnDismissListener {
                        if (currentDialog === it) {
                            currentDialog = null
                            playingQueueViewModel.cancelCreatePlaylist()
                        }
                    }
                    dialog.show()
                    currentDialog = dialog
                }
                currentDialog?.let { dialog ->
                    dialog.setPositiveButtonEnabled(!inProgress)
                    dialog.setNameError(formState.nameError?.asString(context))
                    dialog.setFormError(formState.formError?.asString(context))
                }
            }
        }
    }

    private fun getCreatePlaylistDialogCallbacks(): PlaylistNameDialog.Callbacks =
        object : PlaylistNameDialog.Callbacks {
            override fun onPositiveButtonClicked(dialog1: PlaylistNameDialog, name: String) {
                playingQueueViewModel.submitCreatePlaylist()
            }

            override fun onTextChanged(dialog: PlaylistNameDialog, name: String) {
                playingQueueViewModel.onNameChanged(name)
            }
        }

    private fun handleOverwritePlaylistState(state: OverwritePlaylistState) {
        when (state) {
            is OverwritePlaylistState.Idle -> {
                dismissOverwriteDialog()
            }

            is OverwritePlaylistState.PendingSelection -> {
                val context = requireContext()
                val playlists = state.playlists.sortedBy { it.name.lowercase() }
                if (playlists.isEmpty()) {
                    Toast.makeText(
                        context,
                        R.string.there_are_no_saved_playlists,
                        Toast.LENGTH_LONG
                    ).show()
                    playingQueueViewModel.cancelOverwritePlaylist()
                    return
                }
                val items = playlists.map { it.name }.toTypedArray()
                if (overwriteDialog == null) {
                    val builder = MaterialAlertDialogBuilder(context)
                        .setTitle(R.string.overwrite_playlist)
                        .setItems(items) { _, which ->
                            val selectedPlaylist = playlists[which]
                            playingQueueViewModel.submitOverwritePlaylist(selectedPlaylist)
                        }
                        .setNegativeButton(R.string.cancel) { _, _ ->
                            playingQueueViewModel.cancelOverwritePlaylist()
                        }
                    val dialog = builder.create()
                    dialog.setOnDismissListener {
                        if (overwriteDialog === it) {
                            overwriteDialog = null
                            playingQueueViewModel.cancelOverwritePlaylist()
                        }
                    }
                    dialog.show()
                    overwriteDialog = dialog
                }
            }

            is OverwritePlaylistState.InProgress -> {
                dismissOverwriteDialog()
            }
        }
    }

    private fun dismissOverwriteDialog() {
        overwriteDialog?.let { dialog ->
            if (dialog.isShowing) dialog.dismiss()
        }
        overwriteDialog = null
    }

    private fun handleSavePlaylistEvent(event: SavePlaylistEvent) {
        val context = requireContext()
        when (event) {
            is SavePlaylistEvent.CreateSuccess -> {
                val text = context.getString(R.string.queue_saved_to_playlist, event.name)
                Toast.makeText(context, text, Toast.LENGTH_LONG).show()
            }

            is SavePlaylistEvent.CreateError -> {
                Toast.makeText(context, event.message.asString(context), Toast.LENGTH_LONG).show()
            }

            is SavePlaylistEvent.OverwriteSuccess -> {
                val text = context.getString(R.string.queue_saved_to_playlist, event.name)
                Toast.makeText(context, text, Toast.LENGTH_LONG).show()
            }

            is SavePlaylistEvent.OverwriteError -> {
                Toast.makeText(context, event.message.asString(context), Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun askForSavePlaylist() {
        val context = requireContext()
        val choices = arrayOf(
            getString(R.string.create_new_playlist),
            getString(R.string.overwrite_playlist)
        )
        saveQueueDialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.save_queue_to_playlist)
            .setItems(choices) { _, which ->
                when (which) {
                    0 -> playingQueueViewModel.goToPendingCreatePlaylist()
                    1 -> playingQueueViewModel.goToPendingOverwritePlaylistSelection()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .setOnDismissListener { dialog ->
                if (saveQueueDialog === dialog) saveQueueDialog = null
            }
            .show()
    }

    private fun handleLoadPlaylistState(state: LoadPlaylistState) {
        when (state) {
            is LoadPlaylistState.Idle -> {
                dismissLoadPlaylistsDialogs()
            }

            is LoadPlaylistState.PendingSelection -> {
                dismissConfirmationDialog()
                val context = requireContext()
                val playlists = state.playlists
                if (playlists.isEmpty()) {
                    Toast.makeText(
                        context,
                        R.string.there_are_no_saved_playlists,
                        Toast.LENGTH_LONG
                    ).show()
                    playingQueueViewModel.cancelLoadPlaylist()
                    return
                }
                val items = playlists.map { it.name }.toTypedArray()
                if (loadPlaylistDialog == null) {
                    val builder = MaterialAlertDialogBuilder(context)
                        .setTitle(R.string.load_playlist_to_queue)
                        //.setMessage("Choose a playlist to load") // cannot have both message and list
                        .setItems(items) { _, which ->
                            val selectedPlaylist = playlists[which]
                            playingQueueViewModel.selectPlaylistToLoad(selectedPlaylist)
                        }
                        // The button dismisses the dialog without cancelling it
                        .setNegativeButton(R.string.cancel) { _, _ ->
                            playingQueueViewModel.cancelLoadPlaylist()
                        }
                    val dialog = builder.create()
                    dialog.setOnCancelListener {
                        playingQueueViewModel.cancelLoadPlaylist()
                    }
                    dialog.setOnDismissListener {
                        if (loadPlaylistDialog === it) loadPlaylistDialog = null
                    }
                    dialog.show()
                    loadPlaylistDialog = dialog
                }
            }

            is LoadPlaylistState.PendingConfirmation -> {
                dismissSelectionDialog()
                val context = requireContext()
                val playlist = state.playlist
                val name = playlist.name
                if (loadConfirmationDialog == null) {
                    val dialog = MaterialAlertDialogBuilder(context)
                        .setTitle(getString(R.string.load_playlist_with_name, name))
                        .setMessage(getString(R.string.load_playlist_confirmation, name))
                        .setPositiveButton(R.string.load) { _, _ ->
                            playingQueueViewModel.confirmLoadPlaylist(playlist)
                        }
                        .setNegativeButton(R.string.cancel, null)
                        .create()
                    dialog.setOnDismissListener {
                        if (loadConfirmationDialog === it) {
                            loadConfirmationDialog = null
                            playingQueueViewModel.cancelLoadPlaylist()
                        }
                    }
                    dialog.show()
                    loadConfirmationDialog = dialog
                }
            }

            is LoadPlaylistState.InProgress -> {
                dismissLoadPlaylistsDialogs()
            }
        }
    }

    private fun handleLoadPlaylistEvent(event: LoadPlaylistEvent) {
        val context = requireContext()
        when (event) {
            is LoadPlaylistEvent.Success -> {
                val text = getString(R.string.success_playlist_loaded_to_queue, event.playlistName)
                Toast.makeText(context, text, Toast.LENGTH_LONG).show()
            }

            is LoadPlaylistEvent.Error -> {
                Toast.makeText(context, event.message.asString(context), Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun dismissSelectionDialog() {
        loadPlaylistDialog?.let { dialog ->
            if (dialog.isShowing) dialog.dismiss()
        }
        loadPlaylistDialog = null
    }

    private fun dismissConfirmationDialog() {
        loadConfirmationDialog?.let { dialog ->
            if (dialog.isShowing) dialog.dismiss()
        }
        loadConfirmationDialog = null
    }

    private fun dismissLoadPlaylistsDialogs() {
        dismissSelectionDialog()
        dismissConfirmationDialog()
    }

    /**
     * Hides the items that need a non-empty queue. Changes the existing items in place, so the
     * menu does not have to be recreated when the queue changes.
     */
    private fun updateQueueMenuItems(menu: Menu) {
        menu.findItem(R.id.action_save_playlist)?.isVisible = !queueEmpty
        menu.findItem(R.id.action_clear_queue)?.isVisible = !queueEmpty
    }

    private fun getMenuProvider(): MenuProvider {
        return object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menu.clear()
                menuInflater.inflate(R.menu.queue, menu)
                updateQueueMenuItems(menu)
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                when (menuItem.itemId) {
                    R.id.action_save_playlist -> {
                        askForSavePlaylist()
                        return true
                    }

                    R.id.action_load_playlist -> {
                        playingQueueViewModel.goToPendingLoadPlaylistSelection()
                        return true
                    }

                    R.id.action_clear_queue -> {
                        musicViewModel.clearQueue()
                        return true
                    }

                    else -> return false
                }
            }
        }
    }

    private class PlayingQueueAdapter(fragment: Fragment) : FragmentStateAdapter(fragment) {
        override fun getItemCount(): Int = 2

        override fun createFragment(position: Int): Fragment {
            return when (position) {
                0 -> {
                    PlayingFragmentPart.newInstance()
                }

                1 -> {
                    QueueFragment.newInstance()
                }

                else -> throw IllegalStateException("Unexpected position $position")
            }
        }
    }
}
