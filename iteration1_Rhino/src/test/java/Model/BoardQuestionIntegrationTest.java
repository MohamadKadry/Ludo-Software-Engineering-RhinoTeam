
package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class BoardQuestionIntegrationTest {

    @TempDir
    Path tempDir;

    private SqliteQuestionRepository repository() {
        return SqliteQuestionRepository.at(
                tempDir.resolve("questions.db"));
    }

    private QuestionBank databaseBank() {
        var repo = repository();

        // Modify the questions in SQLite to distinguish
        // database questions from built-in questions.
        for (Question q : repo.findAll()) {
            repo.update(
                    q.id(),
                    q.difficulty(),
                    "DB TEST: " + q.id(),
                    q.options(),
                    q.correctIndex());
        }

        return repository().bank();
    }

    // Test 1: Medium board and SQLite integration.
    @Test
    void mediumBoardUsesDatabaseQuestions() {
        verifyBoardQuestions(Difficulty.MEDIUM, 116, 2);
    }

    // Test 2: Hard board and SQLite integration.
    @Test
    void hardBoardUsesDatabaseQuestions() {
        verifyBoardQuestions(Difficulty.HARD, 188, 3);
    }

    private void verifyBoardQuestions(
            Difficulty gameLevel,
            int expectedRouteLength,
            int questionsPerDifficulty) {

        QuestionBank bank = databaseBank();

        QuestionService service =
                new QuestionService(bank, new Random(42));

        for (int seed = 0; seed < 20; seed++) {

            Board board = BoardFactory
                    .forDifficulty(gameLevel)
                    .createBoard(new Random(seed));

            assertEquals(
                    expectedRouteLength,
                    board.routeLength());

            for (Difficulty questionLevel : Difficulty.values()) {

                var squares = board.route().stream()
                        .filter(s -> s.type() == SquareType.QUESTION)
                        .filter(s -> s.questionDifficulty()
                                == questionLevel)
                        .toList();

                assertEquals(
                        questionsPerDifficulty,
                        squares.size());

                for (Square square : squares) {

                    Question question = service.select(square);

                    assertEquals(
                            square.questionDifficulty(),
                            question.difficulty());

                    assertTrue(
                            bank.questions().contains(question));

                    assertTrue(
                            question.prompt().startsWith("DB TEST:"));
                }
            }

            verifyRoutes(board);
        }
    }

    private void verifyRoutes(Board board) {

        for (PlayerColor color : PlayerColor.values()) {

            Square start = board.atProgress(color, 0);

            assertEquals(SquareType.START, start.type());
            assertEquals(color, start.color());

            int finish = board.finishProgress(color);

            assertEquals(
                    SquareType.HOME,
                    board.atProgress(color, finish).type());

            for (int i = 1; i <= finish; i++) {

                Cell previous =
                        board.atProgress(color, i - 1).cell();

                Cell current =
                        board.atProgress(color, i).cell();

                int distance = Math.max(
                        Math.abs(previous.column() - current.column()),
                        Math.abs(previous.row() - current.row()));

                assertEquals(1, distance);
            }
        }
    }

    // Test 3: Landing on a question square during play.
    @Test
    void landingOnQuestionSquareUsesSqliteBank() {

        QuestionBank bank = databaseBank();

        for (Difficulty gameLevel :
                List.of(Difficulty.MEDIUM, Difficulty.HARD)) {

            for (Difficulty questionLevel : Difficulty.values()) {

                boolean verified = false;

                for (int seed = 0; seed < 5000; seed++) {

                    GameState state = GameFactory.create(
                            List.of(
                                    new PlayerSpec(
                                            "Green", PlayerColor.GREEN),
                                    new PlayerSpec(
                                            "Blue", PlayerColor.BLUE)),
                            gameLevel,
                            new Random(seed));

                    var path = state.board()
                            .sharedPath(PlayerColor.GREEN);

                    int target = -1;

                    for (int i = 4; i < path.size(); i++) {

                        Square square = path.get(i);

                        if (square.type() == SquareType.QUESTION
                                && square.questionDifficulty()
                                == questionLevel) {

                            target = i;
                            break;
                        }
                    }

                    if (target == -1) {
                        continue;
                    }

                    state.players().get(0).pieces().get(0)
                            .setProgress(target - 3);

                    TurnManager turns = new TurnManager(
                            state,
                            BoostDiceTest.fixed(
                                    DiceKind.BOOST, 3, 2, 1, 2),
                            BoostDiceTest.fixed(
                                    DiceKind.ULTRABOOST, 2, 3),
                            () -> 1,
                            new SurpriseDeck(n -> 50),
                            new QuestionService(bank, new Random(1)),
                            new MovementService(),
                            new GameClock(() -> 0L));

                    turns.roll();
                    turns.selectPiece(0, 0);

                    GameSnapshot snapshot = turns.snapshot();

                    assertEquals(
                            TurnPhase.AWAITING_ANSWER,
                            snapshot.phase());

                    assertNotNull(snapshot.question());

                    assertEquals(
                            questionLevel,
                            snapshot.question().difficulty());

                    assertTrue(
                            snapshot.question().prompt()
                                    .startsWith("DB TEST:"));

                    assertTrue(
                            bank.questions()
                                    .contains(snapshot.question()));

                    verified = true;
                    break;
                }

                assertTrue(verified,
                        "No question square found for "
                                + gameLevel + " / " + questionLevel);
            }
        }
    }

    // Test 4: Easy board remains unchanged.
    @Test
    void easyBoardRemainsUnchangedWithSqlite() {

        QuestionBank bank = databaseBank();

        assertFalse(bank.questions().isEmpty());

        for (int seed = 0; seed < 20; seed++) {

            Board board = BoardFactory
                    .forDifficulty(Difficulty.EASY)
                    .createBoard(new Random(seed));

            assertEquals(52, board.routeLength());

            assertEquals(4, board.route().stream()
                    .filter(s -> s.type() == SquareType.START)
                    .count());

            assertEquals(4, board.route().stream()
                    .filter(s -> s.type() == SquareType.ARROW)
                    .count());

            assertEquals(4, board.route().stream()
                    .filter(s -> s.type() == SquareType.PROTECTED)
                    .count());

            assertFalse(board.route().stream()
                    .anyMatch(s -> s.type() == SquareType.QUESTION));

            assertFalse(board.route().stream()
                    .anyMatch(s -> s.type() == SquareType.SURPRISE));

            verifyRoutes(board);
        }
    }
}
