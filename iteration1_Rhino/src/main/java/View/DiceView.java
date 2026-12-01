package View;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Paints one die: the standard die with real pips, or a Boost / UltraBoost accelerator die
 * with its number and name. It only displays the value it is given; it never rolls, decides
 * or changes game state. {@link #rollTo} plays a short cosmetic tumble that ends on the given
 * value, while {@link #value()} and the accessible name report the final value at once, so
 * callers and tests never wait for the animation.
 *
 * <p>Threading: like every Swing component, call {@link #setValue}, {@link #rollTo} and
 * {@link #setAnimated} on the Swing event dispatch thread (EDT). The animation uses a
 * {@link javax.swing.Timer}, which also runs on the EDT, so no other synchronization is needed.
 *
 * <p>Used by GamePanel for the step die and the Boost / UltraBoost die.
 */
public final class DiceView extends JComponent {
    private static final long serialVersionUID = 1L;
    /** Which die this view shows, with its allowed values (0 = not rolled yet). */
    public enum Kind {
        STANDARD("Standard die", 6), BOOST("Boost die", 3), ULTRABOOST("UltraBoost die", 6);
        private final String spoken; private final int max;
        Kind(String spoken, int max) { this.spoken = spoken; this.max = max; }
        public int max() { return max; }
        public String spoken() { return spoken; }
    }

    static final Color BODY = new Color(0xFAF8F3), EDGE = new Color(0xC9C2B2), PIP = new Color(0x1D2433);
    static final Color ACCEL_BODY = new Color(0x1F4A37), TEXT = new Color(0xF2F4F8);
    static final Color BOOST_ACCENT = new Color(0x7AA7F2), ULTRA_ACCENT = new Color(0xF2C451);
    static final int ANIMATION_MS = 520, FRAME_MS = 30;
    /** Pip radius as a fraction of the die face (about 6.6 px on a 72 px die). */
    static final double PIP_RADIUS = 0.094;

    private final Kind kind;
    private int value;          // the real, final value
    private int shownFace;      // what is painted now (differs only while tumbling)
    private double angle, lift; // tumble rotation (radians) and vertical lift (fraction of size)
    private boolean animated = true;
    private Timer timer;
    private long startedAt;

    public DiceView(Kind kind) {
        this.kind = java.util.Objects.requireNonNull(kind);
        setOpaque(false);
        setPreferredSize(new Dimension(72, 72));
        setMinimumSize(new Dimension(40, 40));
        updateAccessibleName();
    }

    public Kind kind() { return kind; }
    /** The final value; 0 means not rolled yet. */
    public int value() { return value; }
    /** True while the cosmetic tumble is playing. */
    public boolean isAnimating() { return timer != null && timer.isRunning(); }
    /** Turn the tumble off (for tests or reduced motion). Values then change instantly. */
    public void setAnimated(boolean animated) { this.animated = animated; if (!animated) finish(); }

    /** Shows the value immediately, without animation. */
    public void setValue(int newValue) {
        validate(newValue);
        stopTimer();
        value = newValue; shownFace = newValue; angle = 0; lift = 0;
        updateAccessibleName(); repaint();
    }

    /** Shows the value after a short tumble. The final value is reported at once. Call on the EDT. */
    public void rollTo(int newValue) {
        validate(newValue);
        value = newValue; updateAccessibleName();
        if (!animated || newValue == 0 || !isDisplayable()) { setValue(newValue); return; }
        stopTimer();
        startedAt = System.nanoTime();
        timer = new Timer(FRAME_MS, e -> tick());
        timer.start();
        tick();
    }

    private void tick() {
        double t = Math.min(1.0, (System.nanoTime() - startedAt) / 1e6 / ANIMATION_MS);
        if (t >= 1.0) { finish(); return; }
        double ease = 1 - Math.pow(1 - t, 3);                     // ease-out cubic
        angle = Math.toRadians(28) * (1 - ease) * Math.sin(t * Math.PI * 3);
        lift = 0.10 * Math.sin(Math.PI * t) * (1 - ease);
        int step = (int) (t * 9);                                  // face changes slow down with ease
        shownFace = tumbleFace(value, step, kind.max());
        repaint();
    }

    private void finish() { stopTimer(); shownFace = value; angle = 0; lift = 0; repaint(); }
    private void stopTimer() { if (timer != null) { timer.stop(); timer = null; } }

    /** A deterministic in-between face that is never the final value, so the landing is visible. */
    static int tumbleFace(int target, int step, int max) {
        if (max < 2) return target;
        int face = ((target + step * 2) % max) + 1;
        return face == target ? (face % max) + 1 : face;
    }

    private void validate(int v) {
        if (v < 0 || v > kind.max())
            throw new IllegalArgumentException(kind.spoken() + " values are 1-" + kind.max() + " (0 = not rolled).");
    }

    /** JComponent has no accessible context of its own; expose the die to screen readers as a label. */
    @Override public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                private static final long serialVersionUID = 1L;
                @Override public javax.accessibility.AccessibleRole getAccessibleRole() { return javax.accessibility.AccessibleRole.LABEL; }
            };
        }
        return accessibleContext;
    }

    private void updateAccessibleName() {
        String name = value == 0 ? kind.spoken() + ", not rolled yet" : kind.spoken() + " showing " + value;
        getAccessibleContext().setAccessibleName(name);
        setToolTipText(name);
    }

    /** Pip centres for a standard die face, in a unit square (0..1). */
    static double[][] pipLayout(int face) {
        double a = 0.25, m = 0.5, b = 0.75;
        return switch (face) {
            case 1 -> new double[][]{{m, m}};
            case 2 -> new double[][]{{a, a}, {b, b}};
            case 3 -> new double[][]{{a, a}, {m, m}, {b, b}};
            case 4 -> new double[][]{{a, a}, {b, a}, {a, b}, {b, b}};
            case 5 -> new double[][]{{a, a}, {b, a}, {m, m}, {a, b}, {b, b}};
            case 6 -> new double[][]{{a, a}, {b, a}, {a, m}, {b, m}, {a, b}, {b, b}};
            default -> new double[0][];
        };
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            double size = Math.min(getWidth(), getHeight()) * 0.86;
            double x = (getWidth() - size) / 2, y = (getHeight() - size) / 2 - lift * size;
            double arc = size * 0.24;

            paintShadow(g, x, (getHeight() - size) / 2, size, arc);
            AffineTransform saved = g.getTransform();
            g.rotate(angle, x + size / 2, y + size / 2);
            if (kind == Kind.STANDARD) paintStandard(g, x, y, size, arc); else paintAccelerator(g, x, y, size, arc);
            g.setTransform(saved);
        } finally { g.dispose(); }
    }

    private void paintShadow(Graphics2D g, double x, double restingY, double size, double arc) {
        double spread = 1 - lift * 4; // the shadow tightens as the die lifts
        for (int i = 4; i >= 1; i--) {
            g.setColor(new Color(0, 0, 0, (int) (18 * spread)));
            double grow = i * size * 0.025;
            g.fill(new RoundRectangle2D.Double(x - grow / 2, restingY + size * 0.08 - grow / 2 + i, size + grow, size + grow, arc + grow, arc + grow));
        }
    }

    private void paintStandard(Graphics2D g, double x, double y, double size, double arc) {
        g.setColor(EDGE);                                                  // lower edge gives thickness
        g.fill(new RoundRectangle2D.Double(x, y + size * 0.045, size, size, arc, arc));
        g.setPaint(new GradientPaint((float) x, (float) y, Color.WHITE, (float) x, (float) (y + size), BODY));
        g.fill(new RoundRectangle2D.Double(x, y, size, size, arc, arc));
        if (shownFace == 0) {                                              // not rolled: a quiet dash
            g.setColor(new Color(0x9AA3B5));
            g.fill(new RoundRectangle2D.Double(x + size * 0.36, y + size * 0.47, size * 0.28, size * 0.06, size * 0.06, size * 0.06));
            return;
        }
        double inset = size * 0.08, area = size - 2 * inset, r = size * PIP_RADIUS;
        for (double[] p : pipLayout(shownFace)) {
            double cx = x + inset + p[0] * area, cy = y + inset + p[1] * area;
            g.setColor(new Color(255, 255, 255, 170));                     // pressed-in pip: light lower rim
            g.fill(new Ellipse2D.Double(cx - r, cy - r + size * 0.012, 2 * r, 2 * r));
            g.setPaint(new RadialGradientPaint((float) (cx - r * 0.3), (float) (cy - r * 0.3), (float) (r * 1.4),
                new float[]{0f, 1f}, new Color[]{new Color(0x3A4256), PIP}));
            g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
        }
    }

    private void paintAccelerator(Graphics2D g, double x, double y, double size, double arc) {
        Color accent = kind == Kind.BOOST ? BOOST_ACCENT : ULTRA_ACCENT;
        g.setColor(ACCEL_BODY.darker());
        g.fill(new RoundRectangle2D.Double(x, y + size * 0.045, size, size, arc, arc));
        g.setColor(ACCEL_BODY);
        g.fill(new RoundRectangle2D.Double(x, y, size, size, arc, arc));
        g.setColor(accent);
        g.setStroke(new BasicStroke((float) Math.max(1.5, size * 0.03)));
        g.draw(new RoundRectangle2D.Double(x + 1, y + 1, size - 2, size - 2, arc, arc));
        String number = shownFace == 0 ? "–" : Integer.toString(shownFace);
        g.setColor(TEXT);
        g.setFont(Fonts.ui(Fonts.Weight.BOLD, (float) (size * 0.42)));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(number, (float) (x + (size - fm.stringWidth(number)) / 2), (float) (y + size * 0.55));
        String label = kind == Kind.BOOST ? "BOOST" : "ULTRA";
        g.setColor(accent);
        g.setFont(Fonts.ui(Fonts.Weight.SEMIBOLD, (float) Math.max(9, size * 0.15)));
        fm = g.getFontMetrics();
        g.drawString(label, (float) (x + (size - fm.stringWidth(label)) / 2), (float) (y + size * 0.82));
    }
}
