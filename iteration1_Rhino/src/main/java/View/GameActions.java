package View;

import Model.Difficulty;
import Model.PlayerSpec;
import java.util.List;

public interface GameActions {

    void newGame();

    void mainMenu();

    void startGame(List<PlayerSpec> players, Difficulty difficulty);

    void roll();

    void selectPiece(int playerId, int pieceId);

    void refreshClock();

    void answerQuestion(String questionId, int answerIndex);

    /** Opens the list of finished games. */
    default void history() { }

    // Question management (admin only). The controller checks the admin session on every call.
    /** Asks for the admin password (or to choose one on first use), then opens question management. */
    default void questionManagement() { }
    /** First use: chooses the admin password. The arrays are wiped. */
    default void adminSetUp(char[] password, char[] repeated) { }
    default void adminLogin(char[] password) { }
    default void adminLogout() { }
    /** The admin is typing or clicking: keeps the session open. */
    default void adminActivity() { }
    /** Called regularly while question management is open: ends a session that has been idle too long. */
    default void adminCheck() { }
    /** Saves a new question ({@code id} null) or changes an existing one. */
    default void saveQuestion(String id, Model.Difficulty level, String prompt, java.util.List<String> answers, int correctIndex) { }
    default void deleteQuestion(String id) { }
    /** Replaces a damaged question file with the questions that ship with the game. */
    default void restoreQuestions() { }

    /** Whether sound effects play. */
    default boolean soundOn() { return false; }
    /** Turns sound effects on or off. */
    default void setSoundOn(boolean on) { }
}