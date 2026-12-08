package com.ptoubekis.musicplayer.ui;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Locale;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;

public class DateFormatterTest {

    private static final long DAY = 24 * 60 * 60 * 1000;
    // 2023-11-16 13:02 UTC
    private static final long DAY0 = 1700139728754L;
    private static final long[] TIMES = {DAY0, DAY0 - DAY, DAY0 - 9 * DAY, DAY0 - 69 * DAY};

    private Locale defaultLocale;
    private TimeZone defaultTimeZone;

    @Before
    public void setUp() {
        defaultLocale = Locale.getDefault();
        defaultTimeZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }

    @After
    public void tearDown() {
        Locale.setDefault(defaultLocale);
        TimeZone.setDefault(defaultTimeZone);
    }

    @Test
    public void dateToString_followsUsLocale() {
        assertDates(Locale.US, "11/16/23", "11/15/23", "11/7/23", "9/8/23");
    }

    @Test
    public void dateToString_followsGermanLocale() {
        assertDates(Locale.GERMANY, "16.11.23", "15.11.23", "07.11.23", "08.09.23");
    }

    private static void assertDates(Locale locale, String... expected) {
        Locale.setDefault(locale);
        // The format is chosen when the formatter is created
        DateFormatter dateFormatter = new DateFormatter();
        for (int i = 0; i < TIMES.length; i++) {
            assertEquals(expected[i], dateFormatter.timestampToString(TIMES[i]));
        }
    }
}
