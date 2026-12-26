package com.jme3.gde.angelfont;

import java.awt.Font;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FontCreatorTest {
    private static AngelFont font(int size, int first, int last, boolean preview) {
        return FontCreator.buildFont("Dialog", "Studio", size, 16, Font.PLAIN,
                1, 1, 0, first, last, preview);
    }

    @Test void previewAndFileUseTheSameInclusiveUnicodeRange() {
        String text = font(1024, 32, 1024, false).getDescription();
        assertEquals(text, font(1024, 32, 1024, true).getDescription());
        long count = text.lines().filter(line -> line.startsWith("char id=")).count();
        assertTrue(count > 256);
        assertTrue(text.contains("unicode=1"));
        assertTrue(text.contains("chars count=" + count + "\n"));
        assertTrue(text.contains("char id=256 "));
        assertFalse(text.contains("char id=31 "));
        assertTrue(font(128, 256, 256, false).getDescription().contains("chars count=1\n"));
    }

    @Test void invalidRangesAndOverflowDoNotProduceBrokenFonts() {
        assertThrows(IllegalArgumentException.class, () -> font(512, 410, 128, false));
        assertThrows(IllegalArgumentException.class, () -> font(64, 32, 512, true));
        assertThrows(IllegalArgumentException.class, () -> font(64, 32, 512, false));
    }
}
