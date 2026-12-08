package com.ptoubekis.musicplayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Locale;

public class SearchUtilsTest {

    private Locale defaultLocale;

    @Before
    public void setUp() {
        defaultLocale = Locale.getDefault();
    }

    @After
    public void tearDown() {
        Locale.setDefault(defaultLocale);
    }

    @Test
    public void normalize_ignoresDefaultLocale() {
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        assertEquals("iron maiden", SearchUtils.normalize("IRON MAIDEN"));
    }

    @Test
    public void normalize_removesDiacritics() {
        assertEquals("cafe beyonce", SearchUtils.normalize("Café Beyoncé"));
    }

    @Test
    public void normalize_null() {
        assertNull(SearchUtils.normalize(null));
    }
}
