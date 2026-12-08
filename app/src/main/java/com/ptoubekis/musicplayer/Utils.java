package com.ptoubekis.musicplayer;

import android.content.Context;

import java.util.Collections;
import java.util.List;

public class Utils {

    public static <T> void moveItem(List<T> list, int from, int to) {
        if (to < from) {
            Collections.rotate(list.subList(to, from + 1), 1);
        } else {
            Collections.rotate(list.subList(from, to + 1), -1);
        }
    }

    public static int dpToPx(Context context, float dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}
