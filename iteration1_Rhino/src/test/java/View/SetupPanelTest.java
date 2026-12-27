package View;

import Model.Difficulty;
import Model.PlayerColor;
import Model.PlayerSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/**
 * T103 – unit tests for the game setup screen (SetupPanel), by Worod.
 * The panel is used the way a player uses it: buttons are clicked and fields are typed by their names.
 * No window is opened, so the tests also run without a screen.
 */
class SetupPanelTest {

    /** A fake controller that only records what the setup screen asked for. */
    static final class RecordingActions implements GameActions {
        final List<String> calls = new ArrayList<>();
        List<PlayerSpec> players;
        Difficulty difficulty;
        @Override public void newGame() { calls.add("newGame"); }
        @Override public void mainMenu() { calls.add("mainMenu"); }
        @Override public void startGame(List<PlayerSpec> players, Difficulty difficulty) {
            calls.add("startGame"); this.players = players; this.difficulty = difficulty;
        }
        @Override public void roll() { }
        @Override public void selectPiece(int playerId, int pieceId) { }
        @Override public void refreshClock() { }
        @Override public void answerQuestion(String questionId, int answerIndex) { }
    }

    RecordingActions actions;
    SetupPanel panel;

    @BeforeEach void openTheSetupScreen() throws Exception {
        actions = new RecordingActions();
        SwingUtilities.invokeAndWait(() -> panel = new SetupPanel(actions));
    }

    @Test void timerCanBeDisabledWithoutChoosingCustom() throws Exception {
        edt(() -> {
            var timer = button("presetQuestionTimer");
            assertFalse(timer.isVisible());
            button("difficultyMedium").doClick();
            assertTrue(timer.isVisible());
            assertTrue(timer.isSelected());
            timer.doClick();
            button("difficultyHard").doClick();
            assertFalse(timer.isSelected());
            assertFalse(panel.customChosen());
            button("difficultyEasy").doClick();
            assertFalse(timer.isVisible());
        });
    }

    // ---------------------------------------------------------------- helpers

    /** Runs a step on the Swing thread and waits until the screen has finished reacting to it. */
    static void edt(Runnable step) throws Exception {
        SwingUtilities.invokeAndWait(step);
        SwingUtilities.invokeAndWait(() -> { });   // let invokeLater work (e.g. after typing) finish
    }

    static Component find(Container root, String name) {
        for (Component c : root.getComponents()) {
            if (name.equals(c.getName())) return c;
            if (c instanceof Container k) { Component r = find(k, name); if (r != null) return r; }
        }
        return null;
    }

    AbstractButton button(String name) { return (AbstractButton) find(panel, name); }
    JTextField nameField(int seat) { return (JTextField) find(panel, "playerName" + seat); }
    JLabel footerError() { return (JLabel) find(panel, "setupError"); }

    /** The small error line under seat i (not named, so it is read from the panel's list). */
    @SuppressWarnings("unchecked")
    JLabel seatError(int i) throws Exception {
        var f = SetupPanel.class.getDeclaredField("seatErrors");
        f.setAccessible(true);
        return ((List<JLabel>) f.get(panel)).get(i);
    }

    List<PlayerSpec> specs() throws Exception {
        List<List<PlayerSpec>> out = new ArrayList<>();
        SwingUtilities.invokeAndWait(() -> out.add(panel.specifications()));
        return out.get(0);
    }

    // ---------------------------------------------------------------- tests

    /** TU-W1 */
    @Test void startsWithTwoPlayersInGreenAndYellow() throws Exception {
        List<PlayerSpec> s = specs();
        assertEquals(2, s.size());
        assertEquals(PlayerColor.GREEN, s.get(0).color());
        assertEquals(PlayerColor.YELLOW, s.get(1).color());
    }

    /** TU-W2 */
    @Test void choosingFourPlayersGivesFourDifferentColours() throws Exception {
        edt(() -> button("playerCount4").doClick());
        List<PlayerSpec> s = specs();
        assertEquals(4, s.size());
        assertEquals(4, s.stream().map(PlayerSpec::color).distinct().count());
    }

    /** TU-W3 */
    @Test void onlyTheActiveSeatsCanBeTypedIn() throws Exception {
        edt(() -> button("playerCount3").doClick());
        assertTrue(nameField(0).isEnabled());
        assertTrue(nameField(2).isEnabled());
        assertFalse(nameField(3).isEnabled());
    }

    /** TU-W4 */
    @Test void typedNamesAreReturnedInSeatOrder() throws Exception {
        edt(() -> { nameField(0).setText("Worod"); nameField(1).setText("Shadi"); });
        List<PlayerSpec> s = specs();
        assertEquals("Worod", s.get(0).name());
        assertEquals("Shadi", s.get(1).name());
    }

    /** TU-W5 */
    @Test void pickingAFreeColourChangesThatPlayersColour() throws Exception {
        edt(() -> button("playerColor1_BLUE").doClick());
        assertEquals(PlayerColor.BLUE, specs().get(1).color());
    }

