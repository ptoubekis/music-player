package com.ptoubekis.musicplayer.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.annotation.VisibleForTesting;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.MenuProvider;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavBackStackEntry;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.textfield.TextInputEditText;
import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.StringResource;
import com.ptoubekis.musicplayer.UiText;
import com.ptoubekis.musicplayer.data.Event;
import com.ptoubekis.musicplayer.data.PlaylistItem;
import com.ptoubekis.musicplayer.validation.UrlValidation;
import com.ptoubekis.musicplayer.validation.ValidationRule;
import com.ptoubekis.musicplayer.validation.Validator;
import com.ptoubekis.musicplayer.viewmodels.ExternalItemFormViewModel;
import com.ptoubekis.musicplayer.viewmodels.SaveItemEvent;
import com.ptoubekis.musicplayer.viewmodels.SaveItemState;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class ExternalItemFormFragment extends Fragment {

    private boolean isEditMode;
    private PlaylistItem initialData;
    private ExternalItemFormViewModel viewModel;
    private View rootView;
    private TextInputEditText titleInput;
    private TextInputEditText artistInput;
    private TextInputEditText urlInput;
    private TextInputEditText durationInput;
    private TextInputEditText notesInput;
    private TextView errorText;
    private Button saveButton;
    private Validator validator;
    private final MenuProvider menuProvider = getMenuProvider();
    private static final ValidationRule DURATION_VALIDATION_RULE = getDurationValidationRule();

    public static final String INITIAL_DATA_KEY = "initialData";
    public static final String PLAYLIST_ID_KEY = "playlistId";
    public static final String FORM_RESULT = "form_result";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_external_item_form, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        LifecycleOwner viewLifecycleOwner = getViewLifecycleOwner();
        FragmentActivity activity = requireActivity();
        activity.addMenuProvider(menuProvider, viewLifecycleOwner, Lifecycle.State.RESUMED);

        // Arguments
        Bundle args = getArguments();
        long playlistId = 0L;
        if (args != null) {
            playlistId = args.getLong(PLAYLIST_ID_KEY, 0L);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                initialData = args.getParcelable(INITIAL_DATA_KEY, PlaylistItem.class);
            } else {
                //noinspection deprecation
                initialData = args.getParcelable(INITIAL_DATA_KEY);
            }
            isEditMode = (initialData != null);
        }
        // UI Components
        // The form's content, which is placed below the app bar
        rootView = view.findViewById(R.id.dialog_root);
        // Toolbar. The destination has no label, so the title is set here.
        Toolbar toolbar = view.findViewById(R.id.toolbar);
        Toolbars.setUp(this, toolbar, NavHostFragment.findNavController(this), R.id.mainFragment);
        toolbar.setTitle(isEditMode ? R.string.edit_external_item : R.string.create_external_item);
        saveButton = view.findViewById(R.id.button_save);
        saveButton.setOnClickListener(v -> save());
        Button cancelButton = view.findViewById(R.id.button_cancel);
        cancelButton.setOnClickListener(v -> navigateBack());
        errorText = view.findViewById(R.id.text_error);
        errorText.setVisibility(View.GONE);
        // Input components
        Context context = requireContext();
        titleInput = view.findViewById(R.id.input_title);
        artistInput = view.findViewById(R.id.input_artist);
        urlInput = view.findViewById(R.id.input_url);
        Button pasteUrlButton = view.findViewById(R.id.button_paste);
        pasteUrlButton.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null && clipboard.hasPrimaryClip()) {
                ClipData clip = clipboard.getPrimaryClip();
                if (clip != null && clip.getItemCount() > 0) {
                    CharSequence pasteData = clip.getItemAt(0).getText();
                    if (pasteData != null) {
                        urlInput.setText(pasteData);
                    }
                }
            }
        });
        durationInput = view.findViewById(R.id.input_duration);
        notesInput = view.findViewById(R.id.input_notes);
        // Insets
        final int insetsMask = WindowInsetsCompat.Type.systemBars()
                | WindowInsetsCompat.Type.displayCutout()
                | WindowInsetsCompat.Type.ime();
        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(insetsMask);
            rootView.setPadding(insets.left, 0, insets.right, insets.bottom);
            return windowInsets.inset(insets.left, 0, insets.right, insets.bottom);
        });
        // Set initial data
        if (initialData != null) {
            titleInput.setText(initialData.getTitle());
            artistInput.setText(initialData.getArtist());
            urlInput.setText(initialData.getUrl());
            int durationMillis = initialData.getDurationMillis();
            if (durationMillis >= 0) {
                durationInput.setText(durationToString(durationMillis / 1000));
            }
            notesInput.setText(initialData.getNotes());
        }
        // Register input fields for validation
        validator = new Validator();
        validator.register("url", urlInput, new UrlValidation());
        validator.register("duration", durationInput, DURATION_VALIDATION_RULE);
        // View model
        viewModel = new ViewModelProvider(this, ExternalItemFormViewModel.factory(playlistId))
                .get(ExternalItemFormViewModel.class);
        viewModel.getSaveState().observe(viewLifecycleOwner, this::onSaveStateChanged);
        viewModel.getSaveEvent().observe(viewLifecycleOwner, this::onSaveEvent);
        viewModel.getFormErrors().observe(viewLifecycleOwner, this::handleFormErrors);
    }

    @VisibleForTesting
    static ValidationRule getDurationValidationRule() {
        return (text) -> {
            if (text == null || text.isBlank()) {
                return null;
            }
            String s = text.trim();
            String[] parts = s.split(":");
            if (parts.length != 2) {
                return new StringResource(R.string.validation_duration);
            }
            try {
                int minutes = Integer.parseInt(parts[0]);
                int seconds = Integer.parseInt(parts[1]);
                if (minutes < 0 || seconds < 0 || seconds >= 60) {
                    return new StringResource(R.string.validation_duration);
                }
                int maxMinutes = 10_000;
                if (minutes >= maxMinutes) {
                    return new StringResource(R.string.validation_minutes_smaller_than, maxMinutes);
                }
            } catch (NumberFormatException e) {
                return new StringResource(R.string.validation_duration);
            }
            return null;
        };
    }

    private static String durationToString(int durationSeconds) {
        if (durationSeconds < 0) {
            throw new IllegalArgumentException("Input cannot be negative");
        }
        return String.format(Locale.ROOT, "%d:%02d", durationSeconds / 60, durationSeconds % 60);
    }

    private static String getInputText(TextInputEditText editText) {
        Editable editable = editText.getText();
        return editable == null ? "" : editable.toString();
    }

    /**
     * Convert a string in "m:ss" or "mm:ss" form to total seconds.
     * Examples: "1:05" -> 65, "12:34" -> 754
     *
     * @param time the string to parse
     * @return total seconds
     * @throws IllegalArgumentException if the format is invalid
     */
    public static int toSeconds(String time) {
        if (time == null) {
            throw new IllegalArgumentException("Input cannot be null");
        }
        String s = time.trim();
        String[] parts = s.split(":");
        if (parts.length != 2) {
            throw new IllegalArgumentException("Invalid format, expected m:ss");
        }
        try {
            int minutes = Integer.parseInt(parts[0]);
            int seconds = Integer.parseInt(parts[1]);
            if (minutes < 0) {
                throw new IllegalArgumentException("Minutes must be non-negative");
            }
            if (seconds < 0 || seconds > 59) {
                throw new IllegalArgumentException("Seconds must be between 0 and 59");
            }
            return minutes * 60 + seconds;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Minutes and seconds must be integers", e);
        }
    }

    private boolean validate() {
        validator.validate();
        viewModel.setFormErrors(validator.getErrors());
        // Give focus to first error field
        final TextInputEditText[] inputs = {urlInput, durationInput};
        TextInputEditText errorInput = null;
        for (TextInputEditText input : inputs) {
            if (validator.hasError(input)) {
                errorInput = input;
                break;
            }
        }
        if (errorInput != null) {
            errorInput.requestFocus();
        }
        return !validator.hasErrors();
    }

    private void save() {
        if (validate()) {
            String title = getInputText(titleInput);
            String artist = getInputText(artistInput);
            String url = getInputText(urlInput);
            int durationMillis = PlaylistItem.DURATION_UNKNOWN;
            String durationStr = getInputText(durationInput);
            if (!durationStr.isEmpty()) {
                try {
                    durationMillis = toSeconds(durationStr) * 1000;
                } catch (IllegalArgumentException ignored) {
                }
            }
            String notes = getInputText(notesInput);
            long now = TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis());
            PlaylistItem.Builder builder = new PlaylistItem.Builder();
            builder
                    .setTitle(title)
                    .setArtist(artist)
                    .setUrl(url)
                    .setDuration(durationMillis)
                    .setNotes(notes)
                    .setType(PlaylistItem.TYPE_EXTERNAL)
                    .setLastModifiedTime(now);
            if (initialData == null) {
                builder.setCreationTime(now);
            } else {
                builder.setId(initialData.getId())
                        .setCreationTime(initialData.getCreationTime())
                        .setPlaylistId(initialData.getPlaylistId());
            }
            PlaylistItem item = builder.build();
            if (isEditMode) {
                viewModel.editPlaylistItem(item);
            } else {
                viewModel.addItemToPlaylist(item);
            }
        }
    }

    private void navigateBack() {
        Navigation.findNavController(rootView).popBackStack();
    }

    private void setError(@StringRes int errorTextResourceId) {
        errorText.setVisibility(View.VISIBLE);
        errorText.setText(errorTextResourceId);
    }

    private void setErrorNull() {
        errorText.setVisibility(View.GONE);
        errorText.setText("");
    }

    private void onSaveStateChanged(SaveItemState state) {
        saveButton.setEnabled(!(state instanceof SaveItemState.InProgress));
    }

    private void onSaveEvent(Event<SaveItemEvent> event) {
        SaveItemEvent result = event.getContentIfNotHandled();
        if (result == null) return;

        if (result instanceof SaveItemEvent.Success) {
            setErrorNull();
            String message = getString(isEditMode
                    ? R.string.success_edit_playlist_item
                    : R.string.success_create_playlist_item);
            NavController navController = Navigation.findNavController(rootView);
            NavBackStackEntry previousBackStackEntry = navController.getPreviousBackStackEntry();
            if (previousBackStackEntry != null) {
                previousBackStackEntry.getSavedStateHandle().set(FORM_RESULT, message);
            }
            navController.popBackStack();
        } else if (result instanceof SaveItemEvent.Error) {
            setError(isEditMode ? R.string.error_edit_playlist_item
                    : R.string.error_create_playlist_item);
        }
    }

    private void handleFormErrors(Map<String, UiText> errors) {
        if (errors == null) return;

        Context context = requireContext();
        UiText urlError = errors.get("url");
        urlInput.setError(urlError != null ? urlError.asString(context) : null);
        UiText durationError = errors.get("duration");
        durationInput.setError(durationError != null ? durationError.asString(context) : null);
    }

    private MenuProvider getMenuProvider() {
        return new MenuProvider() {

            @Override
            public void onCreateMenu(@org.jspecify.annotations.NonNull Menu menu, @org.jspecify.annotations.NonNull MenuInflater menuInflater) {
                menu.clear();
            }

            @Override
            public boolean onMenuItemSelected(@org.jspecify.annotations.NonNull MenuItem menuItem) {
                return false;
            }
        };
    }
}
