package Model;

import java.util.*;

/** Immutable topology shared by the movement rules and the view. */
public final class Board {
    private final List<Square> route;
    private final Map<PlayerColor, List<Square>> homePaths;
    Board(List<Square> route, Map<PlayerColor, List<Square>> homePaths) {
        this.route = List.copyOf(route);
        EnumMap<PlayerColor, List<Square>> copy = new EnumMap<>(PlayerColor.class);
        homePaths.forEach((color, path) -> copy.put(color, List.copyOf(path)));
        this.homePaths = Collections.unmodifiableMap(copy);
    }
    public List<Square> route() { return route; }
    public List<Square> homePath(PlayerColor color) { return homePaths.get(Objects.requireNonNull(color)); }
    public int finishProgress(PlayerColor color) { return route.size() + homePath(color).size() - 1; }
    public Square pieceSquare(PlayerColor color, int progress) {
        if (progress < route.size()) return atProgress(color, progress);
        return homePath(color).get(progress - route.size());
    }
    public Square atProgress(PlayerColor color, int progress) {
        if (progress < 0 || progress >= route.size()) throw new IllegalArgumentException("Not on the shared route.");
        return route.get((color.startIndex() + progress) % route.size());
    }
}
