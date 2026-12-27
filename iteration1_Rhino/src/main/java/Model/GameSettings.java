package Model;

import java.util.Objects;

/**
 * The rules of one game: which board, how many question squares of each level, how many surprise squares,
 * the time limit for a question and which dice are rolled.
 * The three levels are fixed presets ({@link #of(Difficulty)}); a custom game lets the players choose each part.
 *
 * @param board            the board size: Easy (52 squares), Medium (116) or Hard (188)
 * @param easyQuestions    easy question squares on the board, 0-3
 * @param mediumQuestions  medium question squares, 0-3
 * @param hardQuestions    hard question squares, 0-3
 * @param surprises        surprise squares, 0-3
 * @param questionSeconds  time to answer a question: 0 for no limit, or 30-60 seconds
 * @param dice             the dice: Standard, + Boost, + UltraBoost, or + both
 * @param custom           true when the players chose the rules themselves
 */
public record GameSettings(Difficulty board, int easyQuestions, int mediumQuestions, int hardQuestions,
        int surprises, int questionSeconds, DiceKind dice, boolean custom) {

    public static final int MAX_PER_LEVEL = 3, MAX_SURPRISES = 3, MIN_SECONDS = 30, MAX_SECONDS = 60;

    public GameSettings {
        Objects.requireNonNull(board, "Choose a board.");
        Objects.requireNonNull(dice, "Choose the dice.");
        check(easyQuestions, MAX_PER_LEVEL, "Easy questions");
        check(mediumQuestions, MAX_PER_LEVEL, "Medium questions");
        check(hardQuestions, MAX_PER_LEVEL, "Hard questions");
        check(surprises, MAX_SURPRISES, "Surprise squares");
        if (questionSeconds != 0 && (questionSeconds < MIN_SECONDS || questionSeconds > MAX_SECONDS))
            throw new IllegalArgumentException("The question timer is off or " + MIN_SECONDS + "-" + MAX_SECONDS + " seconds.");
    }
    private static void check(int value, int max, String what) {
        if (value < 0 || value > max) throw new IllegalArgumentException(what + " must be 0-" + max + ".");
    }

    /** The fixed rules of a level: Easy has no questions or surprises; Medium 2 of each with 60 s; Hard 3 of each with 30 s. */
    public static GameSettings of(Difficulty level) {
        return switch (Objects.requireNonNull(level, "Choose a difficulty.")) {
            case EASY -> new GameSettings(level, 0, 0, 0, 0, 0, DiceKind.STANDARD, false);
            case MEDIUM -> new GameSettings(level, 2, 2, 2, 2, 60, DiceKind.BOOST, false);
            case HARD -> new GameSettings(level, 3, 3, 3, 3, 30, DiceKind.ULTRABOOST, false);
        };
    }

    /** Rules chosen by the players. */
    public static GameSettings custom(Difficulty board, int easy, int medium, int hard, int surprises, int seconds, DiceKind dice) {
        return new GameSettings(board, easy, medium, hard, surprises, seconds, dice, true);
    }

    /** A starting point for a custom game: the Medium board with one question of each level, one surprise and 45 s. */
    public static GameSettings customDefault() { return custom(Difficulty.MEDIUM, 1, 1, 1, 1, 45, DiceKind.BOOST); }

    /** Keep the preset board and dice when players turn off the optional countdown. */
    public static GameSettings preset(Difficulty level, boolean timed) {
        GameSettings s = of(level);
        if (timed || s.questionSeconds == 0) return s;
        return new GameSettings(level, s.easyQuestions, s.mediumQuestions, s.hardQuestions,
                s.surprises, 0, s.dice, false);
    }

    /** Question squares of one level. */
    public int questions(Difficulty level) {
        return switch (level) { case EASY -> easyQuestions; case MEDIUM -> mediumQuestions; case HARD -> hardQuestions; };
    }
    public int totalQuestions() { return easyQuestions + mediumQuestions + hardQuestions; }

    /** Squares on the shared route of the chosen board. */
    public int squares() { return switch (board) { case EASY -> 52; case MEDIUM -> 116; case HARD -> 188; }; }

    /** True when these are exactly the rules of the board's own level (then the board is built as before). */
    boolean matchesLevel() {
        GameSettings level = of(board);
        return easyQuestions == level.easyQuestions && mediumQuestions == level.mediumQuestions
            && hardQuestions == level.hardQuestions && surprises == level.surprises;
    }

    /** "Custom" for a custom game, otherwise the level ("Easy", "Medium", "Hard"). */
    public String label() { return custom ? "Custom" : board.toString(); }

    /** One line about the rules, e.g. "Medium board · 3 questions · 1 surprise · 45 s timer · Boost die". */
    public String summary() {
        int q = totalQuestions();
        return board + " board  ·  " + (q == 0 ? "no questions" : q + (q == 1 ? " question" : " questions"))
            + "  ·  " + (surprises == 0 ? "no surprises" : surprises + (surprises == 1 ? " surprise" : " surprises"))
            + "  ·  " + (questionSeconds == 0 ? "no timer" : questionSeconds + " s timer")
            + "  ·  " + (dice == DiceKind.STANDARD ? "standard die" : dice + (dice == DiceKind.BOOST_ULTRA ? " dice" : " die"));
    }
}
