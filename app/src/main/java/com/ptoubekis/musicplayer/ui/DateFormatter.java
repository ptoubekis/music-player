package com.ptoubekis.musicplayer.ui;

import java.text.DateFormat;
import java.util.Date;

public class DateFormatter {

    private final DateFormat dateFormat;

    public DateFormatter() {
        this.dateFormat = DateFormat.getDateInstance(DateFormat.SHORT);
    }

    public String timestampToString(long date) {
        if (date < 0) return "";
        return dateFormat.format(new Date(date));
    }
}
