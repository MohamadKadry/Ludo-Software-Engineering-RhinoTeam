package Model;

import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;

/** Black-box release checks. Compiled separately, never included in the game JAR. */
public final class MatchAudit {
    private final QuestionBank bank;
    private final EnumSet<SurpriseOutcome> seen = EnumSet.noneOf(SurpriseOutcome.class);
    private int answers;

    private MatchAudit(Path db) throws Exception {
        require(!Files.exists(db), "Expected a clean database");
        var rows = SqliteQuestionRepository.at(db).findAll();
        require(Files.size(db) > 0 && rows.size() == 40, "Fresh SQLite bank must contain 40 questions");
        require(new HashSet<>(rows).equals(new HashSet<>(QuestionCatalog.builtIn())), "Seed data differs");
        require(SqliteQuestionRepository.at(db).findAll().equals(rows), "Reopening changed the bank");
        bank = new QuestionBank(rows);
        System.out.println("SQLite: 40 original questions verified after reopen");
    }

    public static void main(String[] args) throws Exception {
        var audit = new MatchAudit(Path.of("questions.db").toAbsolutePath());
        int total = 0;
        for (Difficulty level : Difficulty.values()) {
            for (int players = 2; players <= 4; players++) {
                int first = level.ordinal() * 10000 + players * 100;
                Path file = Path.of(level.name() + "-" + players + ".csv").toAbsolutePath();
                var expected = new ArrayList<GameRecord>();
                var history = HistoryStore.at(file);
                int before = audit.answers;
                for (int k = 0; k < 100; k++) {
                    int seed = first + k;
                    try {
                        var end = audit.play(level, players, seed, k);
                        var game = GameRecord.of(end, level, LocalDateTime.of(2026, 12, 1, 12, 0).plusMinutes(k));
                        history.save(game);
                        expected.add(game.withId(k + 1));
                        var reopened = HistoryStore.at(file);
                        require(reopened.load().equals(expected) && reopened.skippedLines() == 0,
                                "History lost or changed a result");
                    } catch (RuntimeException | AssertionError failure) {
                        throw new AssertionError(level + " players=" + players + " seed=" + seed, failure);
                    }
                }
                int count = audit.answers - before;
                require(level == Difficulty.EASY ? count == 0 : count > 0, "Unexpected question count");
                System.out.printf("%s | %d players | seeds %d-%d | 100 finished | %d answers | CSV verified%n",
                        level, players, first, first + 99, count);
                total += expected.size();
            }
        }
        require(audit.seen.equals(EnumSet.allOf(SurpriseOutcome.class)), "Missing surprise outcomes: " +
                EnumSet.complementOf(audit.seen));
        System.out.printf("PASS: %d matches, %d answers, %d surprise types%n", total, audit.answers, audit.seen.size());
    }

    private GameSnapshot play(Difficulty level, int players, int seed, int rotation) {
        Random rng = new Random(seed);
        var specs = new ArrayList<PlayerSpec>();
        for (int i = 0; i < players; i++) {
            specs.add(new PlayerSpec("Player" + i, PlayerColor.values()[(i + rotation) % 4]));
        }
        var state = GameFactory.create(specs, level, rng);
        verifyBoard(state.board(), level);
        Die die = () -> 1 + rng.nextInt(6);
        var turns = new TurnManager(state, DiceStrategy.forDifficulty(level, die, f -> () -> 1 + rng.nextInt(f)),
                new UltraBoostDiceStrategy(die, die), die, new SurpriseDeck(rng), new QuestionService(bank, rng),
                new MovementService(), new GameClock());
        for (int action = 0; action < 30000; action++) {
            var s = turns.snapshot();
            if (s.lastSurprise() != null) seen.add(s.lastSurprise());
            if (s.finished()) {
                var ids = new HashSet<>(s.players().stream().map(GameSnapshot.PlayerView::id).toList());
                require(s.ranking().size() == players && ids.equals(new HashSet<>(s.ranking())), "Invalid ranking");
                return s;
            }
            var result = switch (s.phase()) {
                case READY_TO_ROLL -> turns.roll();
                case AWAITING_SELECTION -> turns.selectPiece(s.currentPlayer(),
                        s.availablePieces().get(rng.nextInt(s.availablePieces().size())));
                case AWAITING_ANSWER -> {
                    var q = s.question();
                    answers++;
                    yield turns.answer(q.id(), (q.correctIndex() + rng.nextInt(2)) % 4);
                }
                case AWAITING_SURPRISE_TARGET -> {
                    var target = s.surpriseTargets().get(0);
                    yield turns.selectPiece(target.player(), target.piece());
                }
                default -> throw new AssertionError(s.phase());
            };
            require(result.accepted(), result.message());
        }
        throw new AssertionError("Match exceeded the 30,000 action limit");
    }

    private static void verifyBoard(Board board, Difficulty level) {
        int rings = level.ordinal() + 1;
        require(board.routeLength() == switch (level) {case EASY -> 52; case MEDIUM -> 116; case HARD -> 188;},
                "Wrong track length");
        var expected = Map.of(SquareType.START, 4, SquareType.PROTECTED, rings * 4, SquareType.ARROW, rings * 4,
                SquareType.HOME, 0, SquareType.QUESTION, rings == 1 ? 0 : rings * 3,
                SquareType.SURPRISE, rings == 1 ? 0 : rings);
        expected.forEach((type, count) -> require(board.route().stream().filter(s -> s.type() == type).count()
                == count, "Unexpected " + type + " count"));
        for (var color : PlayerColor.values()) require(board.homePath(color).size() == 6, "Bad home path");
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
