package Model;
import java.util.random.RandomGenerator;
public final class HardBoardFactory extends BoardFactory {
 @Override public Board createBoard(RandomGenerator random) { return AdvancedBoardBuilder.build(2,random); }
}
