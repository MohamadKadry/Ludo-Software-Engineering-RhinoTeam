package View;

import Model.GameSnapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class GameStatePublisher {

    private final List<GameObserver> observers =
            new ArrayList<>();

    public void addObserver(GameObserver observer) {

        Objects.requireNonNull(observer);

        if (!observers.contains(observer)) {
            observers.add(observer);
        }
    }

    public void removeObserver(GameObserver observer) {

        observers.remove(observer);
    }

    public void notifyObservers(GameSnapshot snapshot) {

        for (GameObserver observer : List.copyOf(observers)) {

            observer.onGameStateChanged(snapshot);
        }
    }
}