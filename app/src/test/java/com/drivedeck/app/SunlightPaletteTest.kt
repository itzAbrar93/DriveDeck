package com.drivedeck.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.drivedeck.app.ui.SulleyPalettes
import com.drivedeck.app.ui.ThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SunlightPaletteTest {
    private fun contrast(a: Color, b: Color): Float {
        val (lo, hi) = listOf(a.luminance(), b.luminance()).sorted()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test fun textIsReadableInSun() {
        val c = SulleyPalettes.of(ThemeId.SUNLIGHT)
        assertTrue(c.light)
        assertTrue(contrast(c.text, c.card) >= 7f)
        assertTrue(contrast(c.textDim, c.card) >= 7f)
        assertTrue(contrast(c.textFaint, c.card) >= 4.5f)
        assertTrue(contrast(c.accent, c.card) >= 4.5f)
        assertTrue(contrast(c.onAccent, c.accent) >= 4.5f)
        assertTrue(contrast(c.prayerText, c.prayerBg) >= 7f)
    }

    @Test fun lightAccentOverrideIsIgnored() {
        val cream = Color(0xFFEFE6D6)
        assertEquals(SulleyPalettes.of(ThemeId.SUNLIGHT).accent, SulleyPalettes.of(ThemeId.SUNLIGHT, cream).accent)
        assertEquals(cream, SulleyPalettes.of(ThemeId.SIGNATURE, cream).accent)
    }
}
