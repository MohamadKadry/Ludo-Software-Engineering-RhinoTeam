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
    private final HistoryStore history;
    private TurnManager turns;
    private Difficulty level;
    private java.time.LocalDateTime startedAt;
    private boolean recorded;
    private String historyProblem;
    /** The real game: random dice, history kept in data/history.csv next to the JAR. */
    public GameController() { this(RandomDie::new, RandomDie::new, HistoryStore.atDefaultLocation()); }
    /** For tests: the given step die, random Boost dice, history in memory only. */
    public GameController(Supplier<Die> dice) { this(dice, RandomDie::new); }
    /** {@code dice} makes the step die; {@code boostDice} makes a fair Boost/UltraBoost die with the given faces. History in memory only. */
    public GameController(Supplier<Die> dice, IntFunction<Die> boostDice) { this(dice, boostDice, HistoryStore.inMemory()); }
    public GameController(Supplier<Die> dice, IntFunction<Die> boostDice, HistoryStore history) {
        this.dice = Objects.requireNonNull(dice); this.boostDice = Objects.requireNonNull(boostDice);
        this.history = Objects.requireNonNull(history);
        window = new MainWindow(this);
    }
    public MainWindow window() { return window; }
    /** The current game's state, or null before a game starts (for tests). */
    GameSnapshot snapshot() { return turns == null ? null : turns.snapshot(); }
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
            level = difficulty; startedAt = java.time.LocalDateTime.now().withNano(0); recorded = false;
            window.showGame(turns.snapshot());
            
        } catch (IllegalArgumentException error) { window.showSetupError(error.getMessage()); }
    }
    @Override public void roll() { if (turns != null) { turns.roll(); afterMove(); } }
    @Override public void selectPiece(int playerId, int pieceId) {
        if (turns != null) { turns.selectPiece(playerId, pieceId); afterMove(); }
    }
    /** Shows the new state; when the game has just ended, saves it to the history first (once). */
    private void afterMove() {
        GameSnapshot snapshot = turns.snapshot();
        if (snapshot.finished() && !recorded) {
            recorded = true;
            try { history.save(GameRecord.of(snapshot, level, startedAt)); historyProblem = null; }
            catch (RuntimeException e) { historyProblem = e.getMessage(); }
        }
        window.display(snapshot);
    }
    /** The finished games, newest first. */
    @Override public void history() {
        List<GameRecord> games;
        String problem = historyProblem;
        try {
            games = new ArrayList<>(history.load());
            if (history.skippedLines() > 0)
                problem = history.skippedLines() + (history.skippedLines() == 1 ? " line" : " lines") + " in the history file could not be read and were skipped.";
        } catch (RuntimeException e) { games = new ArrayList<>(); problem = e.getMessage(); }
        Collections.reverse(games);
        window.showHistory(games, history.location().map(Object::toString).orElse(null), problem);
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
