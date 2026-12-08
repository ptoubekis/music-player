package com.ptoubekis.musicplayer.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SearchView;
import androidx.core.graphics.Insets;
import androidx.core.view.MenuProvider;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;

import com.google.android.material.snackbar.Snackbar;
import com.ptoubekis.musicplayer.data.PlaylistItem;
import com.ptoubekis.musicplayer.data.Song;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.loadingindicator.LoadingIndicator;
import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.SearchResults;
import com.ptoubekis.musicplayer.viewmodels.MusicViewModel;
import com.ptoubekis.musicplayer.viewmodels.SearchViewModel;

import java.util.List;

public class SearchFragment extends Fragment {

    private FragmentActivity activity;
    private MusicViewModel musicViewModel;
    private SearchViewModel searchViewModel;
    private AddToPlaylistController addToPlaylist;
    private SongMenu songMenu;

    private RecyclerView recyclerLibrary;
    private RecyclerView recyclerPlaylists;
    private TextView queryOverviewText;
    private TextView emptyResultsText;
    private View scrollView;
    private View sectionLibrary;
    private View sectionPlaylists;
    private Button viewAllLibraryButton;
    private Button viewAllPlaylistsButton;
    private TextView libraryHeader;
    private TextView playlistsHeader;
    private SearchView searchView;
    private LoadingIndicator loadingIndicator;

    private SearchResults searchResults;
    private String savedQuery;
    // Whether the search view had focus when the fragment stopped
    private boolean searchHadFocus;
    // Whether the search view takes focus when it is created
    private boolean shouldRequestFocus;

    private static final String SAVED_QUERY_KEY = "saved_query";
    private static final String SEARCH_FOCUSED_KEY = "search_focused";
    private static final int SAMPLE_RESULTS_COUNT = 5;
    @SuppressWarnings("unused")
    private static final String TAG = "SearchFragment";

    public SearchFragment() {
        super();
    }

