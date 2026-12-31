package View;

import Model.*;
import javax.swing.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ComputerSetupTest {
    @Test void shieldsAreOptionalForHumansAndComputers() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var panel = new SetupPanel(new SetupPanelTest.RecordingActions());
            ((JTextField) SetupPanelTest.find(panel, "playerName0")).setText("Alex");
            var toggle = (JCheckBox) SetupPanelTest.find(panel, "captureShields");
            ((JCheckBox) SetupPanelTest.find(panel, "versusComputer")).doClick();
            for (boolean enabled : new boolean[]{false, true, false}) {
                assertEquals(enabled, toggle.isSelected());
                var state = GameFactory.create(panel.specifications(), Difficulty.EASY, new java.util.Random(1));
                assertTrue(state.players().stream().allMatch(p -> p.shieldAvailable() == enabled));
                toggle.doClick();
            }
        });
    }
    @Test void computerModeIsRestrictedToEasyAndRestoresHumanNames() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var actions = new SetupPanelTest.RecordingActions();
            var panel = new SetupPanel(actions);
            JCheckBox mode = (JCheckBox) SetupPanelTest.find(panel, "versusComputer");
            JTextField second = (JTextField) SetupPanelTest.find(panel, "playerName1");
            second.setText("Friend");
            assertTrue(mode.isVisible());
            mode.doClick();
            assertEquals("Computer 1", second.getText());
            assertFalse(second.isEditable());
            assertFalse(panel.specifications().get(0).computer());
            assertTrue(panel.specifications().get(1).computer());
            ((AbstractButton) SetupPanelTest.find(panel, "playerCount4")).doClick();
            assertEquals(3, panel.specifications().stream().filter(PlayerSpec::computer).count());
            ((AbstractButton) SetupPanelTest.find(panel, "difficultyMedium")).doClick();
            assertFalse(mode.isVisible());
            assertFalse(mode.isSelected());
            assertEquals("Friend", second.getText());
            assertTrue(second.isEditable());
            assertTrue(panel.specifications().stream().noneMatch(PlayerSpec::computer));
            ((AbstractButton) SetupPanelTest.find(panel, "difficultyEasy")).doClick();
            assertTrue(mode.isVisible());
            assertFalse(mode.isSelected());
        });
    }

    @Test void customRulesDisableComputerMode() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var panel = new SetupPanel(new SetupPanelTest.RecordingActions());
            JCheckBox mode = (JCheckBox) SetupPanelTest.find(panel, "versusComputer");
            mode.doClick();
            panel.useCustom(GameSettings.customDefault());
            assertFalse(mode.isVisible());
            assertTrue(panel.specifications().stream().noneMatch(PlayerSpec::computer));
        });
    }
}
