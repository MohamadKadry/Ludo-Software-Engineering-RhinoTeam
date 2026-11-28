package Model;
import java.util.random.RandomGenerator;
public final class MediumBoardFactory extends BoardFactory {
 @Override public Board createBoard(RandomGenerator random) { return AdvancedBoardBuilder.build(1,random); }
}
