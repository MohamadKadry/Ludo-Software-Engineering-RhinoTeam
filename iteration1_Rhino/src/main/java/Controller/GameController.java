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
    private final QuestionStatisticsStore statistics;
    private String statisticsProblem;
    private QuestionRepository catalog;
    /** The question database, opened in the background while the main menu is showing (see show()). */
    private java.util.concurrent.CompletableFuture<QuestionRepository> catalogLoading;
    private AdminSession session;
    private QuestionRepository questions;   // the protection proxy in front of the catalog
    private TurnManager turns;
    private final javax.swing.Timer computerTimer;
    private boolean shieldPrompts; // injected test controllers keep the old no-dialog policy
    private long computerGeneration;
    private final List<LearningReport.Attempt> attempts = new ArrayList<>();
    /** The current game's clock; the Pause button stops and starts it. */
    private GameClock clock;
    /** The game in progress is saved here after every turn step, so it can be continued after closing the game. */
    private SavedGameStore saves = SavedGameStore.inMemory();
    /** Seed of the current board, saved so a continued game gets the same special squares. */
    private long boardSeed;
    private GameSettings settings;   // the rules of the game in progress (a level or custom rules)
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
        shieldPrompts = true;
        saves = SavedGameStore.atDefaultLocation();
    }
    /** For tests: where the game in progress is saved. */
    void useSaves(SavedGameStore store) { saves = Objects.requireNonNull(store); }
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
        statistics = questionFile == null ? QuestionStatisticsStore.inMemory()
                : QuestionStatisticsStore.at(questionFile.resolveSibling("question-statistics.db"));
        window = new MainWindow(this);
        computerTimer = new javax.swing.Timer(500, e -> computerStep());
        computerTimer.setRepeats(false);
        publisher.addObserver(window::display);
        publisher.addObserver(new GameSounds(effect -> sounds.play(effect)));
    }
    public MainWindow window() { return window; }
    /** The current game's state, or null before a game starts (for tests). */
    GameSnapshot snapshot() { return turns == null ? null : turns.snapshot(); }
    /** Lets other parts listen to game changes too (for example tests or a future statistics panel). */
    public void addObserver(GameObserver observer) { publisher.addObserver(observer); }
    public void show() {
        window.showHome(); window.setVisible(true);
        // Opening the SQLite database the first time takes a moment (the driver loads its native library),
        // so it starts now in the background: Continue and Start then open the game right away.
        if (catalog == null && catalogLoading == null && questionFile != null)
            catalogLoading = java.util.concurrent.CompletableFuture.supplyAsync(() -> { QuestionRepository r = openCatalog(); r.findAll(); return r; });
    }
    /** The question database: the one opened in the background if it is ready (or waits for it), else opens it now. */
    private QuestionRepository catalog() {
        if (catalog == null && catalogLoading != null) {
            try { catalog = catalogLoading.join(); }
            catch (java.util.concurrent.CompletionException e) {
                if (e.getCause() instanceof RuntimeException failure) { catalogLoading = null; throw failure; }
            }
            finally { catalogLoading = null; }
        }
        if (catalog == null) catalog = openCatalog();
        return catalog;
    }
