package Controller;

import Model.*;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.*;
import java.time.Clock;
import java.util.List;
import static Controller.ControllerUiTest.edt;
import static Controller.ControllerUiTest.find;
import static org.junit.jupiter.api.Assertions.*;

/** Question management end to end: create the password, log in, add, edit and delete, log out. */
@Tag("gui")
class AdminUiTest {
    /** Size of the built-in bank, so the test keeps working when questions are added to it. */
    static final int N = QuestionCatalog.builtIn().size();
    static final String NEXT = String.valueOf(N + 1);
    private GameController controller;
    private AdminAuth auth;

    @BeforeEach void open() throws Exception {
        auth = AdminAuth.inMemory(Clock.systemUTC());
        edt(() -> { controller = new GameController(() -> new RandomDie(), RandomDie::new, HistoryStore.inMemory(), auth, null, null);
            controller.show(); return null; });
    }
    @AfterEach void close() throws Exception {
        edt(() -> { for (Window w : Window.getWindows()) if (w instanceof JDialog d) d.dispose(); controller.window().dispose(); return null; });
    }
    Component main(String name) { return find(controller.window(), name); }

    /** Opens the login dialog (it is modal, so from a later event) and returns it once it shows. */
    JDialog openLogin() throws Exception {
        SwingUtilities.invokeLater(() -> ((JButton) main("questionManagement")).doClick());
        for (int i = 0; i < 100; i++) {
            JDialog d = edt(() -> { for (Window w : Window.getWindows()) if (w instanceof JDialog x && x.isShowing() && "adminLoginDialog".equals(x.getName())) return x; return null; });
            if (d != null) return d;
            Thread.sleep(50);
        }
        fail("the login dialog did not open");
        return null;
    }
    static Component in(JDialog d, String name) { return find(d.getContentPane(), name); }

    @Test void firstUseCreatesThePasswordThenTheAdminManagesQuestions() throws Exception {
        JDialog setup = openLogin();
        edt(() -> {
            assertNotNull(in(setup, "adminPasswordRepeat"), "first use asks to repeat the new password");
            ((JPasswordField) in(setup, "adminPassword")).setText("short");
            ((JPasswordField) in(setup, "adminPasswordRepeat")).setText("short");
            ((JButton) in(setup, "adminLogin")).doClick();
            assertTrue(((JLabel) in(setup, "adminLoginError")).getText().contains("at least 8"));
            assertTrue(setup.isShowing());
            ((JPasswordField) in(setup, "adminPassword")).setText("rhino2026");
            ((JPasswordField) in(setup, "adminPasswordRepeat")).setText("rhino2026");
            ((JButton) in(setup, "adminLogin")).doClick();
            return null;
        });
        edt(() -> {
            assertFalse(setup.isShowing());
            assertTrue(main("adminPanel").isShowing());
            JTable table = (JTable) main("questionTable");
            assertEquals(N, table.getRowCount());

            // add
            ((JButton) main("adminNew")).doClick();
            ((AbstractButton) main("editLevelHard")).doClick();
            ((JTextArea) main("editPrompt")).setText("Which pattern controls access to another object?");
            String[] a = {"Proxy", "Adapter", "Facade", "Bridge"};
            for (int i = 0; i < 4; i++) ((JTextField) main("editAnswer" + i)).setText(a[i]);
            ((JRadioButton) main("editCorrect0")).doClick();
            ((JButton) main("adminSave")).doClick();
            assertTrue(((JLabel) main("adminStatus")).getText().contains("#" + NEXT + " added"));
            assertEquals(N + 1, table.getRowCount());

            // a bad edit is refused with a clear message, nothing saved
            ((JTextField) main("editAnswer3")).setText("proxy");
            ((JButton) main("adminSave")).doClick();
            assertTrue(((JLabel) main("adminStatus")).getText().contains("same as another answer"));

            // filter and search
            ((AbstractButton) main("adminFilterHard")).doClick();
            assertEquals(QuestionCatalog.builtIn().stream().filter(q -> q.difficulty() == Difficulty.HARD).count() + 1, table.getRowCount());
            ((JTextField) main("adminSearch")).setText("controls access");
            assertEquals(1, table.getRowCount());
            assertEquals("Proxy", table.getValueAt(0, 3));
            ((JTextField) main("adminSearch")).setText("");
            ((AbstractButton) main("adminFilterAll")).doClick();
            return null;
        });

        // delete asks first (modal): answer "Delete"
        Timer confirm = new Timer(50, e -> { for (Window w : Window.getWindows()) if (w instanceof JDialog d && d.isShowing() && d.getName() != null && d.getName().startsWith("dialog_Delete")) ((JButton) find(d.getContentPane(), "dialogOption1")).doClick(); });
        confirm.start();
        edt(() -> { controller.window().selectQuestion(NEXT); ((JButton) main("adminDelete")).doClick(); return null; });
        confirm.stop();
        edt(() -> {
            assertTrue(((JLabel) main("adminStatus")).getText().contains("#" + NEXT + " deleted"));
            assertEquals(N, ((JTable) main("questionTable")).getRowCount());
            return null;
        });

        // log out asks first (modal): answer "Log out"
        Timer logout = new Timer(50, e -> { for (Window w : Window.getWindows()) if (w instanceof JDialog d && d.isShowing() && d.getName() != null && d.getName().startsWith("dialog_Confirm")) ((JButton) find(d.getContentPane(), "dialogOption1")).doClick(); });
        logout.start();
        edt(() -> { ((JButton) main("adminLogout")).doClick(); return null; });
        logout.stop();
        edt(() -> { assertTrue(main("newGame").isShowing()); return null; });

        // after logout the panel is closed and the actions are refused until the next login
        JDialog login = openLogin();
        edt(() -> {
            assertNull(in(login, "adminPasswordRepeat"), "later visits only ask for the password");
            ((JPasswordField) in(login, "adminPassword")).setText("wrong-pass1");
            ((JButton) in(login, "adminLogin")).doClick();
            assertTrue(((JLabel) in(login, "adminLoginError")).getText().contains("Wrong password"));
            ((JButton) in(login, "adminCancel")).doClick();
            assertTrue(main("newGame").isShowing());
            return null;
        });
    }

    @Test void actionsWithoutLoginNeverReachTheBank() throws Exception {
        // straight calls to the controller (no screen) are refused and only open the login
        SwingUtilities.invokeLater(() -> controller.deleteQuestion("1"));
        JDialog d = null;
        for (int i = 0; i < 100 && d == null; i++) {
            d = edt(() -> { for (Window w : Window.getWindows()) if (w instanceof JDialog x && x.isShowing()) return x; return null; });
            Thread.sleep(50);
        }
        assertNotNull(d, "the login opens instead");
        JDialog dialog = d;
        edt(() -> { assertFalse(main("adminPanel").isShowing()); dialog.dispose(); return null; });
        // log in properly: question 1 is still in the bank
        JDialog setup = openLogin();
        edt(() -> {
            ((JPasswordField) in(setup, "adminPassword")).setText("rhino2026");
            ((JPasswordField) in(setup, "adminPasswordRepeat")).setText("rhino2026");
            ((JButton) in(setup, "adminLogin")).doClick();
            return null;
        });
        edt(() -> {
            JTable table = (JTable) main("questionTable");
            assertEquals(N, table.getRowCount());
            assertEquals("1", table.getValueAt(0, 0));
            return null;
        });
    }
}
