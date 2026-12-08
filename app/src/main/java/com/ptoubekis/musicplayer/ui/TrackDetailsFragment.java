package com.ptoubekis.musicplayer.ui;

import android.content.Context;
import android.os.Bundle;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.MenuProvider;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.TrackMetadata;
import com.ptoubekis.musicplayer.data.Song;
import com.ptoubekis.musicplayer.viewmodels.TrackDetailsState;
import com.ptoubekis.musicplayer.viewmodels.TrackDetailsViewModel;

/**
 * Shows the metadata of a library track, each value below its label.
 */
public class TrackDetailsFragment extends Fragment {

    /**
     * Argument with the media id of the track.
     */
    public static final String MEDIA_ID_KEY = "mediaId";

    private View bodyLayout;
    private ImageView albumArtImageView;
    private TextView titleTextView;
    private TextView artistTextView;
    private ViewGroup detailsLayout;
    private View progressView;
    private View notFoundView;

    /**
     * Opens the details of the track with the given media id. The fragment must be shown in the
     * main fragment, which is the destination of the outer navigation that opens the details.
     */
    public static void open(@NonNull Fragment fragment, long mediaId) {
        Bundle args = new Bundle();
        args.putLong(MEDIA_ID_KEY, mediaId);
        OuterNavigation.getOuterNavController(fragment)
                .navigate(R.id.action_mainFragment_to_trackDetailsFragment, args);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_track_details, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        requireActivity().addMenuProvider(getMenuProvider(), getViewLifecycleOwner(),
                Lifecycle.State.RESUMED);

        bodyLayout = view.findViewById(R.id.layout_body);
        albumArtImageView = view.findViewById(R.id.image_album);
        titleTextView = view.findViewById(R.id.text_title);
        artistTextView = view.findViewById(R.id.text_artist);
        detailsLayout = view.findViewById(R.id.layout_details);
        progressView = view.findViewById(R.id.progress);
        notFoundView = view.findViewById(R.id.text_not_found);

        // Toolbar. The destination has no label, so the title is set here.
        Toolbar toolbar = view.findViewById(R.id.toolbar);
        Toolbars.setUp(this, toolbar, NavHostFragment.findNavController(this), R.id.mainFragment);
        toolbar.setTitle(R.string.track_details);

        // The app bar handles the top inset. Margins rather than padding, so that the content
        // is not drawn behind the system bars while scrolling.
        final int insetsMask = WindowInsetsCompat.Type.systemBars()
                | WindowInsetsCompat.Type.displayCutout();
        ViewCompat.setOnApplyWindowInsetsListener(bodyLayout, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(insetsMask);
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
            mlp.leftMargin = insets.left;
            mlp.rightMargin = insets.right;
            mlp.bottomMargin = insets.bottom;
            v.setLayoutParams(mlp);
            return windowInsets.inset(insets.left, 0, insets.right, insets.bottom);
        });

        Bundle args = getArguments();
        long mediaId = args != null ? args.getLong(MEDIA_ID_KEY, Song.MEDIA_ID_UNKNOWN)
                : Song.MEDIA_ID_UNKNOWN;
        TrackDetailsViewModel viewModel = new ViewModelProvider(this,
                TrackDetailsViewModel.factory(mediaId)).get(TrackDetailsViewModel.class);
        viewModel.getState().observe(getViewLifecycleOwner(), this::onStateChanged);
    }

    private void onStateChanged(@NonNull TrackDetailsState state) {
        progressView.setVisibility(state instanceof TrackDetailsState.Loading
                ? View.VISIBLE : View.GONE);
        notFoundView.setVisibility(state instanceof TrackDetailsState.NotFound
                ? View.VISIBLE : View.GONE);
        boolean loaded = state instanceof TrackDetailsState.Loaded;
        bodyLayout.setVisibility(loaded ? View.VISIBLE : View.GONE);
        detailsLayout.removeAllViews();
        if (loaded) {
            showMetadata(((TrackDetailsState.Loaded) state).getMetadata());
        }
    }

    private void showMetadata(@NonNull TrackMetadata metadata) {
        Context context = requireContext();
        // Header
        AlbumArt.load(albumArtImageView, metadata.getAlbumId());
        String title = metadata.getTitle();
        titleTextView.setText(title == null || title.isBlank()
                ? getString(R.string.untitled) : title);
        String artist = metadata.getArtist();
        artistTextView.setText(artist == null || artist.isBlank()
                ? getString(R.string.unknown) : artist);
        // Rows
        addRow(R.string.album, metadata.getAlbum());
        addRow(R.string.track_number, numberToString(metadata.getTrackNumber()));
        addRow(R.string.disc_number, numberToString(metadata.getDiscNumber()));
        addRow(R.string.year, numberToString(metadata.getYear()));
        int duration = metadata.getDuration();
        addRow(R.string.duration,
                duration != TrackMetadata.UNKNOWN ? Song.millisToString(duration) : null);
        addRow(R.string.file_name, metadata.getFileName());
        addRow(R.string.folder, metadata.getFolder());
        long size = metadata.getSize();
        addRow(R.string.file_size, size != TrackMetadata.UNKNOWN
                ? Formatter.formatShortFileSize(context, size) : null);
        addRow(R.string.format, metadata.getMimeType());
        long dateAdded = metadata.getDateAdded();
        addRow(R.string.date_added, dateAdded != TrackMetadata.UNKNOWN
                ? new DateFormatter().timestampToString(dateAdded) : null);
    }

    /**
     * Adds a row with the label and the value, showing "Unknown" if the value is missing.
     */
    private void addRow(@StringRes int labelId, @Nullable String value) {
        View row = getLayoutInflater().inflate(R.layout.item_detail, detailsLayout, false);
        ((TextView) row.findViewById(R.id.text_label)).setText(labelId);
        ((TextView) row.findViewById(R.id.text_value)).setText(
                value == null || value.isBlank() ? getString(R.string.unknown) : value);
        detailsLayout.addView(row);
    }

    @Nullable
    private static String numberToString(int number) {
        return number != TrackMetadata.UNKNOWN ? String.valueOf(number) : null;
    }

    @NonNull
    private MenuProvider getMenuProvider() {
        return new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menu.clear();
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                return false;
            }
        };
    }
}
