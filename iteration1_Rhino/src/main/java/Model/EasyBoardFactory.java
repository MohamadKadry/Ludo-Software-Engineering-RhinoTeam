package Model;

import java.util.*;
import java.util.random.RandomGenerator;

public final class EasyBoardFactory extends BoardFactory {
    public EasyBoardFactory() { }
    @Override public Board createBoard(RandomGenerator random) { return create(random); }
    public static Board create(RandomGenerator random) { return create(random, new int[3], 0); }

    /** The Easy board with question and surprise squares added on free path squares (custom games). */
    static Board create(RandomGenerator random, int[] questions, int surprises) {
        Objects.requireNonNull(random);
        int[][] coordinates = {
            {0,6},{1,6},{2,6},{3,6},{4,6},{5,6},{6,5},{6,4},{6,3},{6,2},{6,1},{6,0},{7,0},
            {8,0},{8,1},{8,2},{8,3},{8,4},{8,5},{9,6},{10,6},{11,6},{12,6},{13,6},{14,6},{14,7},
            {14,8},{13,8},{12,8},{11,8},{10,8},{9,8},{8,9},{8,10},{8,11},{8,12},{8,13},{8,14},{7,14},
            {6,14},{6,13},{6,12},{6,11},{6,10},{6,9},{5,8},{4,8},{3,8},{2,8},{1,8},{0,8},{0,7}
        };
        List<Square> route = new ArrayList<>();
        for (int[] xy : coordinates) route.add(new Square(new Cell(xy[0], xy[1]), SquareType.REGULAR, null));
        for (PlayerColor color : PlayerColor.values()) {
            route.set(color.startIndex(), new Square(route.get(color.startIndex()).cell(), SquareType.START, color));
            route.set(color.arrowIndex(), new Square(route.get(color.arrowIndex()).cell(), SquareType.ARROW, color));
        }
        List<Integer> eligible = new ArrayList<>();
        for (int i = 0; i < route.size(); i++) if (route.get(i).type() == SquareType.REGULAR) eligible.add(i);
        for (int i = 0; i < 4; i++) {
            int index = eligible.remove(random.nextInt(eligible.size()));
            route.set(index, new Square(route.get(index).cell(), SquareType.PROTECTED, null));
        }
        if (surprises > 0 || questions[0] + questions[1] + questions[2] > 0)
            SpecialSquarePlacer.place(route, 0, questions, surprises, random);
        Map<PlayerColor, List<Square>> home = new EnumMap<>(PlayerColor.class);
        for (PlayerColor color : PlayerColor.values()) {
            List<Square> cells = new ArrayList<>();
            for (int i = 1; i <= 6; i++) {
                Cell c = switch (color) {
                    case GREEN -> new Cell(i, 7); case YELLOW -> new Cell(7, i);
                    case BLUE -> new Cell(14 - i, 7); case RED -> new Cell(7, 14 - i);
                };
                cells.add(new Square(c, SquareType.HOME, color));
            }
            home.put(color, cells);
        }
        return new Board(route, home);
    }
}
