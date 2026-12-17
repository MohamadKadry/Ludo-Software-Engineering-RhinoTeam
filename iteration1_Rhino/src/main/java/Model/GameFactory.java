package Model;

import java.util.*;
import java.util.random.RandomGenerator;

public final class GameFactory {
    private GameFactory() { }
    public static GameState create(List<PlayerSpec> specs, Difficulty difficulty, RandomGenerator random) {
        if (difficulty == null) throw new IllegalArgumentException("Choose a difficulty.");
        if (specs == null || specs.size() < 2 || specs.size() > 4)
            throw new IllegalArgumentException("Choose between 2 and 4 players.");
        EnumSet<PlayerColor> colors = EnumSet.noneOf(PlayerColor.class);
        List<Player> players = new ArrayList<>();
        for (int i = 0; i < specs.size(); i++) {
            PlayerSpec spec = specs.get(i);
            if (spec == null || spec.name() == null || spec.name().isBlank())
                throw new IllegalArgumentException("Player " + (i + 1) + " needs a name. Spaces alone are not a name.");
                        String name = spec.name().strip();
            for (Player other : players)
                if (other.name().equalsIgnoreCase(name))
                    throw new IllegalArgumentException("Player " + (i + 1) + " has the same name as Player " + (other.id() + 1) + ". Each player needs a different name.");
            if (spec.color() == null) throw new IllegalArgumentException("Choose a color for Player " + (i + 1) + ".");
            if (!colors.add(spec.color())) throw new IllegalArgumentException("Each player needs a different color. " + spec.color().label() + " is already selected.");
            players.add(new Player(i, spec.name().strip(), spec.color()));
        }
        return new GameState(players, BoardFactory.forDifficulty(difficulty).createBoard(random));
    }
}
