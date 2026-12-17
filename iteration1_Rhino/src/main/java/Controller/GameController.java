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
    /** Observer pattern (Worod): every new game state is published once; the window listens and redraws. */
    private final GameStatePublisher publisher = new GameStatePublisher();
    private final AdminAuth auth;
    private final java.nio.file.Path questionFile;   // null: questions kept in memory (tests)
    private final java.nio.file.Path adminLog;
    private QuestionRepository catalog;
    private AdminSession session;
    private QuestionRepository questions;   // the protection proxy in front of the catalog
    private TurnManager turns;
    private Difficulty level;
    private java.time.LocalDateTime startedAt;
    private boolean recorded;
    /** Sound effects; silent until the real game turns them on (tests stay quiet). */
    private Sounds sounds = Sounds.silent();
    private String historyProblem;
    /** The real game: random dice, history kept in data/history.csv next to the JAR. */
    public GameController() {
        this(RandomDie::new, RandomDie::new, HistoryStore.atDefaultLocation(), AdminAuth.atDefaultLocation(),
            DataFolder.file("questions.db"), DataFolder.file("admin-log.csv"));
        sounds = Sounds.system();
    }
    /** For tests: the given step die, random Boost dice, history in memory only. */
    public GameController(Supplier<Die> dice) { this(dice, RandomDie::new); }
    /** {@code dice} makes the step die; {@code boostDice} makes a fair Boost/UltraBoost die with the given faces. History in memory only. */
    public GameController(Supplier<Die> dice, IntFunction<Die> boostDice) { this(dice, boostDice, HistoryStore.inMemory()); }
    public GameController(Supplier<Die> dice, IntFunction<Die> boostDice, HistoryStore history) {
        this(dice, boostDice, history, AdminAuth.inMemory(java.time.Clock.systemUTC()), null, null);
    }
    /**
     * Everything injected: dice, history, admin password store, the encrypted question file (null: in memory)
     * and the admin log (null: none). The question file is opened the first time it is needed.
     */
    public GameController(Supplier<Die> dice, IntFunction<Die> boostDice, HistoryStore history, AdminAuth auth,
            java.nio.file.Path questionFile, java.nio.file.Path adminLog) {
        this.dice = Objects.requireNonNull(dice); this.boostDice = Objects.requireNonNull(boostDice);
        this.history = Objects.requireNonNull(history);
        this.auth = Objects.requireNonNull(auth); this.questionFile = questionFile; this.adminLog = adminLog;
        window = new MainWindow(this);
        publisher.addObserver(window::display);
        publisher.addObserver(new GameSounds(effect -> sounds.play(effect)));
    }
    public MainWindow window() { return window; }
    /** The current game's state, or null before a game starts (for tests). */
    GameSnapshot snapshot() { return turns == null ? null : turns.snapshot(); }
    /** Lets other parts listen to game changes too (for example tests or a future statistics panel). */
    public void addObserver(GameObserver observer) { publisher.addObserver(observer); }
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
    @Override public boolean soundOn() { return !sounds.muted(); }
    @Override public void setSoundOn(boolean on) { sounds.setMuted(!on); }
    @Override public void startGame(List<PlayerSpec> players, Difficulty difficulty) {
        try {
            GameState state = GameFactory.create(players, difficulty, new Random());
            DiceStrategy strategy = DiceStrategy.forDifficulty(difficulty, dice.get(), boostDice);
            DiceStrategy bonus = new UltraBoostDiceStrategy(dice.get(), boostDice.apply(DiceKind.ULTRABOOST.boostFaces()));
            turns = new TurnManager(state, strategy, bonus, dice.get(), new SurpriseDeck(new Random()),
                new QuestionService(questionBank(), new Random()), new MovementService(), new GameClock());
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
        publisher.notifyObservers(snapshot);
        if (snapshot.phase() == TurnPhase.AWAITING_ANSWER && snapshot.question() != null) {
            Question asked = snapshot.question();
            // the question opens once the piece has walked onto the question square
            window.afterBoardMoves(() -> {
                if (turns != null && turns.snapshot().phase() == TurnPhase.AWAITING_ANSWER && asked.equals(turns.snapshot().question()))
                    window.showQuestion(asked, this);
            });
        }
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
    /** The player answered the open question: apply its effect once and show the result in the question window. */
    @Override public void answerQuestion(String questionId, int answerIndex) {
        if (turns == null) return;
        Question asked = turns.snapshot().question();
        MoveResult result = turns.answer(questionId, answerIndex);
        if (!result.accepted() || asked == null) return;
        GameSnapshot.AnswerOutcome outcome = turns.snapshot().lastAnswer();
        window.questionAnswered(outcome.correct(), asked.correctIndex(), answerIndex, result.message());
        afterMove();
    }

    // ------------------------------------------------------------------ question management (admin)

    private boolean adminIn() { return session != null && session.isActive(); }

    @Override public void questionManagement() {
        if (adminIn()) { openAdmin(null); return; }
        boolean ready;
        try { ready = auth.isSetUp(); }
        catch (RuntimeException e) { window.choose("Question management", "Cannot open", MainWindow.text(e.getMessage()), new String[]{"OK"}, 0); return; }
        window.showAdminLogin(!ready);
    }

    @Override public void adminSetUp(char[] password, char[] repeated) {
        try { session = auth.setUp(password, repeated); window.closeAdminLogin(); openAdmin("Admin password saved. You are logged in."); }
        catch (IllegalArgumentException | AdminAccessException e) { window.adminLoginError(e.getMessage()); }
    }

    @Override public void adminLogin(char[] password) {
        try { session = auth.login(password); window.closeAdminLogin(); openAdmin(null); }
        catch (AdminAccessException e) { window.adminLoginError(e.getMessage()); }
    }

    @Override public void adminLogout() {
        if (session != null) session.logout();
        session = null;
        window.showHome();
    }

    @Override public void adminActivity() { if (session != null) session.touch(); }

    @Override public void adminCheck() {
        if (session != null && !session.isActive()) {
            session = null;
            window.showHome();
            window.choose("Logged out", "You were logged out",
                MainWindow.text("Question management closes after " + AdminSession.IDLE_LIMIT.toMinutes()
                    + " minutes without activity, so players cannot see the answers."), new String[]{"OK"}, 0);
        }
    }

    @Override public void saveQuestion(String id, Difficulty level, String prompt, List<String> answers, int correctIndex) {
        if (!guard()) return;
        try {
            Question saved = id == null ? questions.add(level, prompt, answers, correctIndex)
                : questions.update(id, level, prompt, answers, correctIndex);
            openAdmin((id == null ? "Question #" + saved.id() + " added." : "Question #" + saved.id() + " saved."), saved.id());
        } catch (AdminAccessException e) { adminCheckDenied(e); }
        catch (RuntimeException e) { window.adminMessage(e.getMessage(), true); }
    }

    @Override public void deleteQuestion(String id) {
        if (!guard()) return;
        try { questions.delete(id); openAdmin("Question #" + id + " deleted."); }
        catch (AdminAccessException e) { adminCheckDenied(e); }
        catch (RuntimeException e) { window.adminMessage(e.getMessage(), true); }
    }

@Override
public void restoreQuestions() {
    if (!adminIn()) {
        questionManagement();
        return;
    }

    try {
        if (questionFile == null) {
            catalog = QuestionCatalog.inMemory(
                    QuestionCatalog.builtIn());

        } else if (questionFile.toString().endsWith(".db")) {
            catalog = SqliteQuestionRepository.restoreBuiltIn(questionFile);

        } else {
            catalog = QuestionCatalog.restoreBuiltIn(questionFile);
        }

        questions = null;

        openAdmin("The built-in questions were restored.");

    } catch (RuntimeException e) {
        window.adminMessage(e.getMessage(), true);
    }
}

    /** Opens the bank behind the proxy the first time it is needed. Shows a problem instead of failing. */
    private boolean guard() {
        if (!adminIn()) { session = null; questionManagement(); return false; }
        if (questions == null) {
            try { if (catalog == null) catalog = openCatalog(); }
            catch (QuestionDataException | java.io.UncheckedIOException e) {
                window.showAdmin(List.of(), null, e.getMessage(), true, true);
                return false;
            }
            questions = new SecuredQuestionRepository(catalog, () -> session, adminLog);
        }
        return true;
    }

   private QuestionRepository openCatalog() {
    if (questionFile == null) {
        return QuestionCatalog.inMemory(
                QuestionCatalog.builtIn());
    }

    if (questionFile.toString().endsWith(".db")) {
        return SqliteQuestionRepository.at(questionFile);
    }

    return QuestionCatalog.at(questionFile);
}

    private void openAdmin(String message) { openAdmin(message, null); }
    private void openAdmin(String message, String select) {
        if (!guard()) return;
        try {
            List<Question> all = questions.findAll();
            String where = questionFile == null
        ? null
        : questionFile.toAbsolutePath().toString();
            window.showAdmin(all, where, message, false, false);
            if (select != null) window.selectQuestion(select);
        } catch (AdminAccessException e) { adminCheckDenied(e); }
        catch (QuestionDataException | java.io.UncheckedIOException e) {
    window.showAdmin(List.of(), null, e.getMessage(), true, true);
}
    
    
    }

    private void adminCheckDenied(AdminAccessException e) {
        session = null;
        window.showHome();
        window.choose("Question management", "Please log in again", MainWindow.text(e.getMessage()), new String[]{"OK"}, 0);
    }

    /** The question bank the game should draw questions from (the admin's edited bank when it can be read). */
QuestionBank questionBank() {
    try {
        if (catalog == null) {
            catalog = openCatalog();
        }

        return new QuestionBank(catalog.findAll());

    } catch (RuntimeException e) {
        return new QuestionBank(QuestionCatalog.builtIn());
    }
}
}
