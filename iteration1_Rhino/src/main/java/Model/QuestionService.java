package Model;
import java.util.*;import java.util.random.RandomGenerator;
public final class QuestionService {
 private final QuestionBank bank;private final RandomGenerator random;
 public QuestionService(QuestionBank bank,RandomGenerator random){this.bank=Objects.requireNonNull(bank);this.random=Objects.requireNonNull(random);}
 public Question select(Difficulty difficulty){Objects.requireNonNull(difficulty);var eligible=bank.questions().stream().filter(q->q.difficulty()==difficulty).toList();return eligible.get(random.nextInt(eligible.size()));}
 public Question select(Square square){if(square.type()!=SquareType.QUESTION)throw new IllegalArgumentException("Not a question square");return select(square.questionDifficulty());}
 public int answerEffect(Question question,int answer){return QuestionEffect.steps(question.difficulty(),question.isCorrect(answer));}
}
