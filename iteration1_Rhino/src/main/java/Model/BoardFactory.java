package Model;
import java.util.random.RandomGenerator;
public abstract class BoardFactory {
    public abstract Board createBoard(RandomGenerator random);
    public static BoardFactory forDifficulty(Difficulty difficulty) {
        return switch (difficulty) { case EASY -> new EasyBoardFactory(); case MEDIUM -> new MediumBoardFactory(); case HARD -> new HardBoardFactory(); };
    }
}
