package com.ptoubekis.musicplayer.data;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.*;

public class SongUnitTest {

    private static String otherTimeToString(int millis) {
        if (millis < 0) return "";
        int seconds = millis / 1000;
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    @Test
    public void testTimeToStringAuto() {
        int[] input = {52640, 3456972, 123456789};
        for (int m : input) {
            assertEquals(otherTimeToString(m), Song.millisToString(m));
        }
        int[] myInput = {-23456, -1, 0, 567, 1000, 4999, 5000, 23456, 59999, 60000, 612345};
        for (int x : myInput) {
            assertEquals(otherTimeToString(x), Song.millisToString(x));
        }
        Random r = new Random();
        for (int i = 0; i < 100; i++) {
            int x = r.nextInt(i * 1000 + 1);
            assertEquals(otherTimeToString(x), Song.millisToString(x));
        }
    }

    @Test
    public void testTimeToStringCustom() {
        int[] myInput = {-23456, -1, 0, 567, 1000, 4999, 5000, 23456,
                59999, 60000, 612345};
        String[] result = {"", "", "0:00", "0:00", "0:01", "0:04", "0:05", "0:23",
                "0:59", "1:00", "10:12"};
        for (int i = 0; i < myInput.length; i++) {
            assertEquals(result[i], Song.millisToString(myInput[i]));
        }
    }
}
