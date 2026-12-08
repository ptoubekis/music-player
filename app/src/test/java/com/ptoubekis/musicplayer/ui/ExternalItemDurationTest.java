package com.ptoubekis.musicplayer.ui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.StringResource;
import com.ptoubekis.musicplayer.UiText;
import com.ptoubekis.musicplayer.validation.ValidationRule;

import org.junit.Test;

/**
 * Tests the parsing and the validation of the duration of the external item form, see
 * {@link ExternalItemFormFragment}.
 */
public class ExternalItemDurationTest {

    private final ValidationRule rule = ExternalItemFormFragment.getDurationValidationRule();

    @Test
    public void toSeconds_validDurations() {
        assertEquals(0, ExternalItemFormFragment.toSeconds("0:00"));
        assertEquals(65, ExternalItemFormFragment.toSeconds("1:05"));
        assertEquals(754, ExternalItemFormFragment.toSeconds("12:34"));
        assertEquals(205, ExternalItemFormFragment.toSeconds(" 3:25 "));
    }

    @Test
    public void toSeconds_largestValidDuration_fitsIntMillis() {
        int seconds = ExternalItemFormFragment.toSeconds("9999:59");

        assertEquals(599_999, seconds);
        // The form stores the duration as seconds * 1000 in an int
        assertTrue((long) seconds * 1000 <= Integer.MAX_VALUE);
        assertEquals(599_999_000, seconds * 1000);
    }

    @Test
    public void toSeconds_invalidDurations_throw() {
        String[] invalid = {"", "5", "1:2:3", "a:00", "1:xx", "-1:00", "1:60", "1:-1",
                "99999999999:00"};
        for (String text : invalid) {
            assertThrows(text, IllegalArgumentException.class,
                    () -> ExternalItemFormFragment.toSeconds(text));
        }
        assertThrows(IllegalArgumentException.class,
                () -> ExternalItemFormFragment.toSeconds(null));
    }

    @Test
    public void validation_emptyDuration_isValid() {
        assertNull(rule.validate(null));
        assertNull(rule.validate(""));
        assertNull(rule.validate("   "));
    }

    @Test
    public void validation_validDurations() {
        assertNull(rule.validate("0:00"));
        assertNull(rule.validate("3:25"));
        assertNull(rule.validate(" 12:34 "));
        assertNull(rule.validate("9999:59"));
    }

    @Test
    public void validation_invalidFormats() {
        String[] invalid = {"5", "1:2:3", "a:00", "1:xx", "-1:00", "1:60", "1:-1",
                // Larger than an int: a format error rather than a crash
                "99999999999:00"};
        for (String text : invalid) {
            assertMessage(text, R.string.validation_duration, rule.validate(text));
        }
    }

    @Test
    public void validation_tooManyMinutes() {
        // 40000:00 overflowed the int milliseconds before the limit
        for (String text : new String[]{"10000:00", "40000:00", "2147483647:00"}) {
            UiText error = rule.validate(text);
            assertMessage(text, R.string.validation_minutes_smaller_than, error);
            assertArrayEquals(text, new Object[]{10_000}, ((StringResource) error).getArgs());
        }
    }

    private static void assertMessage(String text, int expectedResId, UiText error) {
        assertTrue(text, error instanceof StringResource);
        assertEquals(text, expectedResId, ((StringResource) error).getResId());
    }
}
