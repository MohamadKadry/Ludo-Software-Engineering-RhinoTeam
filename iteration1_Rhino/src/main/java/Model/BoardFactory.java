package Model;
import java.util.random.RandomGenerator;
public abstract class BoardFactory {
    public abstract Board createBoard(RandomGenerator random);
    /**
     * The board for a game's rules. The levels' own rules give exactly the boards above; custom rules
     * build the chosen board with their own number of question and surprise squares.
     */
    public static Board create(GameSettings settings, RandomGenerator random) {
        if (settings.matchesLevel()) return forDifficulty(settings.board()).createBoard(random);
        int[] questions = {settings.easyQuestions(), settings.mediumQuestions(), settings.hardQuestions()};
        return switch (settings.board()) {
            case EASY -> EasyBoardFactory.create(random, questions, settings.surprises());
            case MEDIUM -> AdvancedBoardBuilder.build(1, random, questions, settings.surprises());
            case HARD -> AdvancedBoardBuilder.build(2, random, questions, settings.surprises());
        };
    }
    public static BoardFactory forDifficulty(Difficulty difficulty) {
        return switch (difficulty) { case EASY -> new EasyBoardFactory(); case MEDIUM -> new MediumBoardFactory(); case HARD -> new HardBoardFactory(); };
    }
}
