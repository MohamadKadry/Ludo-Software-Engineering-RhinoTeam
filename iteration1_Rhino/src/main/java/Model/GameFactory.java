package Model;

import java.util.*;
import java.util.random.RandomGenerator;

public final class GameFactory {
    private GameFactory() { }
    public static GameState create(List<PlayerSpec> specs, Difficulty difficulty, RandomGenerator random) {
        if (difficulty == null) throw new IllegalArgumentException("Choose a difficulty.");
        return create(specs, GameSettings.of(difficulty), random);
    }

    /** A game with the given rules (a level's own rules, or custom ones). */
    public static GameState create(List<PlayerSpec> specs, GameSettings settings, RandomGenerator random) {
        if (settings == null) throw new IllegalArgumentException("Choose a difficulty.");
        if (specs == null || specs.size() < 2 || specs.size() > 4)
            throw new IllegalArgumentException("Choose between 2 and 4 players.");
        boolean versusComputer = specs.stream().filter(Objects::nonNull).anyMatch(PlayerSpec::computer);
        if (versusComputer && (!settings.equals(GameSettings.of(Difficulty.EASY))
                || specs.get(0) == null || specs.get(0).computer()
                || specs.stream().filter(Objects::nonNull).filter(s -> !s.computer()).count() != 1))
            throw new IllegalArgumentException("Computer opponents are available only on Easy with one human player.");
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
            Player player = new Player(i, name, spec.color(), spec.computer());
            player.restoreShield(spec.shield());
            players.add(player);
        }
        return new GameState(players, BoardFactory.create(settings, random));
    }
}
