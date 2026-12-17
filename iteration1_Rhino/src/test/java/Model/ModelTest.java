package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;

class ModelTest {
    static GameState state(int count) {
        List<PlayerSpec> specs = new ArrayList<>();
        for (int i = 0; i < count; i++) specs.add(new PlayerSpec("Player " + i, PlayerColor.values()[i]));
        return GameFactory.create(specs, Difficulty.EASY, new Random(19));
    }
    static TurnManager turns(GameState state, int... rolls) {
        Iterator<Integer> values = Arrays.stream(rolls).boxed().toList().iterator();
        return new TurnManager(state, values::next, new MovementService(), new GameClock(() -> 0L));
    }
    static List<Integer> positions(GameState state) {
        return state.players().stream().flatMap(p -> p.pieces().stream()).map(Piece::progress).toList();
    }
    @ParameterizedTest @ValueSource(ints = {2, 3, 4})
    void validPlayerCountsInitializeFourCastlePiecesAndFirstTurn(int count) {
        GameState s = state(count); assertEquals(count, s.players().size()); assertEquals(0, s.currentPlayerIndex());
        s.players().forEach(p -> { assertEquals(4, p.pieces().size()); assertTrue(p.pieces().stream().allMatch(Piece::inCastle)); });
    }
    @ParameterizedTest @ValueSource(ints = {0, 1, 5})
    void rejectsInvalidPlayerCounts(int count) {
        List<PlayerSpec> list = Collections.nCopies(count, new PlayerSpec("Name", PlayerColor.GREEN));
        assertThrows(IllegalArgumentException.class, () -> GameFactory.create(list, Difficulty.EASY, new Random()));
    }
    @ParameterizedTest @ValueSource(strings = {"", "   ", "\t\n", "\u2003"})
    void rejectsBlankNames(String name) {
        assertThrows(IllegalArgumentException.class, () -> GameFactory.create(List.of(new PlayerSpec(name, PlayerColor.RED), new PlayerSpec("B", PlayerColor.BLUE)), Difficulty.EASY, new Random()));
    }
    @Test void rejectsNullNameAndNullPlayer() {
        assertThrows(IllegalArgumentException.class, () -> GameFactory.create(List.of(new PlayerSpec(null, PlayerColor.RED), new PlayerSpec("B", PlayerColor.BLUE)), Difficulty.EASY, new Random()));
        assertThrows(IllegalArgumentException.class, () -> GameFactory.create(Arrays.asList(null, new PlayerSpec("B", PlayerColor.BLUE)), Difficulty.EASY, new Random()));
    }
    @Test void rejectsMissingAndDuplicateColors() {
        assertThrows(IllegalArgumentException.class, () -> GameFactory.create(List.of(new PlayerSpec("A", null), new PlayerSpec("B", PlayerColor.BLUE)), Difficulty.EASY, new Random()));
        assertThrows(IllegalArgumentException.class, () -> GameFactory.create(List.of(new PlayerSpec("A", PlayerColor.BLUE), new PlayerSpec("B", PlayerColor.BLUE)), Difficulty.EASY, new Random()));
    }
    @Test void stripsSpacesAroundNames() {
        var s = GameFactory.create(List.of(new PlayerSpec("  Mohamad  ", PlayerColor.GREEN), new PlayerSpec("Worod", PlayerColor.RED)), Difficulty.EASY, new Random());
        assertEquals("Mohamad", s.players().get(0).name()); assertEquals("Worod", s.players().get(1).name());
    }
    @Test void rejectsTheSameNameTwiceIgnoringCaseAndSpaces() {
        var e = assertThrows(IllegalArgumentException.class, () -> GameFactory.create(List.of(new PlayerSpec("Worod", PlayerColor.GREEN), new PlayerSpec("Shadi", PlayerColor.BLUE), new PlayerSpec("  worod ", PlayerColor.RED)), Difficulty.EASY, new Random()));
        assertEquals("Player 3 has the same name as Player 1. Each player needs a different name.", e.getMessage());
    }
    @Test void rejectsUnavailableDifficultyAndNullSetup() {
        for (Difficulty d : new Difficulty[]{Difficulty.MEDIUM, Difficulty.HARD, null})
            assertThrows(IllegalArgumentException.class, () -> GameFactory.create(List.of(), d, new Random()));
        assertThrows(IllegalArgumentException.class, () -> GameFactory.create(null, Difficulty.EASY, new Random()));
    }
    @Test void boardHasCorrectTopologyAndDisjointHomePaths() {
        Board b = state(4).board(); assertEquals(52, b.route().size());
        Set<Cell> cells = new HashSet<>(); b.route().forEach(q -> assertTrue(cells.add(q.cell())));
        for (int i = 0; i < 52; i++) {
            Cell a = b.route().get(i).cell(), c = b.route().get((i + 1) % 52).cell();
            assertTrue(Math.max(Math.abs(a.column() - c.column()), Math.abs(a.row() - c.row())) == 1);
        }
        for (PlayerColor color : PlayerColor.values()) {
            assertEquals(6, b.homePath(color).size());
            assertEquals(SquareType.START, b.atProgress(color, 0).type());
            assertEquals(color, b.atProgress(color, 0).color());
            assertEquals(SquareType.ARROW, b.atProgress(color, b.sharedLength(color) - 1).type());
            assertEquals(color, b.atProgress(color, b.sharedLength(color) - 1).color());
            for (Square q : b.homePath(color)) { assertTrue(cells.add(q.cell())); assertEquals(SquareType.HOME, q.type()); assertEquals(color, q.color()); }
        }
        // Start squares (#) as in the V2 Easy picture: one square in from the edge.
        assertEquals(new Cell(1, 6), b.atProgress(PlayerColor.GREEN, 0).cell());
        assertEquals(new Cell(8, 1), b.atProgress(PlayerColor.YELLOW, 0).cell());
        assertEquals(new Cell(13, 8), b.atProgress(PlayerColor.BLUE, 0).cell());
        assertEquals(new Cell(6, 13), b.atProgress(PlayerColor.RED, 0).cell());
    }
    @Test void randomProtectionCountsAndFixedSquaresHoldAcrossSeeds() {
        Set<List<Cell>> arrangements = new HashSet<>();
        for (int seed = 0; seed < 200; seed++) {
            Board b = EasyBoardFactory.create(new Random(seed));
            for (SquareType type : List.of(SquareType.START, SquareType.ARROW, SquareType.PROTECTED))
                assertEquals(4, b.route().stream().filter(q -> q.type() == type).count());
            assertEquals(40, b.route().stream().filter(q -> q.type() == SquareType.REGULAR).count());
            List<Cell> protectedCells = b.route().stream().filter(q -> q.type() == SquareType.PROTECTED).map(Square::cell).toList();
            assertEquals(4, new HashSet<>(protectedCells).size()); arrangements.add(protectedCells);
        }
        assertTrue(arrangements.size() > 100, "Protection placement must vary with the source of randomness.");
    }
    @Test void exposedListsAreReadOnly() {
        GameState s = state(2); GameSnapshot snap = turns(s, 6).snapshot();
        assertThrows(UnsupportedOperationException.class, () -> s.players().clear());
        assertThrows(UnsupportedOperationException.class, () -> s.currentPlayer().pieces().clear());
        assertThrows(UnsupportedOperationException.class, () -> s.board().route().clear());
        assertThrows(UnsupportedOperationException.class, () -> s.board().homePath(PlayerColor.GREEN).clear());
        assertThrows(UnsupportedOperationException.class, () -> snap.players().clear());
        assertThrows(UnsupportedOperationException.class, () -> snap.players().get(0).pieces().clear());
        assertThrows(UnsupportedOperationException.class, () -> snap.availablePieces().clear());
    }
    @Test void invalidSquareCoordinatesAndMissingColorAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Cell(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Cell(0, 19));
        assertThrows(IllegalArgumentException.class, () -> new Square(new Cell(1, 1), SquareType.HOME, null));
    }
    @ParameterizedTest @ValueSource(ints = {1, 2, 3, 4, 5})
    void noCastleReleaseOnOneToFive(int die) {
        GameState s = state(2); MovementService moves = new MovementService();
        assertTrue(moves.availablePieces(s, 0, die).isEmpty());
        assertFalse(moves.move(s, 0, 0, die).accepted()); assertTrue(s.currentPlayer().pieces().get(0).inCastle());
    }
    @Test void sixReleaseConsumesMoveAndAllowsAlternativeRouteMove() {
        GameState s = state(2); MovementService moves = new MovementService();
        assertTrue(moves.move(s, 0, 0, 6).accepted()); assertEquals(0, s.currentPlayer().pieces().get(0).progress());
        assertEquals(List.of(0, 1, 2, 3), moves.availablePieces(s, 0, 6));
        assertTrue(moves.move(s, 0, 0, 6).accepted()); assertEquals(6, s.currentPlayer().pieces().get(0).progress());
        assertTrue(s.currentPlayer().pieces().get(1).inCastle());
    }
    @Test void movementRejectsWrongOwnerAndBadPieceWithoutChangingData() {
        GameState s = state(2); MovementService moves = new MovementService(); List<Integer> before = positions(s);
        assertFalse(moves.move(s, 1, 0, 6).accepted()); assertFalse(moves.move(s, 0, -1, 6).accepted());
        assertFalse(moves.move(s, 0, 4, 6).accepted()); assertEquals(before, positions(s));
    }
    @Test void followsOwnHomePathAndFinishesOnlyOnAnExactRoll() {
        GameState s = state(2); MovementService moves = new MovementService();
        int home = s.board().sharedLength(s.currentPlayer().color());   // first home-path square
        s.currentPlayer().pieces().get(0).setProgress(home - 2);
        Piece piece = s.currentPlayer().pieces().get(0);
        assertTrue(moves.move(s, 0, 0, 2).accepted());
        assertEquals(home, piece.progress());
        assertEquals(s.board().homePath(s.currentPlayer().color()).get(0), s.board().pieceSquare(s.currentPlayer().color(), piece.progress()));
        assertFalse(moves.move(s, 0, 0, 6).accepted());
        assertEquals(home, piece.progress());
        assertTrue(moves.move(s, 0, 0, 5).accepted());
        assertEquals(s.board().finishProgress(s.currentPlayer().color()), piece.progress());
        assertFalse(moves.move(s, 0, 0, 1).accepted());
    }
    @Test void anotherColorsArrowIsTraversedNormally() {
        GameState s = state(2); s.currentPlayer().pieces().get(0).setProgress(11);
        assertTrue(new MovementService().move(s, 0, 0, 2).accepted()); assertEquals(13, s.currentPlayer().pieces().get(0).progress());
    }
    @Test void opposingPiecesCanShareAProtectedStart() {
        GameState s = state(2); s.players().get(0).pieces().get(0).setProgress(12);
        s.players().get(1).pieces().get(0).setProgress(0);
        assertTrue(new MovementService().move(s, 0, 0, 1).accepted());
        assertEquals(0, s.players().get(1).pieces().get(0).progress());
    }
    @Test void capturesOnlyOnLandingAndComparesPhysicalSquaresAcrossColors() {
        GameState s = state(2);
        Player mover = s.players().get(0), rival = s.players().get(1);
        int arrowRoute = rival.color().arrowIndex();   // route index of the rival's arrow square
        int rivalProgress = Math.floorMod(arrowRoute - rival.color().startIndex(), s.board().route().size());
        int arrow = Math.floorMod(arrowRoute - mover.color().startIndex(), s.board().route().size());   // same square, mover's progress
        mover.pieces().get(0).setProgress(arrow - 1);
        rival.pieces().get(0).setProgress(rivalProgress);
        MovementService moves = new MovementService();
        assertTrue(moves.move(s, 0, 0, 2).accepted());
        assertEquals(rivalProgress, rival.pieces().get(0).progress());
        mover.pieces().get(0).setProgress(arrow - 1);
        assertTrue(moves.move(s, 0, 0, 1).accepted());
        assertTrue(rival.pieces().get(0).inCastle());
        assertEquals(arrow, mover.pieces().get(0).progress());
    }
    @Test void opposingBlockAllowsPartialMoveOnlyWithoutAFullAlternative() {
        GameState s = state(2);
        Player mover = s.players().get(0), rival = s.players().get(1);
        mover.pieces().get(0).setProgress(10);
        mover.pieces().get(1).setProgress(20);
        rival.pieces().get(0).setProgress(0);
        rival.pieces().get(1).setProgress(0);
        MovementService moves = new MovementService();
        assertEquals(List.of(1), moves.availablePieces(s, 0, 4));
        assertFalse(moves.move(s, 0, 0, 4).accepted());
        mover.pieces().get(1).setProgress(-1);
        assertTrue(moves.move(s, 0, 0, 4).accepted());
        assertEquals(12, mover.pieces().get(0).progress());
        assertFalse(moves.move(s, 0, 0, 1).accepted());
        rival.pieces().get(1).setProgress(1);
        assertTrue(moves.move(s, 0, 0, 1).accepted());
    }
    @Test void cannotReleaseOntoAnOpposingBlock() {
        GameState s = state(2);
        s.players().get(1).pieces().get(0).setProgress(39);
        s.players().get(1).pieces().get(1).setProgress(39);
        assertTrue(new MovementService().availablePieces(s, 0, 6).isEmpty());
    }
    @Test void standardDieUsesAUniformBoundedGenerator() {
        RandomDie die = new RandomDie(new Random(43)); Set<Integer> found = new HashSet<>();
        for (int i = 0; i < 10000; i++) { int n = die.roll(); assertTrue(n >= 1 && n <= 6); found.add(n); }
        assertEquals(Set.of(1,2,3,4,5,6), found);
    }
    @Test void noMoveOneToFivePassesAndResets() {
        TurnManager t = turns(state(2), 4); assertTrue(t.roll().accepted());
        assertEquals(1, t.snapshot().currentPlayer()); assertEquals(TurnPhase.READY_TO_ROLL, t.snapshot().phase()); assertEquals(0, t.snapshot().consecutiveSixes());
        assertEquals(0, t.snapshot().lastRollPlayer()); assertEquals(4, t.snapshot().lastRoll());
    }
    @ParameterizedTest @ValueSource(ints = {2,3,4})
    void turnsWrapInEntryOrder(int count) {
        TurnManager t = turns(state(count), 1,1,1,1);
        for (int i = 0; i < count; i++) { t.roll(); assertEquals((i + 1) % count, t.snapshot().currentPlayer()); }
    }
    @Test void thirdSixCancelsOnlyThirdRollAndKeepsEarlierMoves() {
        GameState s = state(2); TurnManager t = turns(s, 6,6,6);
        t.roll(); t.selectPiece(0,0); t.roll(); t.selectPiece(0,0);
        assertEquals(6, s.players().get(0).pieces().get(0).progress()); List<Integer> before = positions(s);
        t.roll(); assertEquals(before, positions(s)); assertEquals(1, t.snapshot().currentPlayer());
        assertEquals(0, t.snapshot().consecutiveSixes()); assertTrue(t.snapshot().message().contains("third"));
    }
    @Test void unusableSixKeepsPlayerAndAllowsAnotherRoll() {
        GameState s = state(2); s.currentPlayer().pieces().forEach(p -> p.setProgress(52));
        TurnManager t = turns(s, 6,6,6);
        t.roll(); assertEquals(0, t.snapshot().currentPlayer()); assertEquals(1, t.snapshot().consecutiveSixes());
        assertEquals(TurnPhase.READY_TO_ROLL, t.snapshot().phase()); assertTrue(t.snapshot().availablePieces().isEmpty());
        t.roll(); assertEquals(2, t.snapshot().consecutiveSixes()); t.roll(); assertEquals(1, t.snapshot().currentPlayer());
    }
    @Test void ranksFinishersInOrderSkipsThemAndEndsWhenOnePlayerRemains() {
        GameState s = state(3);
        for (Player player : s.players().subList(0, 2)) {
            int finish = s.board().finishProgress(player.color());
            player.pieces().forEach(piece -> piece.setProgress(finish));
            player.pieces().get(0).setProgress(finish - (player.id() == 0 ? 6 : 1));
        }
        TurnManager t = turns(s, 6, 1);
        assertTrue(t.roll().accepted());
        assertTrue(t.selectPiece(0, 0).accepted());
        assertEquals(List.of(0), t.snapshot().ranking());
        assertEquals(1, t.snapshot().currentPlayer());
        assertTrue(t.roll().accepted());
        assertTrue(t.selectPiece(1, 0).accepted());
        assertEquals(List.of(0, 1, 2), t.snapshot().ranking());
        assertTrue(t.snapshot().finished());
        assertFalse(t.roll().accepted());
        assertFalse(t.selectPiece(2, 0).accepted());
    }
    @Test void ordinaryOneToFiveResetsSixCountAcrossTurns() {
        GameState s = state(2); TurnManager t = turns(s, 6,1,1,6,6);
        t.roll(); t.selectPiece(0,0); t.roll(); t.selectPiece(0,0); t.roll();
        assertEquals(0, t.snapshot().currentPlayer());
        t.roll(); t.selectPiece(0,0); t.roll();
        assertEquals(TurnPhase.AWAITING_SELECTION, t.snapshot().phase()); assertEquals(2, t.snapshot().consecutiveSixes());
    }
    @Test void prematureRerollDoesNotConsumeDieOrAlterPositions() {
        GameState s = state(2); TurnManager t = turns(s, 6,2); t.roll(); List<Integer> before = positions(s);
        assertFalse(t.roll().accepted()); assertEquals(6, t.snapshot().lastRoll()); assertEquals(before, positions(s));
        t.selectPiece(0,0); t.roll(); assertEquals(2, t.snapshot().lastRoll());
    }
    @Test void invalidSelectionKeepsPendingRollAndSupportedChoices() {
        GameState s = state(2); TurnManager t = turns(s, 6); t.roll(); List<Integer> before = positions(s);
        assertFalse(t.selectPiece(1,0).accepted()); assertFalse(t.selectPiece(0,99).accepted());
        assertEquals(before, positions(s)); assertEquals(TurnPhase.AWAITING_SELECTION, t.snapshot().phase());
        assertEquals(List.of(0,1,2,3), t.snapshot().availablePieces()); assertTrue(t.selectPiece(0,0).accepted());
    }
    @Test void selectionBeforeRollAndDoubleSelectionAreRejected() {
        GameState s = state(2); TurnManager t = turns(s, 6);
        assertFalse(t.selectPiece(0,0).accepted()); t.roll(); t.selectPiece(0,0);
        assertFalse(t.selectPiece(0,1).accepted()); assertTrue(s.currentPlayer().pieces().get(1).inCastle());
    }
    @Test void injectedInvalidDieValuesCannotChangeTurnsOrPieces() {
        GameState s = state(2); TurnManager t = turns(s, 0,7); List<Integer> before = positions(s);
        assertFalse(t.roll().accepted()); assertFalse(t.roll().accepted());
        assertEquals(0, t.snapshot().lastRoll()); assertEquals(0, t.snapshot().currentPlayer()); assertEquals(before, positions(s));
    }
    @Test void clockStartsAtZeroAndDoesNotChangeGameState() {
        AtomicLong nanos = new AtomicLong(2_000_000_000L); GameClock clock = new GameClock(nanos::get);
        assertEquals(0, clock.elapsedSeconds()); nanos.addAndGet(3_661_900_000_000L);
        assertEquals(3661, clock.elapsedSeconds()); assertEquals("01:01:01", GameClock.format(clock.elapsedSeconds()));
        assertEquals("00:00:00", GameClock.format(0)); assertEquals("00:00:59", GameClock.format(59));
        assertEquals("00:01:00", GameClock.format(60)); assertEquals("100:00:00", GameClock.format(360000));
    }
    @Test void randomizedLongRunsMaintainOwnershipBoundsAndPhaseInvariants() {
        for (int seed = 0; seed < 20; seed++) {
            GameState s = state(4); TurnManager t = new TurnManager(s, new RandomDie(new Random(seed)), new MovementService(), new GameClock(() -> 0L));
            for (int step = 0; step < 500; step++) {
                GameSnapshot snap = t.snapshot();
                if (snap.finished()) break;
                if (snap.phase() == TurnPhase.READY_TO_ROLL) assertTrue(t.roll().accepted());
                else {
                    List<Integer> before = positions(s);
                    assertFalse(t.selectPiece((snap.currentPlayer() + 1) % 4, 0).accepted()); assertEquals(before, positions(s));
                    assertTrue(t.selectPiece(snap.currentPlayer(), snap.availablePieces().get(0)).accepted());
                }
                for (Player player : s.players()) {
                    assertTrue(player.pieces().stream().allMatch(p -> p.progress() >= -1
                        && p.progress() <= s.board().finishProgress(player.color())));
                }
                assertTrue(t.snapshot().consecutiveSixes() >= 0 && t.snapshot().consecutiveSixes() <= 2);
                if (t.snapshot().phase() == TurnPhase.AWAITING_SELECTION) assertFalse(t.snapshot().availablePieces().isEmpty());
            }
        }
    }
}
