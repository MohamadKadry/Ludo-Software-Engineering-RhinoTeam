package Controller;

import javax.swing.*;

public final class Main {
    private Main() { }
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
            catch (Exception ignored) { /* Swing's default look and feel is also supported. */ }
            View.ThemeSwitch.loadSaved();   // light or dark mode, as the player left it
            new GameController().show();
        });
    }
}