    public static SearchFragment newInstance() {
        return new SearchFragment();
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        activity = requireActivity();
        musicViewModel = new ViewModelProvider(activity, MusicViewModel.FACTORY).get(MusicViewModel.class);
        searchViewModel = SearchViewModel.forSearchDestination(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_search_results, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        addToPlaylist = AddToPlaylistController.attach(this);
        songMenu = new SongMenu(this, addToPlaylist);

        LifecycleOwner viewLifecycleOwner = getViewLifecycleOwner();
        activity.addMenuProvider(getMenuProvider(), viewLifecycleOwner, Lifecycle.State.RESUMED);

        Context context = getContext();

        scrollView = view.findViewById(R.id.scroll_view);

        // Library Section
        sectionLibrary = view.findViewById(R.id.section_library);
        recyclerLibrary = view.findViewById(R.id.recycler_library);
        recyclerLibrary.setLayoutManager(new LinearLayoutManager(context));
        recyclerLibrary.setNestedScrollingEnabled(false);
        viewAllLibraryButton = view.findViewById(R.id.button_view_all_library);
        viewAllLibraryButton.setOnClickListener(v ->
                getInnerNavController(v).navigate(R.id.action_searchFragment_to_libraryResultsFragment)
        );
        libraryHeader = view.findViewById(R.id.header_library);

        // Playlists Section
        sectionPlaylists = view.findViewById(R.id.section_playlists);
        recyclerPlaylists = view.findViewById(R.id.recycler_playlists);
        recyclerPlaylists.setLayoutManager(new LinearLayoutManager(context));
        recyclerPlaylists.setNestedScrollingEnabled(false);
        viewAllPlaylistsButton = view.findViewById(R.id.button_view_all_playlists);
        viewAllPlaylistsButton.setOnClickListener(v ->
                getInnerNavController(v).navigate(R.id.action_searchFragment_to_playlistResultsFragment)
        );
        playlistsHeader = view.findViewById(R.id.header_playlists);

        queryOverviewText = view.findViewById(R.id.text_query_overview);

        emptyResultsText = view.findViewById(R.id.text_empty_results);
        emptyResultsText.setVisibility(View.GONE);

        loadingIndicator = view.findViewById(R.id.loading_indicator);
        loadingIndicator.setVisibility(View.GONE);

        OuterNavigation.<String>observeResult(this, ExternalItemFormFragment.FORM_RESULT, message -> {
            if (!message.isEmpty()) {
                Snackbar.make(view, message, Snackbar.LENGTH_SHORT).show();
            }
        });

        searchViewModel.getSearchResults().observe(viewLifecycleOwner, results -> {
            searchResults = results;
            updateUi();
        });
        searchViewModel.getSearchState().observe(viewLifecycleOwner, state -> {
            if (state instanceof SearchViewModel.SearchState.Pending) {
                loadingIndicator.setVisibility(View.VISIBLE);
                scrollView.setVisibility(View.GONE);
                emptyResultsText.setVisibility(View.GONE);
            } else {
                loadingIndicator.setVisibility(View.GONE);
                updateUi();
            }
        });

        ViewCompat.setOnApplyWindowInsetsListener(view, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), insets.bottom);
            return windowInsets;
        });
    }

    private NavController getInnerNavController(View view) {
        return Navigation.findNavController(view);
    }

    private SongAdapter.Callbacks getSongAdapterCallbacks(List<Song> songs) {
        return new SongAdapter.Callbacks() {
            @Override
            public int getItemsCount() {
                return Math.min(SAMPLE_RESULTS_COUNT, songs.size());
            }

            @Override
            public Song getItemAt(int index) {
                return songs.get(index);
            }

            @Override
            public void onItemClick(int index) {
                songMenu.show(getItemAt(index));
            }
        };
    }

    private PlaylistItemAdapter.Callbacks getPlaylistAdapterCallbacks(List<PlaylistItem> items) {
        PlaylistItemMenu itemMenu = new PlaylistItemMenu(this, addToPlaylist,
                R.id.action_searchFragment_to_playlistViewerFragment);
        return new PlaylistItemAdapter.Callbacks() {
            @Override
            public int getItemsCount() {
                return Math.min(SAMPLE_RESULTS_COUNT, items.size());
            }

            @Override
            public PlaylistItem getItemAt(int index) {
                return items.get(index);
            }

            @Override
            public void onItemClick(PlaylistItem item) {
                itemMenu.show(item);
            }
        };
    }

    private void updateUi() {
        Context context = getContext();
        if (context == null || searchResults == null) {
            scrollView.setVisibility(View.GONE);
            emptyResultsText.setVisibility(View.VISIBLE);
            emptyResultsText.setText(R.string.search_prompt);
            return;
        }

        List<Song> libraryResults = searchResults.getLibraryResults();
        List<PlaylistItem> playlistResults = searchResults.getPlaylistResults();

        // No results case
        if (libraryResults.isEmpty() && playlistResults.isEmpty()) {
            scrollView.setVisibility(View.GONE);
            emptyResultsText.setVisibility(View.VISIBLE);
            emptyResultsText.setText(getString(R.string.empty_search_results, searchResults.getQuery()));
            return;
        }

        scrollView.setVisibility(View.VISIBLE);
        emptyResultsText.setVisibility(View.GONE);

        queryOverviewText.setText(getString(R.string.results_for_query, searchResults.getQuery()));

        // Update Library Section
        if (!libraryResults.isEmpty()) {
            sectionLibrary.setVisibility(View.VISIBLE);
            SongAdapter songAdapter = new SongAdapter(context, getSongAdapterCallbacks(libraryResults));
            recyclerLibrary.setAdapter(songAdapter);
            //viewAllLibraryButton.setVisibility(libraryResults.size() > SAMPLE_RESULTS_COUNT ? View.VISIBLE : View.GONE);
            viewAllLibraryButton.setVisibility(View.VISIBLE);
            String text = getString(R.string.search_library_header, libraryResults.size());
            libraryHeader.setText(text);
        } else {
            sectionLibrary.setVisibility(View.GONE);
        }

        // Update Playlists Section
        if (!playlistResults.isEmpty()) {
            sectionPlaylists.setVisibility(View.VISIBLE);
            PlaylistItemAdapter playlistItemAdapter = new PlaylistItemAdapter(getPlaylistAdapterCallbacks(playlistResults));
            recyclerPlaylists.setAdapter(playlistItemAdapter);
            //viewAllPlaylistsButton.setVisibility(playlistResults.size() > SAMPLE_RESULTS_COUNT ? View.VISIBLE : View.GONE);
            viewAllPlaylistsButton.setVisibility(View.VISIBLE);
            String text = getString(R.string.search_playlists_header, playlistResults.size());
            playlistsHeader.setText(text);
        } else {
            sectionPlaylists.setVisibility(View.GONE);
        }
    }

    @NonNull
    private MenuProvider getMenuProvider() {
        return new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menu.clear();
                menuInflater.inflate(R.menu.search, menu);

                MenuItem searchItem = menu.findItem(R.id.action_search);
                if (searchItem != null) {
                    searchView = (SearchView) searchItem.getActionView();
                    if (searchView != null) {
                        // Always expanded: the close button only clears the query, and the field
                        // fills the toolbar, taking the place of the title
                        searchView.setIconifiedByDefault(false);
                        searchView.setMaxWidth(Integer.MAX_VALUE);
                        searchView.setQueryHint(getString(R.string.search));
                        if (savedQuery != null) {
                            searchView.setQuery(savedQuery, false);
                        }
                        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
                            @Override
                            public boolean onQueryTextSubmit(String query) {
                                searchViewModel.search(query);
                                searchView.clearFocus();
                                return true;
                            }

                            @Override
                            public boolean onQueryTextChange(String newText) {
                                return false;
                            }
                        });
                        // The menu is created again whenever it is invalidated, so focus is
                        // requested only once for each view
                        if (shouldRequestFocus) {
                            shouldRequestFocus = false;
                            showKeyboard(searchView);
                        }
                    }
                }
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem menuItem) {
                return false;
            }
        };
    }

    @Override
    public void onPause() {
        super.onPause();
        if (searchView != null) {
            CharSequence query = searchView.getQuery();
            if (query != null) {
                savedQuery = query.toString();
            }
        }
    }

    @Override
    public void onStop() {
        // Recorded before the focus is cleared, as the state is saved after the fragment stops
        searchHadFocus = searchView != null && searchView.hasFocus();
        hideKeyboard();
        super.onStop();
    }

    private void showKeyboard(@NonNull SearchView view) {
        view.requestFocus();
        // Posted, so that the view is attached to the window when the keyboard is requested
        view.post(() -> WindowCompat.getInsetsController(activity.getWindow(), view)
                .show(WindowInsetsCompat.Type.ime()));
    }

    private void hideKeyboard() {
        if (searchView != null) {
            searchView.clearFocus();
            InputMethodManager inputMethodManager =
                    (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            inputMethodManager.hideSoftInputFromWindow(searchView.getWindowToken(), 0);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (searchView != null) {
            CharSequence query = searchView.getQuery();
            if (query != null) {
                outState.putString(SAVED_QUERY_KEY, query.toString());
            }
        }
        outState.putBoolean(SEARCH_FOCUSED_KEY, searchHadFocus);
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        boolean restoredFocus = false;
        if (savedInstanceState != null) {
            savedQuery = savedInstanceState.getString(SAVED_QUERY_KEY);
            restoredFocus = savedInstanceState.getBoolean(SEARCH_FOCUSED_KEY);
        }
        // The field takes focus when there is no search yet, or when it had focus before the
        // fragment was recreated. Not when navigating back to it, when there is no saved state.
        shouldRequestFocus = restoredFocus
                || searchViewModel.getSearchState().getValue() instanceof SearchViewModel.SearchState.Idle;
    }

}
