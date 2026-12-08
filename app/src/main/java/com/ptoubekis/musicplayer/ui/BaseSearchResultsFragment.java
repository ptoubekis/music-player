package com.ptoubekis.musicplayer.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.MenuProvider;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.SearchResults;
import com.ptoubekis.musicplayer.viewmodels.SearchViewModel;

public abstract class BaseSearchResultsFragment extends Fragment {

    public static final int TYPE_LIBRARY = 0;
    public static final int TYPE_PLAYLISTS = 1;

    protected RecyclerView recyclerView;
    protected SearchResults results;
    protected SearchViewModel searchViewModel;
    private final MenuProvider menuProvider = getMenuProvider();

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        searchViewModel = SearchViewModel.forSearchDestination(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_search_results_all, container, false);

        // Provide a menu for this fragment
        AppCompatActivity activity = (AppCompatActivity) requireActivity();
        activity.addMenuProvider(menuProvider, getViewLifecycleOwner(),
                androidx.lifecycle.Lifecycle.State.RESUMED);

        recyclerView = view.findViewById(R.id.recycler_view);
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));

        setupAdapter();

        TextView queryOverviewText = view.findViewById(R.id.text_query_overview);
        searchViewModel.getSearchResults().observe(getViewLifecycleOwner(), searchResults -> {
            results = searchResults;
            if (results != null) {
                queryOverviewText.setText(getString(R.string.results_for_query, results.getQuery()));
                updateAdapter();
            }
        });

        ViewCompat.setOnApplyWindowInsetsListener(view, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), insets.bottom);
            return windowInsets;
        });

        return view;
    }

    protected abstract void setupAdapter();

    protected abstract void updateAdapter();

    protected abstract int getActionBarTitleResId();

    protected MenuProvider getMenuProvider() {
        return new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                menu.clear();
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem item) {
                return false;
            }
        };
    }
}
