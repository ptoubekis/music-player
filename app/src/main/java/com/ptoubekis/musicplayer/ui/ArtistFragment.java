package com.ptoubekis.musicplayer.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.ptoubekis.musicplayer.R;

/**
 * Shows the tracks and the albums of an artist of the library, in two tabs.
 */
public class ArtistFragment extends Fragment {

    /** Argument with the artist's name. When missing or null, the tracks with no artist are shown. */
    public static final String ARTIST_NAME_KEY = "artistName";

    private static final int TAB_TRACKS = 0;
    private static final int TAB_ALBUMS = 1;
    private static final int TAB_COUNT = 2;

    /** Returns the name of the artist, or null for the tracks with no artist. */
    @Nullable
    public String getArtistName() {
        Bundle args = getArguments();
        return args == null ? null : args.getString(ARTIST_NAME_KEY);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_artist, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Menu
        SearchMenuProvider.addTo(this, R.id.action_artistFragment_to_searchFragment);

        // Title of the main fragment's toolbar. The destination has no label, so it is set here.
        ActionBar actionBar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (actionBar != null) {
            String name = getArtistName();
            actionBar.setTitle(name != null ? name : getString(R.string.unknown));
        }

        // Tabs
        TabLayout tabLayout = view.findViewById(R.id.tab_layout);
        ViewPager2 viewPager = view.findViewById(R.id.viewPager);
        viewPager.setAdapter(new ArtistFragmentStateAdapter(this));
        new TabLayoutMediator(tabLayout, viewPager, (tab, position) ->
                tab.setText(position == TAB_TRACKS ? R.string.tracks : R.string.albums)
        ).attach();
        TabTooltips.remove(tabLayout, viewPager);
    }

    private static class ArtistFragmentStateAdapter extends FragmentStateAdapter {

        ArtistFragmentStateAdapter(@NonNull Fragment fragment) {
            super(fragment);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            if (position == TAB_TRACKS) {
                return new ArtistTracksFragment();
            }
            if (position == TAB_ALBUMS) {
                return new ArtistAlbumsFragment();
            }
            throw new IllegalArgumentException("Invalid position " + position);
        }

        @Override
        public int getItemCount() {
            return TAB_COUNT;
        }
    }
}
