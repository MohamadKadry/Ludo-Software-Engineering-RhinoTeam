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
}