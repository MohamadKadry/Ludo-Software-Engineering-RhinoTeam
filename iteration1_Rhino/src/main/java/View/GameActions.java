package View;

import Model.Difficulty;
import Model.PlayerSpec;
import java.util.List;

/** UI events implemented by Controller; the view contains no game rules. */
public interface GameActions {
    void newGame();
    void mainMenu();
    void startGame(List<PlayerSpec> players, Difficulty difficulty);
    void roll();
    void selectPiece(int playerId, int pieceId);
    void refreshClock();
}
