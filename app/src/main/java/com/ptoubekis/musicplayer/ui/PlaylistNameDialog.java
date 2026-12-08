package com.ptoubekis.musicplayer.ui;

import android.app.Dialog;
import android.content.Context;
import android.os.Build;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.google.android.material.textfield.TextInputLayout;
import com.ptoubekis.musicplayer.R;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

public class PlaylistNameDialog extends Dialog {

    private final TextView errorText;
    private final TextInputLayout inputLayout;
    private final Button positiveButton;

    public PlaylistNameDialog(@NonNull Context context,
                              @Nullable CharSequence title,
                              @Nullable CharSequence message,
                              @Nullable CharSequence positiveButtonText,
                              @StringRes int positiveButtonTextId,
                              boolean positiveButtonEnabled,
                              String defaultText,
                              Callbacks callbacks) {

        super(context, R.style.ThemeOverlay_App_Dialog);
        setContentView(R.layout.dialog_playlist_name);

        TextView titleView = findViewById(R.id.text_title);
        if (title != null) {
            titleView.setText(title);
            titleView.setVisibility(View.VISIBLE);
        } else {
            titleView.setVisibility(View.GONE);
        }

        TextView messageView = findViewById(R.id.text_message);
        if (message != null) {
            messageView.setText(message);
            messageView.setVisibility(View.VISIBLE);
        } else {
            messageView.setVisibility(View.GONE);
        }

        inputLayout = findViewById(R.id.input_layout);
        EditText editText = findViewById(R.id.edit_text);
        errorText = findViewById(R.id.text_error);
        errorText.setVisibility(View.GONE);
        editText.setText(defaultText);

        positiveButton = findViewById(R.id.button_positive);
        if (positiveButtonText != null) {
            positiveButton.setText(positiveButtonText);
        } else if (positiveButtonTextId != -1) {
            positiveButton.setText(positiveButtonTextId);
        }
        positiveButton.setEnabled(positiveButtonEnabled);
        positiveButton.setOnClickListener(view -> {
            Editable editable = editText.getText();
            if (editable != null && callbacks != null) {
                String name = editable.toString();
                callbacks.onPositiveButtonClicked(PlaylistNameDialog.this, name);
            }
        });

        Button negativeButton = findViewById(R.id.button_negative);
        negativeButton.setOnClickListener(v -> dismiss());

        setOnShowListener(dialogInterface -> {
            if (editText.requestFocus()) {
                editText.selectAll();
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowInsetsController controller = editText.getWindowInsetsController();
                    if (controller != null) {
                        controller.show(WindowInsets.Type.ime());
                    }
                } else {
                    InputMethodManager imm = (InputMethodManager)
                            context.getSystemService(Context.INPUT_METHOD_SERVICE);
                    if (imm != null) {
                        //noinspection deprecation
                        imm.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT);
                    }
                }
            }
        });

        editText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence charSequence, int i, int i1, int i2) {
            }

            @Override
            public void onTextChanged(CharSequence charSequence, int i, int i1, int i2) {
                if (callbacks != null) {
                    callbacks.onTextChanged(PlaylistNameDialog.this, charSequence.toString());
                }
            }

            @Override
            public void afterTextChanged(Editable editable) {
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Use a fixed width, so that showing or hiding an error wraps its text instead of
        // resizing the dialog
        Window window = getWindow();
        int width = getThemeMinWidth();
        if (window != null && width > 0) {
            window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    /**
     * Returns the minimum window width of the dialog theme for the current orientation, in pixels,
     * or 0 if the theme does not define one.
     */
    private int getThemeMinWidth() {
        DisplayMetrics metrics = getContext().getResources().getDisplayMetrics();
        boolean portrait = metrics.widthPixels < metrics.heightPixels;
        int attr = portrait ? android.R.attr.windowMinWidthMinor : android.R.attr.windowMinWidthMajor;
        TypedValue value = new TypedValue();
        if (!getContext().getTheme().resolveAttribute(attr, value, true)) {
            return 0;
        }
        if (value.type == TypedValue.TYPE_FRACTION) {
            return (int) value.getFraction(metrics.widthPixels, metrics.widthPixels);
        } else if (value.type == TypedValue.TYPE_DIMENSION) {
            return (int) value.getDimension(metrics);
        }
        return 0;
    }

    public void setNameError(CharSequence error) {
        inputLayout.setError(error);
    }

    public void setFormError(CharSequence error) {
        //noinspection SizeReplaceableByIsEmpty
        if (error == null || error.length() == 0) {
            errorText.setVisibility(View.GONE);
            errorText.setText(null);
        } else {
            errorText.setVisibility(View.VISIBLE);
            errorText.setText(error);
        }
    }

    public void setFormError(@StringRes int error) {
        errorText.setVisibility(View.VISIBLE);
        errorText.setText(error);
    }

    public void setPositiveButtonEnabled(boolean enabled) {
        positiveButton.setEnabled(enabled);
    }

    public interface Callbacks {
        void onPositiveButtonClicked(@NonNull PlaylistNameDialog dialog, @NonNull String name);

        default void onTextChanged(@NonNull PlaylistNameDialog dialog, @NonNull String name) {
        }
    }
}
