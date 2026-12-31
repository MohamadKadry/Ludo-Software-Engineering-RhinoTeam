package View;

import Model.Difficulty;
import Model.PlayerSpec;
import java.util.List;

public interface GameActions {

    void newGame();

    void mainMenu();

    void startGame(List<PlayerSpec> players, Difficulty difficulty);
    /** Starts a game with custom rules (board, question and surprise squares, timer, dice). */
    default void startGame(List<PlayerSpec> players, Model.GameSettings settings) { startGame(players, settings.board()); }

    void roll();

    void selectPiece(int playerId, int pieceId);

    void refreshClock();

    void answerQuestion(String questionId, int answerIndex);
    default void questionShown(Model.Question question) { }
    default void questionExpired(String id, int wrongIndex) { answerQuestion(id, wrongIndex); }
    default void reviewAnswers() { }
    default List<Model.TurnManager.Event> timeline() { return List.of(); }

    /** Opens the list of finished games. */
    default void history() { }
    /** True when a saved game can be continued. */
    default boolean hasSavedGame() { return false; }
    /** A short description of the saved game (players, level, time), or null. */
    default String savedGameSummary() { return null; }
    /** Continues the saved game. */
    default void continueGame() { }
    /** Leaves the game (after asking) and goes back to the main menu. */
    default void exitGame() { mainMenu(); }
    /** Opens the "How to play" tutorial. */
    default void howToPlay() { }

    // Question management (admin only). The controller checks the admin session on every call.
    /** Asks for the admin password (or to choose one on first use), then opens question management. */
    default void questionManagement() { }
    default void questionStatistics() { }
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
    /** True while the game is paused. */
    default boolean paused() { return false; }
    /** Pauses or resumes the game: the clock and the question timer stop, and no move can be made. */
    default void setPaused(boolean on) { }
}
