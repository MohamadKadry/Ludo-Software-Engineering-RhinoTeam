package View;

import Model.PlayerColor;

import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Rhino Ludo design system for Swing: colours, type, buttons, cards and fields.
 * "Felt Table": every screen sits on the same green felt, with brass trim, wooden frames and cream
 * text; the four player colours are the only saturated colours.
 */
final class Theme {
    // Table and surfaces
    static final Color TABLE = new Color(0x0E2A1F), PANEL = new Color(0x163A2B), RAISED = new Color(0x1F4A37);
    static final Color LINE = new Color(0x4B6A4C), LINE_SOFT = new Color(0x2A4E3B), OUTLINE = new Color(0x8A7440);
    static final Color TEXT = new Color(0xF6F0DC), MUTED = new Color(0xCDBF98), FAINT = new Color(0x9C987A), DISABLED = new Color(0x6E7A66);
    static final Color FOCUS = new Color(0xF0D48C), ERROR = new Color(0xFFB4A9), ERROR_LINE = new Color(0xFF8A7E);
    // Felt, wood and brass
    static final Color FELT_CENTRE = new Color(0x1B5A40), FELT_MID = new Color(0x0F3324), FELT_EDGE = new Color(0x0B1712);
    static final Color BRASS = new Color(0xB08D3C), BRASS_LIGHT = new Color(0xE2C27A), BRASS_TOP = new Color(0xF0D48C), BRASS_LOW = new Color(0xC9A24A);
    static final Color ON_BRASS = new Color(0x2A1C0C);
    // Board
    static final Color PAPER = new Color(0xFAF8F3), BOARD_LINE = new Color(0xD9D4C7), BOARD_INK = new Color(0x2A2F3A);
    // Kept for compatibility with earlier code: INK = main text, BACKGROUND = table.
    static final Color INK = TEXT, BACKGROUND = TABLE;

    static final int RADIUS_CONTROL = 8, RADIUS_PANEL = 12;

    private Theme() { }

