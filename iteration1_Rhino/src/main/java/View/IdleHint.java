package View;

import javax.swing.*;
import java.awt.*;
import java.awt.event.AWTEventListener;
import java.awt.event.HierarchyEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Helps a player who seems stuck: when the screen has been showing for a while with no click or
 * key press, the control to use next pulses gently: Roll die when it is time to roll; when a piece
 * must be chosen, the numbered buttons of the pieces that can move and those pieces on the board
 * (all the pieces in the castle when one may come out).
 * Any click or key press anywhere in the game stops the pulse and starts the wait again.
 * The pulse itself is painted by {@link Theme.RoundButtonUI}, from the button's client property.
 */
final class IdleHint {
    static final int DEFAULT_DELAY_MS = 10_000;
    /** Client property read by the button painter: a Float from 0 (off) to 1 (brightest). */
    static final String PULSE = "rhino.pulse";
    private static final double PULSE_SECONDS = 1.4;   // one slow breath: bright and back

    private final JComponent screen;
    private final Supplier<List<? extends AbstractButton>> targets;
    /** Told when the hint starts (true) and stops (false), so the board can light its pieces too. */
    private final Consumer<Boolean> onHint;
    private final Timer idle;
    private final Timer pulse = new Timer(40, e -> step());
    private final AWTEventListener input = event -> {
        int id = event.getID();
        if (id == MouseEvent.MOUSE_PRESSED || id == MouseEvent.MOUSE_WHEEL || id == KeyEvent.KEY_PRESSED) activity();
    };
    private List<? extends AbstractButton> lit = List.of();
    private long pulseStart;
    private boolean listening;

    IdleHint(JComponent screen, Supplier<List<? extends AbstractButton>> targets) {
        this(screen, targets, on -> { });
    }

    IdleHint(JComponent screen, Supplier<List<? extends AbstractButton>> targets, Consumer<Boolean> onHint) {
        this.screen = screen;
        this.targets = targets;
        this.onHint = onHint;
        idle = new Timer(DEFAULT_DELAY_MS, e -> start());
        idle.setRepeats(false);
        // Count the wait only while the screen is on show; listen to the mouse and keyboard only then.
        screen.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) == 0) return;
            if (screen.isShowing()) { listen(true); activity(); }
            else { listen(false); idle.stop(); stopPulse(); }
        });
    }

    /** How long the screen must stay quiet before the hint starts (tests use a short delay). */
    void setDelay(int millis) { idle.setInitialDelay(millis); idle.setDelay(millis); }

    /** Something happened: stop any hint and start waiting again. */
    void activity() {
        stopPulse();
        if (screen.isShowing()) idle.restart(); else idle.stop();
    }

    boolean pulsing() { return pulse.isRunning(); }

    private void listen(boolean on) {
        if (on == listening) return;
        listening = on;
        try {
            long mask = AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_WHEEL_EVENT_MASK | AWTEvent.KEY_EVENT_MASK;
            if (on) Toolkit.getDefaultToolkit().addAWTEventListener(input, mask);
            else Toolkit.getDefaultToolkit().removeAWTEventListener(input);
        } catch (SecurityException ignored) { /* no global input: the hint still restarts on every new game state */ }
    }

    private void start() {
        if (!screen.isShowing()) return;
        lit = targets.get().stream().filter(b -> b.isEnabled() && b.isShowing()).toList();
        if (lit.isEmpty()) return;   // nothing to press right now (for example, a question is open)
        pulseStart = System.currentTimeMillis();
        pulse.start();
        onHint.accept(true);
    }

    private void step() {
        double t = (System.currentTimeMillis() - pulseStart) / 1000.0;
        float strength = (float) (0.5 - 0.5 * Math.cos(t * 2 * Math.PI / PULSE_SECONDS));
        for (AbstractButton b : lit) {
            b.putClientProperty(PULSE, b.isEnabled() ? strength : null);
            b.repaint();
        }
    }

    private void stopPulse() {
        if (pulse.isRunning()) onHint.accept(false);
        pulse.stop();
        for (AbstractButton b : lit) { b.putClientProperty(PULSE, null); b.repaint(); }
        lit = List.of();
    }
}
