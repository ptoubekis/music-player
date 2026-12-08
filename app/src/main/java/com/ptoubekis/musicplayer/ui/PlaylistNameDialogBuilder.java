package com.ptoubekis.musicplayer.ui;

import android.content.Context;

import androidx.annotation.StringRes;

public class PlaylistNameDialogBuilder {
    private final Context context;
    private CharSequence title;
    private CharSequence message;
    private CharSequence positiveButtonText;
    private @StringRes int positiveButtonTextId;
    private boolean positiveButtonEnabled;
    private String defaultText;
    private PlaylistNameDialog.Callbacks callbacks;

    public PlaylistNameDialogBuilder(Context context) {
        this.context = context;
        this.positiveButtonText = null;
        this.positiveButtonTextId = -1;
        this.positiveButtonEnabled = true;
        this.defaultText = "";
    }

    public PlaylistNameDialogBuilder setTitle(CharSequence title) {
        this.title = title;
        return this;
    }

    public PlaylistNameDialogBuilder setTitle(@StringRes int titleId) {
        this.title = context.getText(titleId);
        return this;
    }

    public PlaylistNameDialogBuilder setMessage(CharSequence message) {
        this.message = message;
        return this;
    }

    public PlaylistNameDialogBuilder setPositiveButtonText(CharSequence text) {
        this.positiveButtonText = text;
        return this;
    }

    public PlaylistNameDialogBuilder setPositiveButtonTextId(@StringRes int positiveButtonTextId) {
        this.positiveButtonTextId = positiveButtonTextId;
        return this;
    }

    public PlaylistNameDialogBuilder setPositiveButtonEnabled(boolean enabled) {
        this.positiveButtonEnabled = enabled;
        return this;
    }

    public PlaylistNameDialogBuilder setDefaultText(String text) {
        this.defaultText = text;
        return this;
    }

    public PlaylistNameDialogBuilder setCallbacks(PlaylistNameDialog.Callbacks callbacks) {
        this.callbacks = callbacks;
        return this;
    }

    public PlaylistNameDialog build() {
        return new PlaylistNameDialog(context, title, message, positiveButtonText,
                positiveButtonTextId, positiveButtonEnabled, defaultText, callbacks);
    }

    public void showDialog() {
        build().show();
    }
}
