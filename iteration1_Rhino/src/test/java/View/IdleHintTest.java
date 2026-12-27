package View;

import org.junit.jupiter.api.*;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import static org.junit.jupiter.api.Assertions.*;

/** Feature: after a quiet spell, the control to use next pulses; any key press or click stops it. */
@Tag("gui")
class IdleHintTest {
    private JFrame frame;
    private JButton next, unavailable;
    private IdleHint hint;
    private final java.util.List<Boolean> boardCalls = new java.util.ArrayList<>();

    static <T> T edt(Callable<T> action) throws Exception {
        FutureTask<T> future = new FutureTask<>(action); SwingUtilities.invokeAndWait(future); return future.get();
    }

    @BeforeEach void showScreen() throws Exception {
        edt(() -> {
            JPanel screen = new JPanel(new FlowLayout());
            next = Theme.button("roll", "Roll die", Theme.Kind.PRIMARY);
            unavailable = Theme.button("piece0", "1", Theme.Kind.SECONDARY);
            unavailable.setEnabled(false);
            screen.add(next); screen.add(unavailable);
            hint = new IdleHint(screen, () -> List.of(next, unavailable), boardCalls::add);
            hint.setDelay(150);   // 10 seconds in the game; short here so the test is quick
            frame = new JFrame("idle hint");
            frame.setContentPane(screen); frame.pack(); frame.setVisible(true);
            return null;
        });
    }

    @AfterEach void close() throws Exception { edt(() -> { frame.dispose(); return null; }); }

    @Test void nothingPulsesBeforeTheWaitIsOver() throws Exception {
        edt(() -> { hint.activity(); return null; });
        assertFalse(edt(hint::pulsing));
        assertNull(edt(() -> next.getClientProperty(IdleHint.PULSE)));
    }

    @Test void afterTheWaitOnlyTheAvailableControlPulses() throws Exception {
        Thread.sleep(600);
        assertTrue(edt(hint::pulsing), "the hint starts after the quiet spell");
        assertNotNull(edt(() -> next.getClientProperty(IdleHint.PULSE)), "Roll die pulses");
        assertNull(edt(() -> unavailable.getClientProperty(IdleHint.PULSE)), "a disabled piece never pulses");
        assertEquals(List.of(true), edt(() -> List.copyOf(boardCalls)), "the board is told to light its movable pieces");
    }

    @Test void theBoardIsToldWhenTheHintStops() throws Exception {
        Thread.sleep(600);
        edt(() -> { hint.activity(); return null; });
        assertEquals(List.of(true, false), edt(() -> List.copyOf(boardCalls)));
    }

    @Test void aKeyPressStopsThePulseAndStartsTheWaitAgain() throws Exception {
        Thread.sleep(600);
        assertTrue(edt(hint::pulsing));
        edt(() -> {
            Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(
                new KeyEvent(next, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_A, 'a'));
            return null;
        });
        edt(() -> null);   // let the posted key event be handled
        assertFalse(edt(hint::pulsing), "any key press counts as activity");
        assertNull(edt(() -> next.getClientProperty(IdleHint.PULSE)), "the glow is cleared at once");
        Thread.sleep(600);
        assertTrue(edt(hint::pulsing), "and after another quiet spell the hint comes back");
    }
}
