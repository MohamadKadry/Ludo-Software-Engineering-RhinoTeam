import java.awt.Window;
import java.nio.file.*;
import java.sql.*;
import java.util.Arrays;
import javax.swing.SwingUtilities;

/** Run in a separate JVM so a failed Swing launch cannot hang the suite. */
public class StartupProbe {
    public static void main(String[] args) {
        try {
            DriverManager.getDriver("jdbc:sqlite::memory:");
            Controller.Main.main(new String[0]);
            SwingUtilities.invokeAndWait(() -> {
                if (Arrays.stream(Window.getWindows()).noneMatch(w -> w instanceof View.MainWindow && w.isShowing()))
                    throw new AssertionError("Main window is not visible");
            });
            Path db = Model.DataFolder.file("questions.db");
            for (int attempt = 0; attempt < 100; attempt++) {
                Thread.sleep(150);
                if (!Files.exists(db)) continue;
                try (var c = DriverManager.getConnection("jdbc:sqlite:" + db.toUri() + "?mode=ro");
                     var s = c.createStatement();
                     var rows = s.executeQuery("SELECT COUNT(*) FROM questions")) {
                    if (rows.next() && rows.getInt(1) == 40) {
                        System.out.println("PASS: visible main window and 40 questions loaded on first launch");
                        System.exit(0);
                    }
                } catch (SQLException e) {
                    if (attempt == 99) throw e; // the initial transaction may still be open
                }
            }
            throw new AssertionError("First launch did not populate 40 questions");
        } catch (Throwable failure) {
            failure.printStackTrace();
            System.exit(1);
        }
    }
}
