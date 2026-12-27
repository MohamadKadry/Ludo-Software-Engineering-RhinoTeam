package View;

import Model.*;
import Model.QuestionStatisticsStore.Outcome;
import org.junit.jupiter.api.Test;
import javax.swing.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class QuestionStatisticsPanelTest {
    private static final Question EASY = new Question("1", Difficulty.EASY, "Easy question",
            List.of("A", "B", "C", "D"), 0);
    private static final Question HARD = new Question("2", Difficulty.HARD, "Hard question",
            List.of("A", "B", "C", "D"), 1);

    @Test void totalsAndAccuracyFollowSelectedDifficulty() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var store = QuestionStatisticsStore.inMemory();
            store.recordResult(EASY, Outcome.CORRECT);
            store.recordResult(EASY, Outcome.WRONG);
            store.recordResult(HARD, Outcome.TIMEOUT);
            var panel = new QuestionStatisticsPanel(new SetupPanelTest.RecordingActions());
            panel.show(store.rows(List.of(EASY, HARD)), null);
            JTable table = (JTable) SetupPanelTest.find(panel, "questionStatisticsTable");
            JLabel accuracy = (JLabel) SetupPanelTest.find(panel, "questionStatsAccuracy");
            assertEquals(2, table.getRowCount());
            assertEquals("33%", accuracy.getText());
            assertEquals("1", ((JLabel) SetupPanelTest.find(panel, "questionStatsTimeouts")).getText());
            ((JComboBox<?>) SetupPanelTest.find(panel, "questionStatsDifficulty")).setSelectedIndex(1);
            assertEquals(1, table.getRowCount());
            assertEquals(50, table.getValueAt(0, 7));
            assertEquals("50%", accuracy.getText());
            ((JComboBox<?>) SetupPanelTest.find(panel, "questionStatsDifficulty")).setSelectedIndex(2);
            assertEquals(0, table.getRowCount());
            assertEquals("—", accuracy.getText());
        });
    }

    @Test void unavailableStatisticsAreNotDisplayedAsZero() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var panel = new QuestionStatisticsPanel(new SetupPanelTest.RecordingActions());
            panel.show(List.of(), "Database unavailable");
            assertEquals("—", ((JLabel) SetupPanelTest.find(panel, "questionStatsShown")).getText());
            assertEquals("Database unavailable", ((JLabel) SetupPanelTest.find(panel, "questionStatsProblem")).getText());
        });
    }
}