    /** The shared table: green felt lit from the centre, with a faint nap. Used behind every screen. */
    static void paintFelt(Graphics graphics, int w, int h) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Float(w * 0.5f, h * 0.46f), Math.max(1, Math.max(w, h) * 0.75f),
            new float[]{0f, 0.38f, 0.75f}, new Color[]{FELT_CENTRE, FELT_MID, FELT_EDGE}));
        g.fillRect(0, 0, w, h);
        g.setColor(new Color(255, 255, 255, 4));
        for (int x = -h; x < w; x += 6) g.drawLine(x, h, x + h / 2, 0);
        g.dispose();
    }

    /** A panel that paints the felt table behind its children. */
    static JPanel feltPanel(LayoutManager layout) {
        return new JPanel(layout) {
            private static final long serialVersionUID = 1L;
            @Override protected void paintComponent(Graphics g) { paintFelt(g, getWidth(), getHeight()); }
        };
    }

    // ---- player colours ------------------------------------------------------------------

    /** Saturated piece colour. */
    static Color piece(PlayerColor c) {
        return switch (c) { case GREEN -> new Color(0x1F9D6B); case YELLOW -> new Color(0xE9B42C); case BLUE -> new Color(0x2F6FDB); case RED -> new Color(0xD9483B); };
    }
    /** Lighter variant for text on the dark table (contrast at least 4.5:1). */
    static Color text(PlayerColor c) {
        return switch (c) { case GREEN -> new Color(0x45C08E); case YELLOW -> new Color(0xF2C451); case BLUE -> new Color(0x7AA7F2); case RED -> new Color(0xF28376); };
    }
    /** Pale tint for home paths and start squares on the board. */
    static Color tint(PlayerColor c) {
        return switch (c) { case GREEN -> new Color(0xD6EEE3); case YELLOW -> new Color(0xF8EBC6); case BLUE -> new Color(0xD7E3F8); case RED -> new Color(0xF6D9D5); };
    }
    /** Dark variant for symbols drawn on a tint. */
    static Color deep(PlayerColor c) {
        return switch (c) { case GREEN -> new Color(0x157A52); case YELLOW -> new Color(0x9A6F08); case BLUE -> new Color(0x2459B5); case RED -> new Color(0xB5362B); };
    }
    /** Readable text colour on top of {@link #piece}. */
    static Color onPiece(PlayerColor c) { return c == PlayerColor.YELLOW ? new Color(0x1D2433) : Color.WHITE; }

    // ---- type ----------------------------------------------------------------------------

    static JLabel label(String text, float size, Fonts.Weight weight, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(Fonts.forText(text, weight, size));
        label.setForeground(color);
        return label;
    }
    /** Compatibility helper: earlier screens asked for (size, bold). */
    static JLabel label(String text, int size, boolean bold) {
        return label(text, size, bold ? Fonts.Weight.SEMIBOLD : Fonts.Weight.REGULAR, TEXT);
    }
    /** Small spaced capitals used for section names. */
    static JLabel overline(String text) {
        JLabel l = label(text.toUpperCase(java.util.Locale.ROOT), 12f, Fonts.Weight.SEMIBOLD, MUTED);
        return l;
    }
    /**
     * Text with a font chosen per script: Noto Sans Arabic for Arabic letters and Arabic-Indic digits,
     * Rubik for everything else (English, Hebrew, digits, punctuation). Spaces and punctuation
     * between two Arabic words stay in the Arabic font so words keep their natural spacing.
     * Characters neither bundled font can draw use the system font. The paragraph is always laid
     * out left to right, like the rest of the English interface, so a message that starts with a
     * Hebrew or Arabic name keeps its order.
     */
    static java.text.AttributedString mixedScript(String text, Fonts.Weight weight, float size) {
        java.text.AttributedString out = new java.text.AttributedString(text == null ? "" : text);
        if (text == null || text.isEmpty()) return out;
        Font latin = Fonts.ui(weight, size), arabic = Fonts.arabic(weight, size);
        Font system = new Font(Font.DIALOG, weight == Fonts.Weight.SEMIBOLD || weight == Fonts.Weight.BOLD ? Font.BOLD : Font.PLAIN, 1).deriveFont(size);
        int n = text.length();
        Character.UnicodeScript[] script = new Character.UnicodeScript[n];
        for (int i = 0; i < n; i++) script[i] = Character.UnicodeScript.of(text.charAt(i));
        for (int i = 0; i < n; ) {
            int start = i;
            Font font = fontFor(text, script, i, latin, arabic, system);
            do { i++; } while (i < n && fontFor(text, script, i, latin, arabic, system) == font);
            out.addAttribute(java.awt.font.TextAttribute.FONT, font, start, i);
        }
        out.addAttribute(java.awt.font.TextAttribute.RUN_DIRECTION, java.awt.font.TextAttribute.RUN_DIRECTION_LTR);
        return out;
    }

    private static Font fontFor(String text, Character.UnicodeScript[] script, int i, Font latin, Font arabic, Font system) {
        char c = text.charAt(i);
        if (Character.getType(c) == Character.FORMAT) return latin;          // invisible direction marks
        if (script[i] == Character.UnicodeScript.ARABIC) return arabic;
        boolean neutral = script[i] == Character.UnicodeScript.COMMON || script[i] == Character.UnicodeScript.INHERITED;
        if (neutral && Character.isWhitespace(c)) {
            Character.UnicodeScript before = neighbour(script, i, -1), after = neighbour(script, i, +1);
            if (before == Character.UnicodeScript.ARABIC && after == Character.UnicodeScript.ARABIC) return arabic;
        }
        if (latin.canDisplay(c)) return latin;
        if (arabic.canDisplay(c)) return arabic;
        return system;
    }

    private static Character.UnicodeScript neighbour(Character.UnicodeScript[] script, int i, int step) {
        for (int j = i + step; j >= 0 && j < script.length; j += step)
            if (script[j] != Character.UnicodeScript.COMMON && script[j] != Character.UnicodeScript.INHERITED) return script[j];
        return null;
    }

    /**
     * A read-only, wrapping message area that draws each script in its bundled font, on one
     * shared baseline and line height (taken from Rubik), so Hebrew, Arabic, English and numbers
     * can share a line. It is still a JTextArea: getText(), accessibility and layout are unchanged.
     */
    static final class MessageArea extends JTextArea {
        private static final long serialVersionUID = 1L;
        private final Fonts.Weight weight;
        private final float size;
        MessageArea(int rows, int columns, Fonts.Weight weight, float size) {
            super(rows, columns);
            this.weight = weight; this.size = size;
            setFont(Fonts.ui(weight, size));
            setEditable(false); setFocusable(false); setLineWrap(true); setWrapStyleWord(true); setOpaque(false);
        }
        /** The text split into display lines for the given width, each with its fonts applied. */
        java.util.List<java.awt.font.TextLayout> layoutLines(java.awt.font.FontRenderContext frc, float width) {
            java.util.List<java.awt.font.TextLayout> lines = new java.util.ArrayList<>();
            String text = getText();
            if (text == null || text.isEmpty() || width <= 0) return lines;
            for (String paragraph : text.split("\n", -1)) {
                if (paragraph.isEmpty()) { lines.add(null); continue; }
                java.awt.font.LineBreakMeasurer measurer = new java.awt.font.LineBreakMeasurer(mixedScript(paragraph, weight, size).getIterator(), frc);
                while (measurer.getPosition() < paragraph.length()) lines.add(measurer.nextLayout(width));
            }
            return lines;
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
                Insets in = getInsets();
                float width = getWidth() - in.left - in.right;
                FontMetrics fm = g.getFontMetrics(getFont());
                float lineHeight = fm.getHeight(), baseline = in.top + fm.getAscent();
                g.setColor(getForeground());
                for (java.awt.font.TextLayout line : layoutLines(g.getFontRenderContext(), width)) {
                    if (line != null) line.draw(g, in.left, baseline);
                    baseline += lineHeight;
                }
            } finally { g.dispose(); }
        }
    }

    /** Sets a label's text and picks the font that can draw it (Rubik, or Noto Sans Arabic for Arabic). */
    static void setText(JLabel label, String text, Fonts.Weight weight, float size) {
        label.setText(text);
        label.setFont(Fonts.forText(text, weight, size));
    }

    // ---- buttons -------------------------------------------------------------------------

    enum Kind { PRIMARY, SECONDARY, GHOST }

    static JButton button(String name, String text, Kind kind) {
        JButton b = new JButton(text);
        b.setName(name);
        b.getAccessibleContext().setAccessibleName(text);
        b.setUI(new RoundButtonUI(kind));
        b.setFont(Fonts.ui(kind == Kind.PRIMARY ? Fonts.Weight.SEMIBOLD : Fonts.Weight.MEDIUM, 15f));
        b.setBorder(new EmptyBorder(0, 18, 0, 18));
        b.setContentAreaFilled(false); b.setBorderPainted(false); b.setFocusPainted(false); b.setOpaque(false);
        b.setRolloverEnabled(true);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setPreferredSize(new Dimension(Math.max(44, b.getPreferredSize().width), 44));
        return b;
    }
    /** Compatibility helper: a secondary button. */
    static JButton button(String name, String text) { return button(name, text, Kind.SECONDARY); }

    /** Paints rounded buttons with hover, pressed, disabled and keyboard-focus states. */
    static final class RoundButtonUI extends BasicButtonUI {
        private final Kind kind;
        RoundButtonUI(Kind kind) { this.kind = kind; }

        @Override public void paint(Graphics graphics, JComponent c) {
            AbstractButton b = (AbstractButton) c;
            ButtonModel m = b.getModel();
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = c.getWidth(), h = c.getHeight();
            Color fill, border = null, fg;
            boolean enabled = b.isEnabled(), down = m.isPressed() && m.isArmed(), over = m.isRollover();
            Object selected = b.getClientProperty("rhino.selected");
            switch (kind) {
                case PRIMARY -> {
                    fill = !enabled ? RAISED : down ? BRASS_LOW : over ? new Color(0xF7DF9E) : BRASS_TOP;
                    fg = enabled ? ON_BRASS : FAINT;
                }
                case SECONDARY -> {
                    fill = !enabled ? PANEL : down ? new Color(0x245640) : over ? RAISED : PANEL;
                    border = enabled ? LINE : LINE_SOFT;
                    fg = enabled ? TEXT : DISABLED;
                }
                default -> {
                    fill = !enabled ? null : down ? RAISED : over ? new Color(255, 255, 255, 16) : null;
                    border = enabled ? OUTLINE : LINE_SOFT;
                    fg = enabled ? TEXT : DISABLED;
                }
            }
            if (Boolean.TRUE.equals(selected) && enabled) { fill = RAISED; border = BRASS_LIGHT; }
            RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, RADIUS_CONTROL * 2, RADIUS_CONTROL * 2);
            if (kind == Kind.PRIMARY && enabled) {   // brass: lit from the top
                g.setPaint(new GradientPaint(0, 0, fill, 0, h, down ? new Color(0xA8842F) : BRASS_LOW));
                g.fill(shape);
                fill = null;
            }
            if (fill != null) { g.setColor(fill); g.fill(shape); }
            if (border != null) {
                g.setColor(border);
                g.setStroke(new BasicStroke(Boolean.TRUE.equals(selected) && enabled ? 2f : 1f));
                g.draw(shape);
            }
            if (b.isFocusOwner()) {
                g.setColor(FOCUS); g.setStroke(new BasicStroke(2f));
                g.draw(new RoundRectangle2D.Float(1.5f, 1.5f, w - 3f, h - 3f, RADIUS_CONTROL * 2, RADIUS_CONTROL * 2));
            }
            g.dispose();
            b.setForeground(fg);
            super.paint(graphics, c);
        }

        @Override protected void paintText(Graphics g, AbstractButton b, Rectangle r, String text) {
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(b.getForeground());
            g2.setFont(b.getFont());
            FontMetrics fm = g2.getFontMetrics();
            int mnemonic = b.getDisplayedMnemonicIndex();
            javax.swing.plaf.basic.BasicGraphicsUtils.drawStringUnderlineCharAt(b, g2, text, mnemonic, r.x, r.y + fm.getAscent());
        }
    }

    // ---- surfaces ------------------------------------------------------------------------

    /** A panel with a rounded fill, optional outline, and inner padding. */
    static final class Card extends JPanel {
        private static final long serialVersionUID = 1L;
        private Color fill, outline;
        Card(LayoutManager layout, Color fill, Color outline, int padV, int padH) {
            super(layout);
            this.fill = fill; this.outline = outline;
            setOpaque(false);
            setBorder(new EmptyBorder(padV, padH, padV, padH));
        }
        void setOutline(Color outline) { this.outline = outline; repaint(); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            RoundRectangle2D shape = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1f, getHeight() - 1f, RADIUS_PANEL * 2, RADIUS_PANEL * 2);
            if (fill != null) { g.setColor(fill); g.fill(shape); }
            if (outline != null) { g.setColor(outline); g.setStroke(new BasicStroke(outline == ERROR_LINE ? 1.5f : 1f)); g.draw(shape); }
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    static Card card(LayoutManager layout) { return new Card(layout, PANEL, null, 16, 18); }

    /** A transparent vertical box whose children align left. */
    static JPanel column() {
        JPanel panel = new JPanel() {
            private static final long serialVersionUID = 1L;
            @Override protected void addImpl(Component child, Object constraints, int index) {
                if (child instanceof JComponent component) component.setAlignmentX(Component.LEFT_ALIGNMENT);
                super.addImpl(child, constraints, index);
            }
        };
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        return panel;
    }

    // ---- fields --------------------------------------------------------------------------

    /** Rounded field border; red when invalid, blue when focused. */
    static final class FieldBorder extends AbstractBorder {
        private static final long serialVersionUID = 1L;
        boolean invalid;
        @Override public void paintBorder(Component c, Graphics graphics, int x, int y, int w, int h) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color color = invalid ? ERROR_LINE : c.isFocusOwner() ? FOCUS : c.isEnabled() ? LINE : LINE_SOFT;
            g.setColor(color);
            g.setStroke(new BasicStroke(invalid || c.isFocusOwner() ? 1.5f : 1f));
            g.draw(new RoundRectangle2D.Float(x + 0.75f, y + 0.75f, w - 1.5f, h - 1.5f, RADIUS_CONTROL * 2, RADIUS_CONTROL * 2));
            g.dispose();
        }
        @Override public Insets getBorderInsets(Component c) { return new Insets(8, 12, 8, 12); }
        @Override public Insets getBorderInsets(Component c, Insets i) { i.set(8, 12, 8, 12); return i; }
    }

    static JTextField textField(String name, String value) {
        JTextField field = new JTextField(value) {
            private static final long serialVersionUID = 1L;
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(isEnabled() ? TABLE : PANEL);
                g.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), RADIUS_CONTROL * 2, RADIUS_CONTROL * 2));
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        field.setName(name);
        field.setOpaque(false);
        field.setBorder(new FieldBorder());
        field.setForeground(TEXT); field.setCaretColor(TEXT);
        field.setDisabledTextColor(DISABLED);
        field.setSelectionColor(new Color(0x2F6FDB)); field.setSelectedTextColor(Color.WHITE);
        field.setFont(Fonts.forText(value, Fonts.Weight.MEDIUM, 16f));
        field.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusGained(java.awt.event.FocusEvent e) { field.repaint(); }
            @Override public void focusLost(java.awt.event.FocusEvent e) { field.repaint(); }
        });
        return field;
    }

    /** Dark styling for a combo box, keeping its normal keyboard behaviour. */
    static void style(JComboBox<?> combo) {
        combo.setUI(new BasicComboBoxUI() {
            @Override protected JButton createArrowButton() {
                JButton arrow = new JButton() {
                    private static final long serialVersionUID = 1L;
                    @Override protected void paintComponent(Graphics graphics) {
                        Graphics2D g = (Graphics2D) graphics.create();
                        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g.setColor(isEnabled() ? MUTED : DISABLED);
                        int cx = getWidth() / 2, cy = getHeight() / 2;
                        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        g.drawPolyline(new int[]{cx - 4, cx, cx + 4}, new int[]{cy - 2, cy + 2, cy - 2}, 3);
                        g.dispose();
                    }
                };
                arrow.setBorder(new EmptyBorder(0, 0, 0, 0)); arrow.setContentAreaFilled(false); arrow.setFocusable(false);
                return arrow;
            }
            @Override public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) { }
        });
        combo.setOpaque(false);
        combo.setBackground(TABLE); combo.setForeground(TEXT);
        combo.setBorder(new FieldBorder());
        combo.setFont(Fonts.ui(Fonts.Weight.MEDIUM, 15f));
        combo.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                setFont(Fonts.ui(Fonts.Weight.MEDIUM, 15f));
                setBorder(new EmptyBorder(4, 6, 4, 6));
                setBackground(selected ? RAISED : PANEL);
                setForeground(TEXT);
                if (index == -1) setOpaque(false);
                return this;
            }
        });
    }
}
