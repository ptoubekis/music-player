package com.ptoubekis.musicplayer.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class LicenseFragmentTest {

    @Test
    fun reflow_joinsTheLinesOfEachParagraph() {
        val text = "\n   First line\n   of the first.\n\n      Second\n      paragraph.\n"
        assertEquals("First line of the first.\n\nSecond paragraph.", LicenseFragment.reflow(text))
    }

    @Test
    fun reflow_ignoresRepeatedBlankLines() {
        val text = "One.\n\n   \n\nTwo.\n"
        assertEquals("One.\n\nTwo.", LicenseFragment.reflow(text))
    }
}
