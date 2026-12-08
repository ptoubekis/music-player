package com.ptoubekis.musicplayer.ui;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDialogFragment;
import androidx.core.os.BundleCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.data.PlaylistItem;
import com.ptoubekis.musicplayer.data.Song;

import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Shows all the info of a playlist item. The layout contains the dialog's title and buttons, so
 * the dialog is built with nothing but the layout as its view.
 * <p>
 * It is a dialog fragment, so that it survives configuration changes. For the same reason the
 * edit button does not run a callback: it sends the item as a fragment result to the parent
 * fragment, which receives it with {@link #setOnEditListener}.
 */
public final class PlaylistItemDetailsDialog extends AppCompatDialogFragment {

    private static final String TAG = "PlaylistItemDetailsDialog";
    private static final String REQUEST_EDIT = "PlaylistItemDetailsDialog.edit";
    private static final String ARG_ITEM = "item";
    private static final String ARG_EDITABLE = "editable";

    /**
     * Shows the dialog as a child of {@code parent}, unless it is already shown.
     *
     * @param editable whether to show the edit button. It is shown only for external items.
     */
    public static void show(@NonNull Fragment parent, @NonNull PlaylistItem item, boolean editable) {
        FragmentManager fragmentManager = parent.getChildFragmentManager();
        if (fragmentManager.findFragmentByTag(TAG) != null) {
            return;
        }
        Bundle args = new Bundle();
        args.putParcelable(ARG_ITEM, item);
        args.putBoolean(ARG_EDITABLE, editable);
        PlaylistItemDetailsDialog dialog = new PlaylistItemDetailsDialog();
        dialog.setArguments(args);
        dialog.show(fragmentManager, TAG);
    }

    /**
     * Sets the listener of the edit button of the dialogs shown as children of {@code parent},
     * replacing any previous one. It is called after the dialog is dismissed. Set it again
     * whenever the parent is recreated, so that it receives the presses of a restored dialog.
     */
    public static void setOnEditListener(@NonNull Fragment parent,
                                         @NonNull Consumer<PlaylistItem> listener) {
        parent.getChildFragmentManager().setFragmentResultListener(REQUEST_EDIT, parent,
                (requestKey, result) -> {
                    PlaylistItem item =
                            BundleCompat.getParcelable(result, ARG_ITEM, PlaylistItem.class);
                    if (item != null) {
                        listener.accept(item);
                    }
                });
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Bundle args = requireArguments();
        PlaylistItem item = BundleCompat.getParcelable(args, ARG_ITEM, PlaylistItem.class);
        if (item == null) {
            throw new IllegalStateException("The dialog was created without an item");
        }
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
        // Inflated with the dialog's themed context, so that the content gets the dialog's colours
        View view = LayoutInflater.from(builder.getContext())
                .inflate(R.layout.dialog_playlist_item_details, null, false);
        bind(view, item, args.getBoolean(ARG_EDITABLE));
        return builder.setView(view).create();
    }

    private void bind(@NonNull View view, @NonNull PlaylistItem item, boolean editable) {
        Context context = view.getContext();
        boolean isExternal = item.getType() == PlaylistItem.TYPE_EXTERNAL;

        // Title bar. The edit button is hidden with INVISIBLE, so that it keeps the bar's height.
        View editButton = view.findViewById(R.id.button_edit);
        if (isExternal && editable) {
            editButton.setVisibility(View.VISIBLE);
            editButton.setOnClickListener(v -> {
                Bundle result = new Bundle();
                result.putParcelable(ARG_ITEM, item);
                dismiss();
                getParentFragmentManager().setFragmentResult(REQUEST_EDIT, result);
            });
        } else {
            editButton.setVisibility(View.INVISIBLE);
        }

        // Type, title and artist
        ImageView typeImage = view.findViewById(R.id.img_type);
        typeImage.setImageResource(isExternal
                ? R.drawable.round_language_24 : R.drawable.round_music_note_24);
        typeImage.setContentDescription(
                context.getString(isExternal ? R.string.type_external : R.string.type_local));
        String title = item.getTitle();
        ((TextView) view.findViewById(R.id.text_title))
                .setText(title.isEmpty() ? context.getString(R.string.untitled) : title);
        TextView artistText = view.findViewById(R.id.text_artist);
        if (isBlank(item.getArtist())) {
            artistText.setVisibility(View.GONE);
        } else {
            artistText.setText(item.getArtist());
        }

        // A local item without a uri was not found on the device
        boolean isMissing = item.getType() == PlaylistItem.TYPE_LOCAL && !item.hasUri();
        view.findViewById(R.id.text_missing).setVisibility(isMissing ? View.VISIBLE : View.GONE);

        // URL
        String url = item.getUrl();
        View urlRow = view.findViewById(R.id.row_url);
        if (url != null && !url.isEmpty()) {
            urlRow.setVisibility(View.VISIBLE);
            ((TextView) view.findViewById(R.id.text_url)).setText(url);
            view.findViewById(R.id.button_copy_url).setOnClickListener(v -> copyUrl(context, url));
            view.findViewById(R.id.button_open_url).setOnClickListener(v -> openUrl(context, url));
        } else {
            urlRow.setVisibility(View.GONE);
        }

        // Duration and dates
        int duration = item.getDurationMillis();
        setRow(view, R.id.row_duration, R.id.text_duration,
                duration != PlaylistItem.DURATION_UNKNOWN ? Song.millisToString(duration) : null);
        DateFormatter dateFormatter = new DateFormatter();
        setRow(view, R.id.row_creation_date, R.id.text_creation_date,
                formatTime(dateFormatter, item.getCreationTime()));
        setRow(view, R.id.row_last_modified, R.id.text_last_modified_date,
                formatTime(dateFormatter, item.getLastModifiedTime()));

        // Notes
        setRow(view, R.id.row_notes, R.id.text_notes,
                isBlank(item.getNotes()) ? null : item.getNotes());

        view.findViewById(R.id.button_close).setOnClickListener(v -> dismiss());
    }

    /**
     * Shows the row with the value, or hides it if the value is null.
     */
    private static void setRow(@NonNull View view, @IdRes int rowId, @IdRes int textId,
                               @Nullable String value) {
        View row = view.findViewById(rowId);
        if (value == null) {
            row.setVisibility(View.GONE);
        } else {
            row.setVisibility(View.VISIBLE);
            ((TextView) view.findViewById(textId)).setText(value);
        }
    }

    /**
     * @param seconds a playlist item's timestamp in seconds, which is negative when unknown
     * @return the formatted date, or null if the timestamp is unknown
     */
    @Nullable
    private static String formatTime(@NonNull DateFormatter dateFormatter, long seconds) {
        if (seconds < 0) {
            return null;
        }
        return dateFormatter.timestampToString(TimeUnit.SECONDS.toMillis(seconds));
    }

    private static boolean isBlank(@Nullable String text) {
        return text == null || text.trim().isEmpty();
    }

    private static void copyUrl(@NonNull Context context, @NonNull String url) {
        ClipboardManager clipboard =
                (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) {
            return;
        }
        clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.url), url));
        // Since Android 13 the system confirms the copy itself
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show();
        }
    }

    private static void openUrl(@NonNull Context context, @NonNull String url) {
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, R.string.no_app_to_open_url, Toast.LENGTH_LONG).show();
        }
    }
}