    /** TU-W6 – black-box side of WB-W2 (isFree): a colour another player holds is not free, so the two players swap. */
    @Test void pickingAColourHeldByAnotherPlayerSwapsTheirColours() throws Exception {
        edt(() -> button("playerColor1_GREEN").doClick());   // Player 1 has Green, Player 2 has Yellow
        List<PlayerSpec> s = specs();
        assertEquals(PlayerColor.GREEN, s.get(1).color(), "Player 2 gets Green");
        assertEquals(PlayerColor.YELLOW, s.get(0).color(), "Player 1 gets Player 2's Yellow");
    }

    /** TU-W15 – with 4 players every colour is taken; two players can still swap. */
    @Test void withFourPlayersTwoPlayersCanSwapColours() throws Exception {
        edt(() -> button("playerCount4").doClick());
        PlayerColor p2 = specs().get(1).color(), p3 = specs().get(2).color();
        edt(() -> button("playerColor1_" + p3.name()).doClick());
        List<PlayerSpec> s = specs();
        assertEquals(p3, s.get(1).color(), "Player 2 gets Player 3's colour");
        assertEquals(p2, s.get(2).color(), "Player 3 gets Player 2's old colour");
        assertEquals(4, s.stream().map(PlayerSpec::color).distinct().count(), "still four different colours");
    }

    /** TU-W7 */
    @Test void aColourBecomesFreeAgainWhenItsOwnerChangesColour() throws Exception {
        edt(() -> button("playerColor0_RED").doClick());          // Player 1 leaves Green
        assertTrue(button("playerColor1_GREEN").isEnabled());
        edt(() -> button("playerColor1_GREEN").doClick());
        assertEquals(PlayerColor.GREEN, specs().get(1).color());
    }

    /** TU-W8 */
    @Test void startSendsThePlayersAndTheChosenDifficulty() throws Exception {
        edt(() -> {
            nameField(0).setText("Worod"); nameField(1).setText("Ayat");
            button("difficultyHard").doClick();
            button("startGame").doClick();
        });
        assertEquals(List.of("startGame"), actions.calls);
        assertEquals(Difficulty.HARD, actions.difficulty);
        assertEquals(List.of("Worod", "Ayat"), actions.players.stream().map(PlayerSpec::name).toList());
    }

    /** TU-W9 – WB-W1 path 1→2→4→5→6→7→8→9: the message names a real player. */
    @Test void anErrorAboutPlayer2IsShownOnPlayer2sSeat() throws Exception {
        String message = "Player 2 needs a name. Spaces alone are not a name.";
        edt(() -> panel.showError(message));
        assertEquals(message, footerError().getText());
        assertTrue(seatError(1).isVisible());
        assertEquals(message, seatError(1).getText());
        assertFalse(seatError(0).isVisible());
    }

    /** TU-W10 – WB-W1 edge (5,9) False: no "Player N" in the message, so no seat is marked. */
    @Test void anErrorWithoutAPlayerMarksNoSeat() throws Exception {
        edt(() -> panel.showError("Choose a difficulty."));
        assertEquals("Choose a difficulty.", footerError().getText());
        for (int i = 0; i < 4; i++) assertFalse(seatError(i).isVisible(), "seat " + i);
    }

    /** TU-W11 – WB-W1 edge (7,9) False: "Player 9" is not a seat, so nothing is marked and nothing breaks. */
    @Test void anErrorAboutAPlayerThatDoesNotExistMarksNoSeat() throws Exception {
        assertDoesNotThrow(() -> edt(() -> panel.showError("Player 9 is not at the table.")));
        for (int i = 0; i < 4; i++) assertFalse(seatError(i).isVisible(), "seat " + i);
    }

    /** TU-W12 */
    @Test void clearErrorRemovesTheMessageAndTheSeatMark() throws Exception {
        edt(() -> panel.showError("Player 1 needs a name. Spaces alone are not a name."));
        edt(panel::clearError);
        assertEquals(" ", footerError().getText());
        assertFalse(seatError(0).isVisible());
    }

    /** TU-W14 – T82 finding 5: adding a player must not take the colour of a player who already chose. */
    @Test void addingAPlayerKeepsTheColoursAlreadyChosen() throws Exception {
        edt(() -> button("playerColor1_BLUE").doClick());   // Player 2 picks Blue (Player 3's default)
        edt(() -> button("playerCount3").doClick());
        List<PlayerSpec> s = specs();
        assertEquals(PlayerColor.BLUE, s.get(1).color(), "Player 2 keeps Blue");
        assertEquals(3, s.stream().map(PlayerSpec::color).distinct().count(), "three different colours");
    }

    /** TU-W16 – the footer says which colours changed, so a swapped player is not surprised. */
    @Test void aColourChangeIsAnnouncedInTheFooter() throws Exception {
        edt(() -> button("playerColor1_BLUE").doClick());
        assertEquals("Player 2 is now Blue.", footerError().getText());
        edt(() -> button("playerColor0_BLUE").doClick());   // Player 1 takes Blue from Player 2
        assertEquals("Colours swapped: Player 1 is now Blue, Player 2 is now Green.", footerError().getText());
    }

    /** TU-W13 */
    @Test void mainMenuButtonGoesBackWithoutStartingAGame() throws Exception {
        edt(() -> button("setupBack").doClick());
        assertEquals(List.of("mainMenu"), actions.calls);
    }
}
