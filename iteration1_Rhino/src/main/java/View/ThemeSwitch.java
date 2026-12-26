package View;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.MatteBorder;
import javax.swing.table.JTableHeader;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Area;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.prefs.Preferences;

/**
 * Light and dark mode. {@link #set} swaps the palette in {@link Theme}, then walks every open
 * window and replaces the palette colours that components copied when they were built (text
 * colours, backgrounds, table colours, card fills and line borders), so the whole interface
 * changes at once, in the middle of a game too, without rebuilding any screen.
 * The player's choice is kept between runs with {@link Preferences}.
 */
public final class ThemeSwitch {
    static final String TOGGLE_NAME = "themeToggle";
    private static final String KEY = "mode";

    private ThemeSwitch() { }

    /** Applies the mode saved last time (dark when nothing is saved). Call before building the window. */
    public static void loadSaved() {
        try { Theme.use(Theme.Mode.valueOf(prefs().get(KEY, Theme.Mode.DARK.name()))); }
        catch (RuntimeException e) { Theme.use(Theme.Mode.DARK); }   // unknown value or no preference store
    }

    /** Switches to the other mode. Used by the toggle button; does not save the choice. */
    public static void toggle(Component anyComponent) {
        set(Theme.mode() == Theme.Mode.DARK ? Theme.Mode.LIGHT : Theme.Mode.DARK);
    }

    /** Switches every open window to the given mode. */
    static void set(Theme.Mode mode) {
        if (mode == Theme.mode()) return;
        Map<Color, Color> map = switchPalette(mode);
        for (Window window : Window.getWindows()) {
            recolor(window, map);
            window.repaint();
        }
    }

    /** Changes the palette and returns each old palette colour paired with its new value. */
    static Map<Color, Color> switchPalette(Theme.Mode mode) {
        Color[] before = Theme.palette();
        Theme.use(mode);
        Color[] after = Theme.palette();
        Map<Color, Color> map = new LinkedHashMap<>();
        for (int i = 0; i < before.length; i++) map.putIfAbsent(before[i], after[i]);   // the first match wins
        return map;
    }

    /** Swaps palette colours through {@code map} in a component and everything inside it. */
    static void recolor(Component root, Map<Color, Color> map) { recolor(root, map, new IdentityHashMap<>()); }

    private static void save(Theme.Mode mode) {
        try { prefs().put(KEY, mode.name()); }
        catch (RuntimeException ignored) { /* the choice simply is not remembered */ }
    }

    private static Preferences prefs() { return Preferences.userNodeForPackage(ThemeSwitch.class); }

    // ---- recolouring --------------------------------------------------------------------

    static Color map(Map<Color, Color> map, Color c) {
        if (c == null) return null;
        Color to = map.get(c);
        return to == null ? c : to;
    }

    private static void recolor(Component c, Map<Color, Color> map, Map<Component, Boolean> seen) {
        if (seen.put(c, Boolean.TRUE) != null) return;
        if (c.isForegroundSet()) c.setForeground(map(map, c.getForeground()));
        if (c.isBackgroundSet()) c.setBackground(map(map, c.getBackground()));
        if (c instanceof JComponent j) j.setBorder(remap(j.getBorder(), map));
        if (c instanceof Theme.Card card) card.recolor(col -> map(map, col));
        if (c instanceof JTextComponent t) {
            t.setCaretColor(map(map, t.getCaretColor()));
            t.setDisabledTextColor(map(map, t.getDisabledTextColor()));
        }
        if (c instanceof JTable table) {
            table.setSelectionBackground(map(map, table.getSelectionBackground()));
            table.setSelectionForeground(map(map, table.getSelectionForeground()));
            table.setGridColor(map(map, table.getGridColor()));
            JTableHeader header = table.getTableHeader();
            if (header != null) recolor(header, map, seen);
        }
        if (c instanceof AbstractButton b && TOGGLE_NAME.equals(b.getName())) label(b);
        if (c instanceof JComponent j && j.getComponentPopupMenu() != null) recolor(j.getComponentPopupMenu(), map, seen);
        if (c instanceof Container parent) for (Component child : parent.getComponents()) recolor(child, map, seen);
    }

