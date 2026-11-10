package Model;

public enum Difficulty {
    EASY("Easy"), MEDIUM("Medium - available in Iteration 2"), HARD("Hard - available in Iteration 2");
    private final String label;
    Difficulty(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
