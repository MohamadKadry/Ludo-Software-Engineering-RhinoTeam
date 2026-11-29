package View;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.FutureTask;
import java.util.concurrent.Callable;
import static org.junit.jupiter.api.Assertions.*;

/** The die only displays values it is given; it validates them and reports the final value at once. */
class DiceViewTest {
    static <T> T edt(Callable<T> action) throws Exception {
        FutureTask<T> f = new FutureTask<>(action); SwingUtilities.invokeAndWait(f); return f.get();
    }

    @Test void valueRangesFollowTheSrsDiceDefinitions() {
        DiceView standard = new DiceView(DiceView.Kind.STANDARD), boost = new DiceView(DiceView.Kind.BOOST), ultra = new DiceView(DiceView.Kind.ULTRABOOST);
        for (int v = 0; v <= 6; v++) { standard.setValue(v); ultra.setValue(v); }
        for (int v = 0; v <= 3; v++) boost.setValue(v);
        assertThrows(IllegalArgumentException.class, () -> standard.setValue(7));
        assertThrows(IllegalArgumentException.class, () -> standard.setValue(-1));
        assertThrows(IllegalArgumentException.class, () -> boost.setValue(4), "Boost is 1-3 (FR-DICE-03)");
        assertThrows(IllegalArgumentException.class, () -> ultra.rollTo(7));
        assertThrows(NullPointerException.class, () -> new DiceView(null));
    }

    @Test void rejectedValueLeavesThePreviousValue() {
        DiceView die = new DiceView(DiceView.Kind.BOOST); die.setValue(2);
        assertThrows(IllegalArgumentException.class, () -> die.rollTo(5));
        assertEquals(2, die.value());
    }

    @Test void accessibleNameAndTooltipSayWhatIsShown() {
        DiceView die = new DiceView(DiceView.Kind.STANDARD);
        assertEquals("Standard die, not rolled yet", die.getAccessibleContext().getAccessibleName());
        die.setValue(4);
        assertEquals("Standard die showing 4", die.getAccessibleContext().getAccessibleName());
        assertEquals("Standard die showing 4", die.getToolTipText());
        DiceView boost = new DiceView(DiceView.Kind.BOOST); boost.setValue(3);
        assertEquals("Boost die showing 3", boost.getAccessibleContext().getAccessibleName());
    }

    @Test void rollOnAComponentNotOnScreenSetsTheValueWithoutAnimating() {
        DiceView die = new DiceView(DiceView.Kind.STANDARD);
        die.rollTo(5);
        assertEquals(5, die.value());
        assertFalse(die.isAnimating());
    }

    @Test void pipLayoutsMatchARealDie() {
        for (int face = 1; face <= 6; face++) assertEquals(face, DiceView.pipLayout(face).length, "face " + face);
        assertEquals(0, DiceView.pipLayout(0).length);
        for (int face = 1; face <= 6; face++) {
            Set<String> mirrored = new HashSet<>(), original = new HashSet<>();
            for (double[] p : DiceView.pipLayout(face)) { original.add(p[0] + "," + p[1]); mirrored.add((1 - p[0]) + "," + (1 - p[1])); }
            assertEquals(original, mirrored, "face " + face + " is point-symmetric like a real die");
        }
    }

    @Test void tumbleNeverShowsTheFinalFaceBeforeLanding() {
        for (int target = 1; target <= 6; target++)
            for (int step = 0; step < 12; step++) {
                int face = DiceView.tumbleFace(target, step, 6);
                assertNotEquals(target, face); assertTrue(face >= 1 && face <= 6);
            }
        for (int target = 1; target <= 3; target++)
            for (int step = 0; step < 12; step++) assertNotEquals(target, DiceView.tumbleFace(target, step, 3));
    }

    @ParameterizedTest @ValueSource(ints = {1, 2, 3, 4, 5, 6})
    void paintedFaceHasDarkPipsExactlyWhereTheLayoutSays(int face) {
        DiceView die = new DiceView(DiceView.Kind.STANDARD); die.setSize(100, 100); die.setValue(face);
        BufferedImage image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics(); die.paint(g); g.dispose();
        double size = 86, x = 7, inset = size * 0.08, area = size - 2 * inset;
        for (double[] p : DiceView.pipLayout(face)) {
            Color c = new Color(image.getRGB((int) Math.round(x + inset + p[0] * area), (int) Math.round(x + inset + p[1] * area)), true);
            assertTrue(c.getRed() + c.getGreen() + c.getBlue() < 200, "dark pip at " + p[0] + "," + p[1]);
        }
        if (face % 2 == 0) {
            Color centre = new Color(image.getRGB(50, 50), true);
            assertTrue(centre.getRed() > 200, "even faces have no centre pip");
        }
    }

    @Tag("gui")
    @Test void rollOnScreenAnimatesThenLandsOnTheFinalValue() throws Exception {
        JFrame frame = edt(() -> { JFrame f = new JFrame(); DiceView d = new DiceView(DiceView.Kind.STANDARD); d.setName("die"); f.add(d); f.pack(); f.setVisible(true); return f; });
        try {
            DiceView die = edt(() -> (DiceView) frame.getContentPane().getComponent(0));
            edt(() -> { die.rollTo(5); return null; });
            assertEquals(5, (int) edt(die::value), "final value is reported immediately");
            assertTrue(edt(die::isAnimating), "tumble is playing");
            long deadline = System.currentTimeMillis() + 3000;
            while (edt(die::isAnimating) && System.currentTimeMillis() < deadline) Thread.sleep(50);
            assertFalse(edt(die::isAnimating), "tumble ends within " + DiceView.ANIMATION_MS + " ms plus slack");
            edt(() -> { die.setAnimated(false); die.rollTo(2); return null; });
            assertFalse(edt(die::isAnimating)); assertEquals(2, (int) edt(die::value));
        } finally { edt(() -> { frame.dispose(); return null; }); }
    }
}
