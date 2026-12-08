package com.ptoubekis.musicplayer;

import android.os.Build;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.ptoubekis.musicplayer.data.PlaylistItem;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Locale;

public class YoutubeQueryBuilder {

    public static String getQueryUrlFromPlaylistItem(PlaylistItem item) {
        return "https://m.youtube.com/results?search_query=" + getSearchQueryFromPlaylistItem(item);
    }

    public static String getSearchQueryFromPlaylistItem(PlaylistItem item) {
        StringBuilder queryBuilder = new StringBuilder();
        String title = item.getTitle();
        title = cleanYouTubeQuery(title);
        if (!title.isEmpty()) {
            queryBuilder.append(title);
        }
        String artist = item.getArtist();
        artist = cleanYouTubeQuery(artist);
        if (!artist.isEmpty()) {
            if (queryBuilder.length() > 0) {
                queryBuilder.append(' ');
            }
            queryBuilder.append(artist);
        }
        String s = queryBuilder.toString();
        // URL-encode using UTF-8
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            s = URLEncoder.encode(s, StandardCharsets.UTF_8);
        } else {
            try {
                //noinspection CharsetObjectCanBeUsed
                s = URLEncoder.encode(s, "UTF-8");
            } catch (UnsupportedEncodingException ignored) {
            }
        }
        return s;
    }

    @VisibleForTesting
    static String cleanYouTubeQuery(@Nullable String input) {
        if (input == null) {
            return "";
        }
        // 1) Normalize
        String s = Normalizer.normalize(input, Normalizer.Form.NFC);
        // 2) Remove control chars and non-printable
        s = s.replaceAll("\\p{C}", "");
        // 3) Remove unwanted punctuation (keep alphanumerics, spaces and apostrophes)
        s = s.replaceAll("[^\\p{L}\\p{N} ']", " ");
        // 4) Collapse whitespace
        s = s.replaceAll("\\s+", " ").trim();
        // 5) Convert to lowercase
        s = s.toLowerCase(Locale.ROOT);
        // 6) Remove diacritics
        // Decompose (e.g., é -> e + ́)
        s = Normalizer.normalize(s, Normalizer.Form.NFD);
        // Remove all combining diacritical marks
        // \p{M} = "Mark" characters
        s = s.replaceAll("\\p{M}+", "");
        return s;
    }
}
