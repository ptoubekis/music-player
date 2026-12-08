package com.ptoubekis.musicplayer.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.navigationrail.NavigationRailView;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.ptoubekis.musicplayer.R;

public class LibraryFragment extends Fragment implements ActionModeHost {

    // The sections are shown by tabs in portrait and by a navigation rail in landscape, so exactly
    // one of the two is set
    @Nullable
    private TabLayout tabLayout;
    @Nullable
    private NavigationRailView navigationRail;
    private ViewPager2 viewPager;
    // Keeps the rail's bottom in view, see setUpNavigationRail()
    @Nullable
    private AppBarLayout appBarLayout;
    @Nullable
    private AppBarLayout.OnOffsetChangedListener appBarOffsetListener;
    private static final String ACTIVE_TAB_KEY = "library_selected_tab";
    private static final int TAB_ALBUMS = 0;
    private static final int TAB_ARTISTS = 1;
    private static final int TAB_PLAYLISTS = 2;
    private static final int TAB_RADIO = 3;
    private static final int TAB_COUNT = 4;
    public static final String PREFERENCES_KEY = "preferences";

    public static LibraryFragment newInstance() {
        return new LibraryFragment();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_library, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Get activity
        FragmentActivity activity = requireActivity();
        // UI components
        tabLayout = view.findViewById(R.id.tab_layout);
        navigationRail = view.findViewById(R.id.navigation_rail);
        viewPager = view.findViewById(R.id.viewPager);

        LibraryFragmentStateAdapter stateAdapter = new LibraryFragmentStateAdapter(this);
        viewPager.setAdapter(stateAdapter);
        if (tabLayout != null) {
            setUpTabs(tabLayout);
        }
        if (navigationRail != null) {
            setUpNavigationRail(navigationRail);
        }
        // The app bar may have scrolled away, and the new page may not be scrollable
        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                AppBarHost.expandAppBar(LibraryFragment.this);
            }
        });
        // Read last active tab from shared preferences
        SharedPreferences sharedPref = activity.getSharedPreferences(PREFERENCES_KEY, Context.MODE_PRIVATE);
        final int defaultTab = TAB_ALBUMS;
        int currentItem = sharedPref.getInt(ACTIVE_TAB_KEY, defaultTab);
        if (currentItem < 0 || currentItem >= TAB_COUNT) {
            currentItem = defaultTab;
        }
        viewPager.setCurrentItem(currentItem, false);
    }

    private void setUpTabs(@NonNull TabLayout tabLayout) {
        // Link tab layout with view pager
        new TabLayoutMediator(tabLayout, viewPager, (tab, position) -> {
            if (position == TAB_ALBUMS) {
                tab.setText(R.string.albums);
            } else if (position == TAB_ARTISTS) {
                tab.setText(R.string.artists);
            } else if (position == TAB_PLAYLISTS) {
                tab.setText(R.string.playlists);
            } else {
                tab.setText(R.string.radio);
            }
        }).attach();
        TabTooltips.remove(tabLayout, viewPager);
    }

    private void setUpNavigationRail(@NonNull NavigationRailView navigationRail) {
        // The pages are changed only from the rail, not by swiping
        viewPager.setUserInputEnabled(false);
        // The rail's items are in the order of the pages
        Menu menu = navigationRail.getMenu();
        navigationRail.setOnItemSelectedListener(item -> {
            viewPager.setCurrentItem(positionOf(menu, item), false);
            return true;
        });
        navigationRail.setOnItemReselectedListener(item -> {
        });
        // While the app bar is shown, the bottom of the content is out of view when the app bar
        // can scroll away (see AppBarHost.getAppBarLayout()). The lists bring it into view as they
        // scroll, but the rail would then show its last items out of view and not scroll to them,
        // so its bottom margin keeps it within the visible area.
        AppBarHost appBarHost = AppBarHost.find(this);
        if (appBarHost != null) {
            appBarLayout = appBarHost.getAppBarLayout();
            appBarOffsetListener = (appBar, verticalOffset) -> {
                int hiddenHeight = appBar.getTotalScrollRange() + verticalOffset;
                ViewGroup.MarginLayoutParams params =
                        (ViewGroup.MarginLayoutParams) navigationRail.getLayoutParams();
                if (params.bottomMargin != hiddenHeight) {
                    params.bottomMargin = hiddenHeight;
                    navigationRail.setLayoutParams(params);
                }
            };
            appBarLayout.addOnOffsetChangedListener(appBarOffsetListener);
        }
        // Check the item of the current page. Checking it doesn't call the listener above.
        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                menu.getItem(position).setChecked(true);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (appBarLayout != null && appBarOffsetListener != null) {
            appBarLayout.removeOnOffsetChangedListener(appBarOffsetListener);
        }
        appBarLayout = null;
        appBarOffsetListener = null;
    }

    private static int positionOf(@NonNull Menu menu, @NonNull MenuItem item) {
        for (int i = 0; i < menu.size(); i++) {
            if (menu.getItem(i) == item) {
                return i;
            }
        }
        throw new IllegalArgumentException("Item not in the menu");
    }

    private void enableTabNavigation(boolean enabled) {
        if (tabLayout != null) {
            enableTabs(tabLayout, enabled);
        }
        if (navigationRail != null) {
            // The item views take their enabled state from the menu items
            Menu menu = navigationRail.getMenu();
            for (int i = 0; i < menu.size(); i++) {
                menu.getItem(i).setEnabled(enabled);
            }
        }
        // Swiping between the pages is only available with the tabs
        viewPager.setUserInputEnabled(enabled && navigationRail == null);
    }

    private void enableTabs(@NonNull TabLayout tabLayout, boolean enabled) {
        // Enable/disable the tabs. The enabled state is set on the whole tab layout tree, as the
        // tab views handle the clicks and their text views show the state, and the tab layout
        // doesn't pass its state to them.
        setEnabledRecursively(tabLayout, enabled);
        // The indicator's color doesn't follow the state, so it's set for it
        ColorStateList indicatorColors = ContextCompat.getColorStateList(requireContext(),
                R.color.selector_tab_indicator_color);
        if (indicatorColors != null) {
            int[] state = enabled ? new int[]{android.R.attr.state_enabled} : new int[0];
            tabLayout.setSelectedTabIndicatorColor(
                    indicatorColors.getColorForState(state, indicatorColors.getDefaultColor()));
        }
    }

    private static void setEnabledRecursively(View view, boolean enabled) {
        view.setEnabled(enabled);
        if (view instanceof ViewGroup viewGroup) {
            for (int i = 0; i < viewGroup.getChildCount(); i++) {
                setEnabledRecursively(viewGroup.getChildAt(i), enabled);
            }
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        Context context = getContext();
        if (context != null) {
            SharedPreferences sharedPref = context.getSharedPreferences(PREFERENCES_KEY, Context.MODE_PRIVATE);
            SharedPreferences.Editor editor = sharedPref.edit();
            editor.putInt(ACTIVE_TAB_KEY, viewPager.getCurrentItem());
            editor.apply();
        }
    }

    @Override
    public void onActionModeStarted(boolean hasBottomBar) {
        enableTabNavigation(false);
    }

    @Override
    public void onActionModeDestroyed(long bottomBarExitDuration, @NonNull Runnable onSettled) {
        enableTabNavigation(true);
        onSettled.run();
    }

    private static class LibraryFragmentStateAdapter extends FragmentStateAdapter {

        public LibraryFragmentStateAdapter(@NonNull Fragment fragment) {
            super(fragment);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            if (position == TAB_ALBUMS) {
                return new AlbumsFragment();
            }
            if (position == TAB_ARTISTS) {
                return new ArtistsFragment();
            }
            if (position == TAB_PLAYLISTS) {
                return new PlaylistsFragment();
            }
            if (position == TAB_RADIO) {
                return RadioListFragment.newInstance();
            }
            throw new RuntimeException("Invalid position");
        }

        @Override
        public int getItemCount() {
            return TAB_COUNT;
        }
    }
}
