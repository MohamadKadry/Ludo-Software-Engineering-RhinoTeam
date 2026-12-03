package Model;
public final class QuestionEffect {
 private QuestionEffect(){}
 /** Steps for an answer (V2, page 4): easy 1, medium 2, hard 3; positive = forward, negative = back. */
 public static int steps(Difficulty difficulty,boolean correct){int magnitude=switch(difficulty){case EASY->1;case MEDIUM->2;case HARD->3;};return correct?magnitude:-magnitude;}   // V2 table: correct = forward, wrong = back, for every level
}
