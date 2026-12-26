package Model;

public enum Difficulty {
    EASY("Easy"), MEDIUM("Medium"), HARD("Hard");
    private final String label;
    Difficulty(String label) { this.label = label; }
    @Override public String toString() { return label; }

    /**
     * Seconds the player has to answer a question at this level; 0 means no time limit.
     * Medium gives a minute, Hard half a minute. Running out of time counts as a wrong answer.
     */
    public int questionSeconds() {
        return switch (this) { case EASY -> 0; case MEDIUM -> 60; case HARD -> 30; };
    }
}
