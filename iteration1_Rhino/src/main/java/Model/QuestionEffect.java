package Model;
public final class QuestionEffect {
 private QuestionEffect(){}
 public static int steps(Difficulty difficulty,boolean correct){int magnitude=switch(difficulty){case EASY->1;case MEDIUM->2;case HARD->3;};return (difficulty==Difficulty.HARD?!correct:correct)?magnitude:-magnitude;}
}
