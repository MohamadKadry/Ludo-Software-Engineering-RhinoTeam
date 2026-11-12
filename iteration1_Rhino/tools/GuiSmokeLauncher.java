package Controller;

import Model.*;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.util.List;

/** Test-only launcher: fixed rolls allow repeatable manual UI checks. Not included in the JAR. */
public final class GuiSmokeLauncher {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
            catch (Exception ignored) { /* Swing's default theme is available as a fallback. */ }
            GameController controller = new GameController(() -> new Die() {
                private int next;
                private final int[] sequence = {6, 3, 6, 2, 6, 4};
                @Override public int roll() { return sequence[next++ % sequence.length]; }
            });
            controller.show();
            controller.startGame(List.of(new PlayerSpec("Mohamad", PlayerColor.GREEN),
                new PlayerSpec("Worod", PlayerColor.YELLOW), new PlayerSpec("Ayat", PlayerColor.BLUE),
                new PlayerSpec("Shadi", PlayerColor.RED)), Difficulty.EASY);
        });
    }
}
