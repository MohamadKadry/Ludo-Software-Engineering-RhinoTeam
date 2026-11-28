package Model;

public enum SquareType {
    REGULAR, START, PROTECTED, ARROW, HOME;

    public boolean protectsFromCapture() {
        return this == START || this == PROTECTED || this == HOME;
    }
}
