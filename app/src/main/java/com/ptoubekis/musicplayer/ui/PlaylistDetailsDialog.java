package com.ptoubekis.musicplayer.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.PlaylistInfo;

/**
 * Shows a playlist's info: its name, creation date and number of tracks.
 */
public final class PlaylistDetailsDialog {

    private PlaylistDetailsDialog() {
    }

    @NonNull
    public static AlertDialog show(@NonNull Context context, @NonNull PlaylistInfo playlist) {
        String creationDate = new DateFormatter().timestampToString(playlist.getCreationTime());
        if (creationDate.isEmpty()) {
            creationDate = context.getString(R.string.unknown);
        }
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context);
        // Inflated with the dialog's themed context, so that the content gets the dialog's colours
        View view = LayoutInflater.from(builder.getContext())
                .inflate(R.layout.dialog_playlist_details, null, false);
        ((TextView) view.findViewById(R.id.text_name)).setText(playlist.getName());
        ((TextView) view.findViewById(R.id.text_creation_date)).setText(creationDate);
        ((TextView) view.findViewById(R.id.text_track_count))
                .setText(String.valueOf(playlist.getTrackCount()));
        return builder
                .setTitle(R.string.playlist_details)
                .setView(view)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }
}
