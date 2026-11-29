package View;

import Model.GameSnapshot;

@FunctionalInterface
public interface GameObserver {

    void onGameStateChanged(GameSnapshot snapshot);

}