package View;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import javax.swing.JLabel;
import java.awt.*;
import java.awt.image.BufferedImage;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Renders player lines with a real Swing label and the bundled fonts, and checks that
 * the displayed line has exactly the ink of its visible characters: no square boxes from
 * the invisible direction markers. Runs without a screen (paints into an image).
 */
class BidiRenderingTest {
    static final String TAIL = " – 0/4 on route";

    static BufferedImage render(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Fonts.forText(text, Fonts.Weight.MEDIUM, 24f));
        label.setForeground(Color.BLACK); label.setBackground(Color.WHITE); label.setOpaque(true);
        label.setSize(700, 44);
        BufferedImage image = new BufferedImage(700, 44, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics(); label.paint(g); g.dispose();
        return image;
    }

    /** Number of dark pixels: the amount of ink the line draws. */
    static int ink(BufferedImage image) {
        int n = 0;
        for (int x = 0; x < image.getWidth(); x++)
            for (int y = 0; y < image.getHeight(); y++) if ((image.getRGB(x, y) & 0xFF) < 128) n++;
        return n;
    }

    @ParameterizedTest
    @ValueSource(strings = {"Worod", "Maya", "Player 4", "O'Brien-Smith", "שאדי מג׳דוב", "محمد قادري", "Maya שרה", "שחקן 2!"})
    void displayedLineDrawsOnlyItsVisibleCharacters(String name) {
        String shown = Bidi.isolate(name) + TAIL;
        String visibleOnly = Bidi.stripControls(shown);
        assertEquals(ink(render(visibleOnly)), ink(render(shown)),
            "extra ink means the markers were drawn as boxes: " + name);
    }

    @Test void englishLineIsPixelIdenticalToPlainText() {
        BufferedImage shown = render(Bidi.isolate("Worod") + TAIL), plain = render("Worod" + TAIL);
        for (int x = 0; x < shown.getWidth(); x++)
            for (int y = 0; y < shown.getHeight(); y++) assertEquals(plain.getRGB(x, y), shown.getRGB(x, y), "pixel " + x + "," + y);
    }

    /**
     * Sanity check of the method itself: on platforms where Java draws markers in an
     * English-only line as boxes (the bug), the ink comparison must detect them.
     * Skipped where the platform hides the markers anyway, since there is nothing to detect.
     */
    @Test void inkComparisonDetectsBoxesWhenThePlatformDrawsThem() {
        int withMarkers = ink(render("⁨Worod⁩" + TAIL)), plain = ink(render("Worod" + TAIL));
        assumeTrue(withMarkers != plain, "this platform does not draw isolate markers in English-only lines");
        assertTrue(withMarkers > plain);
    }
}
