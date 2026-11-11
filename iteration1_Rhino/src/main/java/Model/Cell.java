package Model;

public record Cell(int column, int row) {
    public Cell {
        if (column < 0 || column > 14 || row < 0 || row > 14)
            throw new IllegalArgumentException("Board coordinates must be between 0 and 14.");
    }
}
