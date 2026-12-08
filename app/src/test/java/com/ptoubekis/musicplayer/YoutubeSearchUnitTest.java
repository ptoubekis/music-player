package com.ptoubekis.musicplayer;

import org.junit.Test;

import static org.junit.Assert.*;

import com.ptoubekis.musicplayer.data.PlaylistItem;

public class YoutubeSearchUnitTest {

    @Test
    public void testQuery() {
        String query;
        query = getQuery("A", "B");
        assertEquals("a+b", query);
        // Null and empty values
        query = getQuery(null, "B");
        assertEquals("b", query);
        query = getQuery("", "B");
        assertEquals("b", query);
        query = getQuery("A", null);
        assertEquals("a", query);
        query = getQuery("A", "");
        assertEquals("a", query);
        // Greek upper-case letters
        query = cleanQueryText("ΑΒΓΔΕΖΗΘΙΚΛΜΝΞΟΠΡΣΤΥΦΧΨΩ");
        assertEquals("αβγδεζηθικλμνξοπρστυφχψω", query);
        // Greek upper-case letters with diacritics
        query = cleanQueryText("ΆΈΉΊΪΌΎΫΏ");
        assertEquals("αεηιιουυω", query);
        // Greek lower-case letters with diacritics
        query = cleanQueryText("άέήίϊΐόύϋΰώ");
        assertEquals("αεηιιιουυυω", query);
        // Latin letters with diacritics
        query = cleanQueryText("ÄÇÉÈäçéè");
        assertEquals("aceeacee", query);
        // Remove multiple spaces
        query = getQuery("a  b", null);
        assertEquals("a+b", query);
        // Special characters to keep
        query = cleanQueryText("a'b");
        assertEquals("a'b", query);
    }

    private static String cleanQueryText(String text) {
        return YoutubeQueryBuilder.cleanYouTubeQuery(text);
    }

    private static String getQuery(String title, String artist) {
        PlaylistItem item = createPlaylistItem(title, artist);
        return YoutubeQueryBuilder.getSearchQueryFromPlaylistItem(item);
    }

    private static PlaylistItem createPlaylistItem(String title, String artist) {
        PlaylistItem.Builder builder = new PlaylistItem.Builder();
        builder
                .setTitle(title)
                .setArtist(artist)
                .setType(PlaylistItem.TYPE_EXTERNAL);
        return builder.build();
    }
}
