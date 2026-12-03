package Model;

/**
 * What happens on a surprise square (Ludo V2, page 3). The chances add up to 100%.
 */
public enum SurpriseOutcome {
    /** 10%: the piece is forced straight to the last square (the finish). */
    TO_FINISH(10, "goes straight to the finish"),
    /** 10%: the player picks an opponent, rolls the standard die and moves one of that opponent's pieces back half the roll, rounded up. */
    OPPONENT_BACK(10, "sends an opponent's piece back"),
    /** 10%: the piece returns to its castle. */
    TO_CASTLE(10, "returns to its castle"),
    /** 30%: the piece goes back 3 squares. */
    BACK_THREE(30, "goes back 3 squares"),
    /** 30%: the player loses the next turn. */
    LOSE_NEXT_TURN(30, "loses the next turn"),
    /** 10%: an extra turn at once with the standard and UltraBoost dice, however many 6s were rolled before. */
    EXTRA_ULTRA_TURN(10, "gets an extra turn with the UltraBoost dice");

    private final int percent;
    private final String text;
    SurpriseOutcome(int percent, String text) { this.percent = percent; this.text = text; }
    /** Chance of this outcome, in percent. */
    public int percent() { return percent; }
    public String text() { return text; }
}