    /** The same border with its palette colours swapped; borders that hold no colour come back unchanged. */
    static Border remap(Border border, Map<Color, Color> map) {
        if (border instanceof CompoundBorder cb) {
            Border outside = remap(cb.getOutsideBorder(), map), inside = remap(cb.getInsideBorder(), map);
            return outside == cb.getOutsideBorder() && inside == cb.getInsideBorder() ? cb : BorderFactory.createCompoundBorder(outside, inside);
        }
        if (border instanceof MatteBorder mb && mb.getTileIcon() == null) {
            Color to = map(map, mb.getMatteColor());
            if (to == mb.getMatteColor()) return mb;
            Insets i = mb.getBorderInsets();
            return BorderFactory.createMatteBorder(i.top, i.left, i.bottom, i.right, to);
        }
        if (border instanceof LineBorder lb) {
            Color to = map(map, lb.getLineColor());
            return to == lb.getLineColor() ? lb : new LineBorder(to, lb.getThickness(), lb.getRoundedCorners());
        }
        return border;
    }

    // ---- the toggle button --------------------------------------------------------------

    /** A ghost button that switches between light and dark mode, with a sun or moon icon. */
    static JButton button() {
        JButton b = Theme.button(TOGGLE_NAME, "", Theme.Kind.GHOST);
        b.setIcon(new ModeIcon(b));
        b.setIconTextGap(8);
        b.getAccessibleContext().setAccessibleDescription("Switches the game between light mode and dark mode");
        b.addActionListener(e -> { toggle(b); save(Theme.mode()); });
        // Wide enough for either label, so the header does not shift when the mode changes.
        b.setPreferredSize(null);
        int widest = 0;
        for (String text : new String[]{"Light mode", "Dark mode"}) { b.setText(text); widest = Math.max(widest, b.getPreferredSize().width); }
        label(b);
        b.setPreferredSize(new Dimension(widest + 6, 38));
        return b;
    }

    /** A header's right-hand button with the mode switch placed before it. */
    static JPanel withToggle(JComponent existing) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); row.setOpaque(false);
        JButton toggle = button();
        // Same height as the button next to it, so the two sit evenly in the header.
        toggle.setPreferredSize(new Dimension(toggle.getPreferredSize().width, existing.getPreferredSize().height));
        row.add(toggle); row.add(existing);
        return row;
    }

    /** The button names the mode it switches to. */
    private static void label(AbstractButton b) {
        String text = Theme.mode() == Theme.Mode.DARK ? "Light mode" : "Dark mode";
        b.setText(text);
        b.getAccessibleContext().setAccessibleName(text);
        b.setToolTipText(Theme.mode() == Theme.Mode.DARK ? "Switch to light mode" : "Switch to dark mode");
    }

    /** A sun in dark mode (the next mode is light) and a moon in light mode, in the button's text colour. */
    private record ModeIcon(AbstractButton owner) implements Icon {
        @Override public void paintIcon(Component c, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(owner.getForeground());
            float cx = x + 8, cy = y + 8;
            if (Theme.mode() == Theme.Mode.DARK) {
                g.fill(new Ellipse2D.Float(cx - 3.5f, cy - 3.5f, 7, 7));
                g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                for (int k = 0; k < 8; k++) {
                    double a = Math.PI / 4 * k;
                    g.drawLine((int) Math.round(cx + Math.cos(a) * 5.5), (int) Math.round(cy + Math.sin(a) * 5.5),
                        (int) Math.round(cx + Math.cos(a) * 7.5), (int) Math.round(cy + Math.sin(a) * 7.5));
                }
            } else {
                Area moon = new Area(new Ellipse2D.Float(cx - 6.5f, cy - 6.5f, 13, 13));
                moon.subtract(new Area(new Ellipse2D.Float(cx - 3f, cy - 9f, 13, 13)));
                g.fill(moon);
            }
            g.dispose();
        }
        @Override public int getIconWidth() { return 16; }
        @Override public int getIconHeight() { return 16; }
    }
}
