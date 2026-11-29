package View;

import Controller.GameController;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import javax.swing.*;
import java.awt.*;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import static org.junit.jupiter.api.Assertions.*;

/** The main window must open inside the usable screen area: never under a taskbar, on any monitor. */
class WindowPlacementTest {

    /**
     * Screens as Java reports them on Windows (logical pixels after display scaling) with the
     * taskbar on each side, small screens, and monitors left or right of the primary one.
     * Columns: screen x, y, width, height, then taskbar insets top, left, bottom, right.
     */
    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "'1920x1080, taskbar bottom',        0, 0, 1920, 1080,  0,  0, 48,  0",
        "'1920x1080, taskbar top',           0, 0, 1920, 1080, 48,  0,  0,  0",
        "'1920x1080, taskbar left',          0, 0, 1920, 1080,  0, 62,  0,  0",
        "'1920x1080, taskbar right',         0, 0, 1920, 1080,  0,  0,  0, 62",
        "'1366x768, taskbar bottom',         0, 0, 1366,  768,  0,  0, 40,  0",
        "'1920x1080 at 125% = 1536x864',     0, 0, 1536,  864,  0,  0, 48,  0",
        "'1920x1080 at 150% = 1280x720',     0, 0, 1280,  720,  0,  0, 48,  0",
        "'2560x1440 at 175% = 1463x823',     0, 0, 1463,  823,  0,  0, 48,  0",
        "'1024x600 netbook',                 0, 0, 1024,  600,  0,  0, 40,  0",
        "'second monitor to the right',   1920, 0, 1920, 1080,  0,  0, 48,  0",
        "'monitor to the left (negative x)', -1366, 120, 1366, 768, 0, 0, 40, 0"})
    void windowFitsInsideTheUsableAreaAndKeepsTheMinimumWhenPossible(String name, int x, int y, int w, int h, int top, int left, int bottom, int right) {
        Rectangle usable = new Rectangle(x + left, y + top, w - left - right, h - top - bottom);
        Rectangle win = MainWindow.placement(usable, MainWindow.PREFERRED_SIZE, MainWindow.MINIMUM_SIZE);
        assertTrue(usable.contains(win), name + ": window " + win + " must lie inside usable area " + usable);
        assertEquals(Math.min(MainWindow.MINIMUM_SIZE.width, usable.width) <= win.width, true, "width respects the minimum where it fits");
        assertTrue(win.height >= Math.min(MainWindow.MINIMUM_SIZE.height, usable.height), name + ": height respects the minimum where it fits");
        assertTrue(win.width <= MainWindow.PREFERRED_SIZE.width && win.height <= MainWindow.PREFERRED_SIZE.height, "never larger than preferred");
        int leftGap = win.x - usable.x, rightGap = usable.x + usable.width - (win.x + win.width);
        int topGap = win.y - usable.y, bottomGap = usable.y + usable.height - (win.y + win.height);
        assertTrue(Math.abs(leftGap - rightGap) <= 1 && Math.abs(topGap - bottomGap) <= 1, name + ": centred in the usable area");
    }

    @Test void largeScreenGetsThePreferredSize() {
        Rectangle win = MainWindow.placement(new Rectangle(0, 0, 2560, 1392), MainWindow.PREFERRED_SIZE, MainWindow.MINIMUM_SIZE);
        assertEquals(MainWindow.PREFERRED_SIZE, win.getSize());
    }

    static <T> T edt(Callable<T> action) throws Exception { FutureTask<T> f = new FutureTask<>(action); SwingUtilities.invokeAndWait(f); return f.get(); }

    /** The real window, on the screen this test runs on, opens inside that screen's usable area. */
    @Tag("gui")
    @Test void realWindowOpensInsideTheUsableArea() throws Exception {
        GameController controller = edt(() -> { GameController c = new GameController(); c.show(); return c; });
        try {
            Rectangle[] r = edt(() -> new Rectangle[]{controller.window().getBounds(), MainWindow.usableArea(controller.window().getGraphicsConfiguration())});
            assertTrue(r[1].contains(r[0]), "window " + r[0] + " inside usable area " + r[1]);
        } finally { edt(() -> { controller.window().dispose(); return null; }); }
    }
}
