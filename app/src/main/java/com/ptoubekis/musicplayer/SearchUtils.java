package com.ptoubekis.musicplayer;

import androidx.annotation.Nullable;

import java.text.Normalizer;
import java.util.Locale;

public class SearchUtils {

    public static String normalize(@Nullable String s) {
        if (s == null) {
            return null;
        }
        // Convert to lowercase. Locale.ROOT, so that the result doesn't depend on the device's
        // language (in Turkish, the default locale would turn "I" into the dotless "ı").
        s = s.toLowerCase(Locale.ROOT);
        // Remove diacritics
        // Decompose (e.g., é -> e + ́)
        s = Normalizer.normalize(s, Normalizer.Form.NFD);
        // Remove all combining diacritical marks
        // \p{M} = "Mark" characters
        s = s.replaceAll("\\p{M}+", "");
        return s;
    }
}
