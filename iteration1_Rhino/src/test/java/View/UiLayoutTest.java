package View;

import Controller.GameController;
import Model.Difficulty;
import Model.PlayerColor;
import Model.PlayerSpec;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Acceptance checks for the redesigned screens, written against the CURRENT screens.
 *
 * <p>BLOCKED: these fail on today's GamePanel/SetupPanel (Worod's files) and are disabled so the
 * existing build stays green. They are enabled in the same commit that changes those screens,
 * once Worod has approved. They only read component names the existing ControllerUiTest uses;
 * they change no production code.
 */
@Tag("gui")
@Disabled("Blocked until the approved GamePanel redesign: fails on current screens (see class comment)")
class UiLayoutTest {
    static final String[] ESSENTIAL = {"roll", "piece0", "piece1", "piece2", "piece3", "dieResult", "currentPlayer", "gameClock", "gameStatus", "newGameFromBoard", "board"};
    private GameController controller;

    static <T> T edt(Callable<T> action) throws Exception { FutureTask<T> f = new FutureTask<>(action); SwingUtilities.invokeAndWait(f); return f.get(); }
    static Component find(Container root, String name) {
        for (Component c : root.getComponents()) {
            if (name.equals(c.getName())) return c;
            if (c instanceof Container nested) { Component r = find(nested, name); if (r != null) return r; }
        }
        return null;
    }
    static List<JLabel> labels(Container root) {
        List<JLabel> out = new ArrayList<>();
        for (Component c : root.getComponents()) { if (c instanceof JLabel l && l.isShowing()) out.add(l); if (c instanceof Container k) out.addAll(labels(k)); }
        return out;
    }

    @BeforeEach void open() throws Exception { edt(() -> { controller = new GameController(() -> () -> 6); controller.show(); return null; }); }
    @AfterEach void close() throws Exception { edt(() -> { controller.window().dispose(); return null; }); }

    /** UI-QA-01: at the minimum window size every essential game control is fully visible without scrolling. */
    @Test void essentialGameControlsAreFullyVisibleAt900x640() throws Exception {
        edt(() -> {
            controller.startGame(List.of(new PlayerSpec("Maya", PlayerColor.GREEN), new PlayerSpec("Omar", PlayerColor.BLUE)), Difficulty.EASY);
            controller.window().setSize(900, 640); controller.window().validate(); return null;
        });
        List<String> hidden = edt(() -> {
            List<String> out = new ArrayList<>();
            for (String name : ESSENTIAL) {
                Component c = find(controller.window(), name);
                if (!(c instanceof JComponent j) || !c.isShowing()) { out.add(name + " (not showing)"); continue; }
                Rectangle visible = j.getVisibleRect();
                if (visible.width < j.getWidth() || visible.height < j.getHeight()) out.add(name + " (clipped " + visible.width + "x" + visible.height + " of " + j.getWidth() + "x" + j.getHeight() + ")");
            }
            return out;
        });
        assertTrue(hidden.isEmpty(), "Not fully visible at 900x640: " + hidden);
    }

    /** Hebrew and Arabic names must not reorder the English text around them. */
    @Test void rightToLeftNamesDoNotReorderPlayerLines() throws Exception {
        edt(() -> { controller.startGame(List.of(new PlayerSpec("שאדי מג׳דוב", PlayerColor.GREEN), new PlayerSpec("محمد قادري", PlayerColor.RED)), Difficulty.EASY); return null; });
        List<String> flipped = edt(() -> {
            List<String> out = new ArrayList<>();
            for (JLabel l : labels(controller.window())) {
                String t = l.getText();
                if (t == null || !t.matches("(?s).*[A-Za-z].*") || !(t.matches("(?s).*[\\u0590-\\u05FF\\u0600-\\u06FF].*"))) continue;
                if (new java.text.Bidi(t, java.text.Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT).getBaseLevel() != 0) out.add(t);
            }
            return out;
        });
        assertTrue(flipped.isEmpty(), "Lines displayed right-to-left as a whole: " + flipped);
    }
}
