package Model;

public record Square(Cell cell, SquareType type, PlayerColor color) {
    public Square {
        if (cell == null || type == null) throw new IllegalArgumentException("Square data is required.");
        if ((type == SquareType.START || type == SquareType.ARROW || type == SquareType.HOME) && color == null)
            throw new IllegalArgumentException("This square type requires a color.");
    }
}
