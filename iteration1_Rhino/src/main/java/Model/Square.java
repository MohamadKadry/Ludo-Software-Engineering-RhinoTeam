package Model;

public record Square(Cell cell, SquareType type, PlayerColor color, Difficulty questionDifficulty) {
    public Square(Cell cell, SquareType type, PlayerColor color) { this(cell,type,color,null); }
    public boolean isProtected() { return type == SquareType.PROTECTED || type == SquareType.START || type == SquareType.HOME || type == SquareType.SURPRISE; }
    public Square {
        if ((type == SquareType.QUESTION) != (questionDifficulty != null)) throw new IllegalArgumentException("Question difficulty mismatch");
        if (cell == null || type == null) throw new IllegalArgumentException("Square data is required.");
        if ((type == SquareType.START || type == SquareType.ARROW || type == SquareType.HOME) && color == null)
            throw new IllegalArgumentException("This square type requires a color.");
    }
}