@Override
public void newGame() {
    if (shieldPending()) return;
    stopComputer();
    if (turns != null
            && !turns.snapshot().finished()
            && !window.confirmNewGame()) {
        scheduleComputer();
        return;
    }
    if (turns == null && saves.exists() && window.choose("New game", "Start over?",
            MainWindow.text("There is a saved game you can continue from the main menu. Starting a new game will replace it."),
            new String[]{"Keep the saved game", "New game"}, 0) != 1) {
        return;
    }

    turns = null;
    window.showSetup();
}
    @Override public void mainMenu() { if (!shieldPending()) { stopComputer(); window.showHome(); } }

    /**
     * The Exit button on the board: asks "Are you sure?" and, on Exit, goes back to the main menu.
     * The clock stops while the question is open. The game stays saved, so it can be continued later.
     */
    @Override public void exitGame() {
        if (shieldPending()) return;
        stopComputer();
        if (turns == null || turns.snapshot().finished()) { turns = null; window.showHome(); return; }
        boolean wasPaused = paused();
        if (!wasPaused) clock.pause();
        boolean pending = !turns.canSave();
        boolean saved = pending ? !saveFailed && saves.exists() : save();
        if (!window.confirmExit(pending, saved)) { if (!wasPaused) clock.resume(); refreshClock(); scheduleComputer(); return; }
        turns = null;
        window.showPaused(false);
        window.showHome();
    }
    @Override public void howToPlay() { window.showTutorial(); }
    @Override public boolean soundOn() { return !sounds.muted(); }
    @Override public void setSoundOn(boolean on) { sounds.setMuted(!on); }
    @Override public void startGame(List<PlayerSpec> players, Difficulty difficulty) {
        if (difficulty == null) { window.showSetupError("Choose a difficulty."); return; }
        startGame(players, GameSettings.of(difficulty));
    }
    /** Starts a game with the given rules: a level's own rules, or the players' custom rules. */
    @Override public void startGame(List<PlayerSpec> players, GameSettings rules) {
        if (shieldPending()) return;
        try {
            if (rules == null) throw new IllegalArgumentException("Choose a difficulty.");
            stopComputer();
            long seed = new Random().nextLong();
            GameState state = GameFactory.create(players, rules, new Random(seed));
            DiceStrategy strategy = DiceStrategy.forKind(rules.dice(), dice.get(), boostDice);
            DiceStrategy bonus = new UltraBoostDiceStrategy(dice.get(), boostDice.apply(DiceKind.ULTRABOOST.boostFaces()));
            clock = new GameClock();
            turns = new TurnManager(state, strategy, bonus, dice.get(), new SurpriseDeck(new Random()),
                new QuestionService(questionBank(), new Random()), new MovementService(this::chooseShield), clock);
            attempts.clear();
            settings = rules; startedAt = java.time.LocalDateTime.now().withNano(0); recorded = false;
            boardSeed = seed;
            window.showPaused(false);   // a new game never starts paused
            window.showGameLabel(rules.label());
            window.showGame(turns.snapshot());
            save();
            scheduleComputer();
            
        } catch (IllegalArgumentException error) { window.showSetupError(error.getMessage()); }
    }
    @Override public void roll() {
        if (turns != null && !shieldPending() && !paused() && !turns.computerTurn()) {
            rollHumanTurn(turns);
            afterMove();
        }
    }

    /** A non-six with exactly one unfinished piece on the board needs no manual selection. */
    static void rollHumanTurn(TurnManager turns) {
        if (!turns.roll().accepted()) return;
        GameSnapshot rolled = turns.snapshot();
        if (rolled.phase() != TurnPhase.AWAITING_SELECTION || rolled.lastRoll() == 6
                || rolled.availablePieces().size() != 1) return;
        GameSnapshot.PlayerView player = rolled.players().get(rolled.currentPlayer());
        int finish = rolled.board().finishProgress(player.color());
        List<GameSnapshot.PieceView> active = player.pieces().stream()
                .filter(piece -> !piece.inCastle() && piece.progress() < finish)
                .toList();
        if (active.size() == 1 && rolled.availablePieces().contains(active.get(0).id()))
            turns.selectPiece(rolled.currentPlayer(), active.get(0).id());
    }
    @Override public void selectPiece(int playerId, int pieceId) {
        if (turns != null && !shieldPending() && !paused() && !turns.computerTurn()) { turns.selectPiece(playerId, pieceId); afterMove(); }
    }
    @Override public boolean paused() { return clock != null && clock.isPaused(); }
    /** Pause stops the game clock and the question timer; nothing can be moved until Resume. */
    @Override public void setPaused(boolean on) {
        if (turns == null || shieldPending() || turns.snapshot().finished() || on == paused()) return;
        if (on) { stopComputer(); clock.pause(); } else clock.resume();
        window.showPaused(on);
        refreshClock();
        if (!on) scheduleComputer();
    }
    /** True when there is a saved game that can be continued. */
    @Override public boolean hasSavedGame() { return saves.exists(); }

    /** "Maya, Omar · Medium · 00:12:30" for the Continue button, or null without a saved game. */
    @Override public String savedGameSummary() {
        return saves.load().map(g -> String.join(", ", g.players().stream().map(SavedGame.SavedPlayer::name).toList())
            + "  ·  " + g.settings().label() + "  ·  " + GameClock.format(g.elapsed())).orElse(null);
    }

    /** Continues the saved game exactly where it was: same board, pieces, turn and clock. */
    @Override public void continueGame() {
        if (shieldPending()) return;
        stopComputer();
        SavedGame saved = saves.load().orElse(null);
        if (saved == null) { window.showHome(); return; }
        GameState state = saved.rebuild();
        GameSettings rules = saved.settings();
        DiceStrategy strategy = DiceStrategy.forKind(rules.dice(), dice.get(), boostDice);
        DiceStrategy bonus = new UltraBoostDiceStrategy(dice.get(), boostDice.apply(DiceKind.ULTRABOOST.boostFaces()));
        clock = GameClock.resumedAt(saved.elapsed());
        turns = new TurnManager(state, strategy, bonus, dice.get(), new SurpriseDeck(new Random()),
            new QuestionService(questionBank(), new Random()), new MovementService(this::chooseShield), clock);
        turns.restoreTurn(saved.turn());
        attempts.clear();
        attempts.addAll(saved.attempts());
        saveFailed = false;
        settings = rules; boardSeed = saved.boardSeed(); recorded = false;
        try { startedAt = java.time.LocalDateTime.parse(saved.startedAt()); }
        catch (RuntimeException e) { startedAt = java.time.LocalDateTime.now().withNano(0); }
        window.showPaused(false);
        window.showGameLabel(rules.label());
        window.showGame(turns.snapshot());
        scheduleComputer();
    }

    private boolean saveFailed;

    /** Saves the game in progress when a roll is next; a finished game is no longer kept. */
    private boolean save() {
        if (turns == null) return false;
        GameSnapshot s = turns.snapshot();
        try {
            if (s.finished()) { saves.delete(); return false; }
            if (!turns.canSave()) return false;   // a question, surprise or piece choice is open: keep the save from before the roll
            List<SavedGame.SavedPlayer> players = s.players().stream().map(p -> new SavedGame.SavedPlayer(p.name(), p.color(),
                p.pieces().stream().map(GameSnapshot.PieceView::progress).toList(), p.computer(), p.shieldAvailable())).toList();
            saves.save(new SavedGame(settings, boardSeed, startedAt.toString(), s.elapsedSeconds(), players, s.ranking(), turns.saveTurn(), attempts));
            saveFailed = false;
            return true;
        } catch (RuntimeException e) {
            saveFailed = true;
            return false;
        }
    }

    /** Shows the new state; when the game has just ended, saves it to the history first (once). */
    private void afterMove() {
        save();
        GameSnapshot snapshot = turns.snapshot();
        if (snapshot.finished() && !recorded) {
            recorded = true;
            try { history.save(GameRecord.of(snapshot, settings.board(), startedAt)); historyProblem = null; }
            catch (RuntimeException e) { historyProblem = e.getMessage(); }
        }
        publisher.notifyObservers(snapshot);
        if (snapshot.phase() == TurnPhase.AWAITING_ANSWER && snapshot.question() != null) {
            Question asked = snapshot.question();
            // the question opens once the piece has walked onto the question square
            window.afterBoardMoves(() -> {
                if (turns != null && turns.snapshot().phase() == TurnPhase.AWAITING_ANSWER && asked.equals(turns.snapshot().question()))
                    window.showQuestion(asked, this, settings.questionSeconds());   // Medium 60 s, Hard 30 s, custom: chosen or none
            });
        }
        scheduleComputer();
    }

    private boolean shieldPending() { return turns != null && turns.shieldPending(); }

    private boolean chooseShield(MovementService.CaptureAttempt attempt) {
        if (attempt.defenderComputer()) return true;
        if (!shieldPrompts) return false;
        stopComputer();
        return window.confirmShield(turns.snapshot(), attempt);
    }

    private void stopComputer() {
        computerGeneration++;
        computerTimer.stop();
    }

    private boolean canComputerPlay() {
        return turns != null && !shieldPending() && !paused() && window.gameShowing() && turns.computerTurn();
    }

    private void scheduleComputer() {
        stopComputer();
        if (!canComputerPlay()) return;
        long generation = computerGeneration;
        window.afterBoardMoves(() -> {
            if (generation == computerGeneration && canComputerPlay()) computerTimer.restart();
        });
    }

    private void computerStep() {
        if (!canComputerPlay()) return;
        if (turns.snapshot().phase() == TurnPhase.READY_TO_ROLL) window.animateComputerRoll();
        MoveResult result = turns.playComputerStep();
        if (result.accepted()) afterMove();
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
        submitAnswer(questionId, answerIndex, false);
    }
    @Override public void questionExpired(String id, int wrongIndex) {
        submitAnswer(id, wrongIndex, true);
    }
    @Override public void reviewAnswers() {
        if (turns != null && turns.snapshot().finished())
            window.showLearning(turns.snapshot().players(), List.copyOf(attempts));
    }
    @Override public void questionShown(Question question) {
        if (turns != null && turns.snapshot().phase() == TurnPhase.AWAITING_ANSWER
                && question.equals(turns.snapshot().question())) {
            recordStatistics(() -> statistics.recordShown(question));
        }
    }

    private void recordStatistics(Runnable write) {
        try { write.run(); }
        catch (RuntimeException e) {
            // A statistics failure must never interrupt play or change the answer's effect.
            statisticsProblem = "Some question statistics could not be saved. " + e.getMessage();
        }
    }

    @Override public List<TurnManager.Event> timeline() {
        return turns == null ? List.of() : turns.timeline();
    }

    private void submitAnswer(String questionId, int answerIndex, boolean expired) {
        if (turns == null || shieldPending()) return;
        Question asked = turns.snapshot().question();
        MoveResult result = turns.answer(questionId, answerIndex, expired);
        if (!result.accepted() || asked == null) return;
        GameSnapshot.AnswerOutcome outcome = turns.snapshot().lastAnswer();
        attempts.add(new LearningReport.Attempt(outcome.playerId(), asked, expired ? -1 : answerIndex));
        recordStatistics(() -> statistics.recordResult(asked, expired ? QuestionStatisticsStore.Outcome.TIMEOUT
                : outcome.correct() ? QuestionStatisticsStore.Outcome.CORRECT : QuestionStatisticsStore.Outcome.WRONG));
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

    @Override public void questionStatistics() {
        if (!guard()) return;
        try {
            List<Question> bank = questions.findAll();
            session.touch();
            window.showQuestionStatistics(statistics.rows(bank), statisticsProblem);
        } catch (AdminAccessException e) { adminCheckDenied(e); }
        catch (RuntimeException e) {
            window.showQuestionStatistics(List.of(), "Could not load question statistics: " + e.getMessage());
        }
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
            try { catalog(); }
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
        return new QuestionBank(catalog().findAll());

    } catch (RuntimeException e) {
        return new QuestionBank(QuestionCatalog.builtIn());
    }
}
}
