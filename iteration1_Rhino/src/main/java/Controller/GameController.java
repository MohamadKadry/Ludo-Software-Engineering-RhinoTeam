package Controller;

import Model.*;
import View.*;
import java.util.*;
import java.util.function.IntFunction;
import java.util.function.Supplier;

public final class GameController implements GameActions {
    private final MainWindow window;
    private final Supplier<Die> dice;
    private final IntFunction<Die> boostDice;
    private TurnManager turns;
    public GameController() { this(RandomDie::new); }
    public GameController(Supplier<Die> dice) { this(dice, RandomDie::new); }
    /** {@code dice} makes the step die; {@code boostDice} makes a fair Boost/UltraBoost die with the given faces. */
    public GameController(Supplier<Die> dice, IntFunction<Die> boostDice) {
        this.dice = Objects.requireNonNull(dice); this.boostDice = Objects.requireNonNull(boostDice);
        window = new MainWindow(this);
    }
    public MainWindow window() { return window; }
    public void show() { window.setVisible(true); }
@Override
public void newGame() {

    if (turns != null
            && !turns.snapshot().finished()
            && !window.confirmNewGame()) {
        return;
    }

    turns = null;
    window.showSetup();
}
    @Override public void mainMenu() { window.showHome(); }
    @Override public void startGame(List<PlayerSpec> players, Difficulty difficulty) {
        try {
            GameState state = GameFactory.create(players, difficulty, new Random());
            DiceStrategy strategy = DiceStrategy.forDifficulty(difficulty, dice.get(), boostDice);
            DiceStrategy bonus = new UltraBoostDiceStrategy(dice.get(), boostDice.apply(DiceKind.ULTRABOOST.boostFaces()));
            turns = new TurnManager(state, strategy, bonus, dice.get(), new SurpriseDeck(new Random()), new MovementService(), new GameClock());
            window.showGame(turns.snapshot());
            
        } catch (IllegalArgumentException error) { window.showSetupError(error.getMessage()); }
    }
    @Override public void roll() { if (turns != null) { turns.roll(); window.display(turns.snapshot()); } }
    @Override public void selectPiece(int playerId, int pieceId) {
        if (turns != null) { turns.selectPiece(playerId, pieceId); window.display(turns.snapshot()); }
    }
    @Override public void refreshClock() { if (turns != null) window.updateClock(turns.snapshot().elapsedSeconds()); }
@Override
public void answerQuestion(String questionId, int answerIndex) {

    if (answerIndex < 0 || answerIndex >= 4) {
        return;
    }

    System.out.println(
        "Question ID: " + questionId
        + " | Selected answer: " + answerIndex
    );

    // TODO: Connect to question movement logic.
}
}
