package View;

import org.junit.jupiter.api.Test;
import javax.swing.JTextArea;
import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.image.BufferedImage;
import java.text.AttributedCharacterIterator;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/** Messages mixing Hebrew, Arabic, English and numbers: right font per script, one size, left-to-right order. */
class MessageAreaTest {
    static final String HE = "שאדי מג׳דוב", AR = "محمد قادري";
    static final String MIXED = HE + " rolled 2: no move. " + AR + " can roll now (3 of 4, ٣) at 00:12:05.";

    static Font fontAt(AttributedCharacterIterator it, int index) { it.setIndex(index); return (Font) it.getAttribute(TextAttribute.FONT); }

    @Test void eachScriptGetsItsBundledFontAtOneSize() {
        AttributedCharacterIterator it = Theme.mixedScript(MIXED, Fonts.Weight.REGULAR, 14f).getIterator();
        for (int i = 0; i < MIXED.length(); i++) {
            char c = MIXED.charAt(i);
            Font f = fontAt(it, i);
            assertNotNull(f, "font at " + i);
            assertEquals(14f, f.getSize2D(), "same size everywhere, index " + i);
            assertTrue(f.canDisplay(c), "font " + f.getFamily() + " can draw '" + c + "' at " + i);
            String family = f.getFamily();
            if (Character.UnicodeScript.of(c) == Character.UnicodeScript.ARABIC) assertTrue(family.startsWith("Noto Sans Arabic"), "Arabic '" + c + "' uses Noto, got " + family);
            else if (Character.UnicodeScript.of(c) == Character.UnicodeScript.HEBREW || Character.isLetter(c) || Character.isDigit(c) && c < 128)
                assertTrue(family.startsWith("Rubik"), "'" + c + "' uses Rubik, got " + family);
        }
        int spaceInArabicName = MIXED.indexOf(AR) + AR.indexOf(' ');
        assertTrue(fontAt(it, spaceInArabicName).getFamily().startsWith("Noto Sans Arabic"), "space inside the Arabic name keeps Arabic spacing");
        assertTrue(fontAt(it, MIXED.indexOf(AR) - 1).getFamily().startsWith("Rubik"), "space before the Arabic name belongs to the English sentence");
    }

    @Test void messageIsLaidOutLeftToRightWithNamesKeepingTheirOwnDirection() {
        java.text.Bidi bidi = new java.text.Bidi(Theme.mixedScript(MIXED, Fonts.Weight.REGULAR, 14f).getIterator());
        assertEquals(0, bidi.getBaseLevel(), "forced left-to-right paragraph even though it starts with Hebrew");
        assertEquals(0, bidi.getLevelAt(MIXED.indexOf("rolled")) % 2);
        assertEquals(0, bidi.getLevelAt(MIXED.indexOf("can roll")) % 2);
        assertEquals(0, bidi.getLevelAt(MIXED.indexOf("00:12:05")) % 2, "clock stays in order");
        assertEquals(0, bidi.getLevelAt(MIXED.length() - 1) % 2, "final period stays at the end");
        assertEquals(1, bidi.getLevelAt(MIXED.indexOf('ש')) % 2, "Hebrew name is right to left");
        assertEquals(1, bidi.getLevelAt(MIXED.indexOf('م')) % 2, "Arabic name is right to left");
    }

    @Test void textOutsideBothBundledFontsFallsBackToTheSystemFont() {
        String text = "Player ★ 5";
        AttributedCharacterIterator it = Theme.mixedScript(text, Fonts.Weight.REGULAR, 14f).getIterator();
        Font star = fontAt(it, text.indexOf('★'));
        if (!Fonts.ui(Fonts.Weight.REGULAR, 14f).canDisplay('★') && !Fonts.arabic(Fonts.Weight.REGULAR, 14f).canDisplay('★'))
            assertEquals(Font.DIALOG, star.getFamily());
        assertTrue(fontAt(it, 0).getFamily().startsWith("Rubik"));
    }

    @Test void stillAJTextAreaWithTheSameTextApi() {
        Theme.MessageArea area = new Theme.MessageArea(3, 20, Fonts.Weight.REGULAR, 14f);
        assertTrue(area instanceof JTextArea);
        area.setText(MIXED);
        assertEquals(MIXED, area.getText());
        assertFalse(area.isEditable());
    }

    /** At the side panel's width the longest real messages fit in the three visible rows. */
    @Test void longestMessagesFitInThreeLinesAtTheRailWidth() {
        Theme.MessageArea area = new Theme.MessageArea(3, 20, Fonts.Weight.REGULAR, 14f);
        FontRenderContext frc = new FontRenderContext(null, true, true);
        String[] messages = {
            HE + " rolled a third consecutive 6. This roll is cancelled; earlier moves stay. " + AR + " can roll now.",
            AR + " rolled 3: no piece can move. " + HE + " can roll now.",
            HE + " rolled 6 and UltraBoost 6 (6 x 5 = 30). Choose a highlighted piece or its button.",
            AR + " rolled 5 and UltraBoost 4 (5 x 3 = 15): no piece can move. " + HE + " can roll now.",
            MIXED };
        for (String m : messages) {
            area.setText(m);
            List<TextLayout> lines = area.layoutLines(frc, 272f);
            assertTrue(lines.size() <= 3, lines.size() + " lines for: " + m);
        }
    }

    /** Painting draws every script with real glyphs (no empty boxes) and keeps one baseline per line. */
    @Test void paintedMixedMessageDrawsEveryCharacter() {
        Theme.MessageArea area = new Theme.MessageArea(3, 20, Fonts.Weight.REGULAR, 14f);
        area.setForeground(Color.BLACK);
        area.setText(MIXED);
        area.setSize(272, 80);
        FontRenderContext frc = new FontRenderContext(null, true, true);
        for (TextLayout line : area.layoutLines(frc, 272f)) {
            int start = 0;
            AttributedCharacterIterator it = Theme.mixedScript(MIXED, Fonts.Weight.REGULAR, 14f).getIterator();
            for (char c = it.first(); c != AttributedCharacterIterator.DONE; c = it.next()) {
                Font f = (Font) it.getAttribute(TextAttribute.FONT);
                if (Character.getType(c) != Character.FORMAT) assertNotEquals(f.getMissingGlyphCode(), f.createGlyphVector(frc, String.valueOf(c)).getGlyphCode(0), "glyph for '" + c + "'");
            }
            assertTrue(line.getCharacterCount() > start);
        }
        BufferedImage image = new BufferedImage(272, 80, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics(); area.paint(g); g.dispose();
        int ink = 0;
        for (int x = 0; x < 272; x++) for (int y = 0; y < 80; y++) if (new Color(image.getRGB(x, y), true).getAlpha() > 100) ink++;
        assertTrue(ink > 500, "message was drawn (" + ink + " pixels)");
    }
}
