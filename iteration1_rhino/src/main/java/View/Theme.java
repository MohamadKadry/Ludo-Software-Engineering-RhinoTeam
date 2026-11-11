package View;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

final class Theme {
    static final Color INK = new Color(31, 39, 61), MUTED = new Color(87, 98, 120);
    static final Color BACKGROUND = new Color(244, 246, 251), PURPLE = new Color(91, 64, 209);
    private Theme() { }
    static JLabel label(String text, int size, boolean bold) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Segoe UI", bold ? Font.BOLD : Font.PLAIN, size)); label.setForeground(INK);
        return label;
    }
    static JButton button(String name, String text) {
        JButton button = new JButton(text); button.setName(name);
        button.setFont(new Font("Segoe UI", Font.BOLD, 14));
        button.setMargin(new Insets(9, 14, 9, 14)); button.setFocusPainted(true);
        button.getAccessibleContext().setAccessibleName(text);
        return button;
    }
    static JPanel column() {
        JPanel panel = new JPanel() {
            @Override protected void addImpl(Component child, Object constraints, int index) {
                if (child instanceof JComponent component) {
                    component.setAlignmentX(Component.LEFT_ALIGNMENT);
                }
                super.addImpl(child, constraints, index);
            }
        };
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(Color.WHITE); panel.setBorder(new EmptyBorder(18, 18, 18, 18)); return panel;
    }
}
