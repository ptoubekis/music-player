package com.ptoubekis.musicplayer.ui;

import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.MenuProvider;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.Lifecycle;
import androidx.navigation.NavBackStackEntry;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.UiText;
import com.ptoubekis.musicplayer.data.RadioStation;
import com.ptoubekis.musicplayer.validation.RequiredValidation;
import com.ptoubekis.musicplayer.validation.UrlValidation;
import com.ptoubekis.musicplayer.validation.Validator;

public class EditRadioStationFragment extends Fragment {

    /** Argument with the station to edit. When missing, a new station is created. */
    public static final String RADIO_STATION_KEY = "radioStation";
    /** Argument with the position of the edited station, or -1 for a new one. */
    public static final String POSITION_KEY = "position";
    /**
     * Key of the result set on the previous back stack entry. The result is a {@link Bundle}
     * containing the saved station under {@link #RADIO_STATION_KEY} and its position under
     * {@link #POSITION_KEY}.
     */
    public static final String RESULT_KEY = "radio_station_result";

    private EditText nameEditText;
    private EditText urlEditText;
    private int position = -1;
    private Validator validator;
    private final MenuProvider menuProvider = getMenuProvider();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_edit_radio_station, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        FragmentActivity activity = requireActivity();
        activity.addMenuProvider(menuProvider, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        nameEditText = view.findViewById(R.id.edit_name);
        urlEditText = view.findViewById(R.id.edit_url);
        Button saveButton = view.findViewById(R.id.button_save);
        Button cancelButton = view.findViewById(R.id.button_cancel);
        View scrollView = view.findViewById(R.id.scroll_view);

        validator = new Validator();
        validator.register(nameEditText, new RequiredValidation());
        validator.register(urlEditText, new RequiredValidation());
        validator.register(urlEditText, new UrlValidation());

        // Arguments
        Bundle args = getArguments();
        RadioStation station = null;
        if (args != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                station = args.getParcelable(RADIO_STATION_KEY, RadioStation.class);
            } else {
                //noinspection deprecation
                station = args.getParcelable(RADIO_STATION_KEY);
            }
            position = args.getInt(POSITION_KEY, -1);
        }
        boolean isEditing = (station != null);
        // Restored text views keep their own state, so only set the initial data once
        if (isEditing && savedInstanceState == null) {
            nameEditText.setText(station.getName());
            urlEditText.setText(station.getUri().toString());
        }
        // Toolbar. The destination has no label, so the title is set here.
        Toolbar toolbar = view.findViewById(R.id.toolbar);
        Toolbars.setUp(this, toolbar, NavHostFragment.findNavController(this), R.id.mainFragment);
        toolbar.setTitle(isEditing ? R.string.edit_radio_station : R.string.add_radio_station);

        cancelButton.setOnClickListener(v -> NavHostFragment.findNavController(this).popBackStack());
        saveButton.setOnClickListener(v -> save());

        // Insets
        // The app bar handles the top inset.
        final int insetsMask = WindowInsetsCompat.Type.systemBars()
                | WindowInsetsCompat.Type.displayCutout()
                | WindowInsetsCompat.Type.ime();
        ViewCompat.setOnApplyWindowInsetsListener(scrollView, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(insetsMask);
            v.setPadding(insets.left, 0, insets.right, insets.bottom);
            return windowInsets.inset(insets.left, 0, insets.right, insets.bottom);
        });
    }

    private boolean validate() {
        validator.validate();

        Context context = requireContext();
        UiText nameError = validator.getError(nameEditText);
        nameEditText.setError(nameError != null ? nameError.asString(context) : null);
        UiText urlError = validator.getError(urlEditText);
        urlEditText.setError(urlError != null ? urlError.asString(context) : null);

        EditText errorEditText = validator.getFirstErrorField();
        if (errorEditText != null) {
            errorEditText.requestFocus();
        }

        return !validator.hasErrors();
    }

    private void save() {
        if (validate()) {
            String name = nameEditText.getText().toString().trim();
            String url = urlEditText.getText().toString().trim();

            Uri uri = Uri.parse(url);
            RadioStation station = new RadioStation(name, uri);
            Bundle result = new Bundle();
            result.putParcelable(RADIO_STATION_KEY, station);
            result.putInt(POSITION_KEY, position);

            NavController navController = NavHostFragment.findNavController(this);
            NavBackStackEntry previousBackStackEntry = navController.getPreviousBackStackEntry();
            if (previousBackStackEntry != null) {
                previousBackStackEntry.getSavedStateHandle().set(RESULT_KEY, result);
            }
            navController.popBackStack();
        }
    }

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
