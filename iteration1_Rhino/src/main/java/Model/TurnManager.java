package Model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class TurnManager {
    private final GameState state;
    private final DiceStrategy dice;
    private final DiceStrategy bonusDice;     // surprise extra turn: standard + UltraBoost dice
    private final Die surpriseDie;            // standard die rolled for "send an opponent back"
    private final SurpriseDeck surprises;
    private final MovementService movement;
    private final GameClock clock;
    private TurnPhase phase = TurnPhase.READY_TO_ROLL;
    private int sixes, lastRoll, lastRollPlayer = -1;
    private DiceRoll lastDice;
    private List<Integer> available = List.of();
    private java.util.Map<Integer, Integer> landings = java.util.Map.of();
    private long finishedAt;
    private String message;
    public record Event(long seconds, String action, String detail) { }
    private final java.util.ArrayDeque<Event> events = new java.util.ArrayDeque<>();
    private String action;
    private final int[][] previous = new int[4][4];

    /** Track final positions, including changes caused by a question or a surprise. */
    private String positionNotes(boolean describe) {
        StringBuilder notes = new StringBuilder();
        for (Player owner : state.players()) {
            for (Piece piece : owner.pieces()) {
                int before = previous[owner.id()][piece.id()];
                int now = piece.progress();
                previous[owner.id()][piece.id()] = now;
                if (!describe || now == before) continue;
                if (piece.inCastle()) {
                    notes.append(" Back to castle: ").append(owner.name()).append(", piece ").append(piece.id()+1).append(".");
                } else if (MovementRules.onSharedRoute(state.board(), owner, piece)) {
                    for (Piece other : owner.pieces()) {
                        if (other != piece && other.progress() == now) {
                            notes.append(" Double Block: ").append(owner.name()).append(", pieces ")
                                .append(other.id()+1).append(" and ").append(piece.id()+1).append(".");
                            break;
                        }
                    }
                }
            }
        }
        return notes.toString();
    }

    public List<Event> timeline() { return List.copyOf(events); }

    private void log(String kind, String detail) {
        if (events.size() == 250) events.removeFirst();
        events.addLast(new Event(clock.elapsedSeconds(), kind, detail));
    }
    // Surprise state
    private SurpriseOutcome lastSurprise;
    private final Set<Integer> losesNextTurn = new HashSet<>();
    private boolean bonusRollNext, inBonusRoll, sixPendingAfterBonus;
    private List<PieceRef> surpriseTargets = List.of();
    private int surpriseSteps, surpriseRoll;
    @SuppressWarnings("unused")

    private int surpriseChooser;              // who picks the piece for "send an opponent back"
    /** Opponents who got the UltraBoost extra turn from a surprise during someone else's turn: they get it when their turn starts. */
    private final Set<Integer> ultraTurnOnStart = new HashSet<>();
    /** Whether the player whose turn it is rolls again after the current move and everything it set off. */
    private boolean turnAgain;
    // Question state
    private final QuestionService questions;  // null: question squares ask nothing (older tests)
    private Question question;
    private int questionPiece, questionOwner;
    private GameSnapshot.AnswerOutcome lastAnswer;

    /** Standard dice only (Easy); kept for existing callers and tests. */
    public TurnManager(GameState state, Die die, MovementService movement, GameClock clock) {
        this(state, new StandardDiceStrategy(die), movement, clock);
    }
    /** Strategy pattern context: the dice strategy decides how a turn's dice are rolled. */
    public TurnManager(GameState state, DiceStrategy dice, MovementService movement, GameClock clock) {
        this(state, dice, new UltraBoostDiceStrategy(new RandomDie(), new RandomDie(6)), new RandomDie(),
            new SurpriseDeck(new java.util.Random()), movement, clock);
    }
    /** Without questions: {@code bonusDice}, {@code surpriseDie} and {@code surprises} can be fixed in tests. */
    public TurnManager(GameState state, DiceStrategy dice, DiceStrategy bonusDice, Die surpriseDie,
            SurpriseDeck surprises, MovementService movement, GameClock clock) {
        this(state, dice, bonusDice, surpriseDie, surprises, null, movement, clock);
    }
    /**
     * Full constructor. {@code questions} picks the question for a question square (V2: random, by the square's
     * level); null turns questions off.
     */
    public TurnManager(GameState state, DiceStrategy dice, DiceStrategy bonusDice, Die surpriseDie,
            SurpriseDeck surprises, QuestionService questions, MovementService movement, GameClock clock) {
        this.questions = questions;
        this.state = Objects.requireNonNull(state); this.dice = Objects.requireNonNull(dice);
        this.bonusDice = Objects.requireNonNull(bonusDice); this.surpriseDie = Objects.requireNonNull(surpriseDie);
        this.surprises = Objects.requireNonNull(surprises);
        this.movement = Objects.requireNonNull(movement); this.clock = Objects.requireNonNull(clock);
        message = state.currentPlayer().name() + " starts. Roll the die.";
        positionNotes(false);
        log("Start", message);
    }

    public boolean shieldPending() { return movement.awaitingShield(); }

    public MoveResult roll() {
        if (shieldPending()) return new MoveResult(false, "Wait for the shield decision.");
        if (phase == TurnPhase.FINISHED) return new MoveResult(false, "This game has ended.");
        if (phase == TurnPhase.AWAITING_SURPRISE_TARGET) return reject("Choose an opponent's piece to send back first.");
        if (phase == TurnPhase.AWAITING_ANSWER) return reject("Answer the question first.");
        if (phase != TurnPhase.READY_TO_ROLL) return reject("Choose an eligible piece before rolling again.");
        action = "Roll";
        boolean bonus = bonusRollNext;
        DiceStrategy using = bonus ? bonusDice : dice;
        DiceRoll rolled;
        try {
            rolled = using.roll();
        } catch (IllegalArgumentException invalid) {
            return reject("The dice returned an invalid value. No game data was changed.");
        }
        if (rolled == null || rolled.kind() != using.kind())
            return reject("The dice returned an invalid value. No game data was changed.");
        bonusRollNext = false; inBonusRoll = bonus; lastSurprise = null;
        int result = rolled.step();
        lastRoll = result; lastDice = rolled; lastRollPlayer = state.currentPlayerIndex();
        String player = state.currentPlayer().name();
        // The surprise extra turn is given "regardless of how many 6s were rolled": it neither counts nor cancels.
        if (!bonus && result == 6 && sixes == 2) {
            advance();
            return accept(player + " rolled a third consecutive 6. This roll is cancelled; earlier moves stay. " + nextPrompt());
        }
        if (!bonus) sixes = result == 6 ? sixes + 1 : 0;
        landings = movement.destinations(state, state.currentPlayer(), rolled);
        available = List.copyOf(landings.keySet());
        String what = player + (bonus ? " (extra turn) rolled " : " rolled ") + describe(rolled);
        if (available.isEmpty()) {
            // A 6 on the step die gives another roll, also on the surprise UltraBoost roll (then with the level's own dice).
            boolean again = result == 6 || (bonus && sixPendingAfterBonus);
            inBonusRoll = false;
            if (!again) advance();
            return accept(what + ": no piece can move. "
                + (again ? (result == 6 ? "The 6 still grants another roll." : "Another roll follows.") : nextPrompt()));
        }
        phase = TurnPhase.AWAITING_SELECTION;
        return accept(what + ". Choose a highlighted piece or its button.");
    }

    /** "4" for the standard dice; "4 and Boost 3 (4 x 2 = 8)" with a boost die. */
    private static String describe(DiceRoll roll) {
        if (!roll.kind().hasBoost()) return Integer.toString(roll.step());
        if (roll.kind().hasSecondBoost())   // "4, Boost 3 and UltraBoost 6 (4 x (2 + 5) = 28)"
            return roll.step() + ", Boost " + roll.boostFace() + " and UltraBoost " + roll.ultraFace()
                + " (" + roll.step() + " x (" + (roll.boostFace() - 1) + " + " + (roll.ultraFace() - 1) + ") = " + roll.boosted() + ")";
        return roll.step() + " and " + roll.kind() + " " + roll.boostFace()
            + " (" + roll.step() + " x " + roll.multiplier() + " = " + roll.boosted() + ")";
    }

    public MoveResult selectPiece(int playerId, int pieceId) {
        if (shieldPending()) return new MoveResult(false, "Wait for the shield decision.");
        if (phase == TurnPhase.FINISHED) return new MoveResult(false, "This game has ended.");
        if (phase == TurnPhase.AWAITING_SURPRISE_TARGET) return chooseSurpriseTarget(playerId, pieceId);
        if (phase == TurnPhase.AWAITING_ANSWER) return reject("Answer the question first.");
        if (phase != TurnPhase.AWAITING_SELECTION) return reject("Roll the die before selecting a piece.");
        action = "Move";
        MoveResult result = movement.move(state, playerId, pieceId, lastDice);
        if (!result.accepted()) return reject(result.message());
        phase = TurnPhase.READY_TO_ROLL; available = List.of();
        // A 6 on the step die gives another roll, also on the surprise UltraBoost roll (then with the level's own dice).
        turnAgain = lastRoll == 6 || (inBonusRoll && sixPendingAfterBonus);
        inBonusRoll = false;
        lastAnswer = null;
        return resolveSquare(state.currentPlayerIndex(), pieceId, result.message());
    }

    /**
     * The square a piece has just reached takes effect at once, however it got there (a roll, a question answer,
     * a surprise moving it back): a question square asks its owner a question, a surprise square draws a surprise
     * for its owner. Then the turn goes on, or waits for an answer or a chosen piece.
     */
    private MoveResult resolveSquare(int owner, int pieceId, String text) {
        Player player = state.players().get(owner);
        boolean mine = owner == state.currentPlayerIndex();
        String who = player.name();
        Difficulty level = questions == null ? null : movement.questionLevel(state, owner, pieceId);
        if (level != null) {
            question = questions.select(level);
            questionPiece = pieceId; questionOwner = owner;
            phase = TurnPhase.AWAITING_ANSWER;
            int n = Math.abs(QuestionEffect.steps(level, true));
            return accept(text + (mine ? " Question!" : " Question for " + who + "!") + " A right answer moves the piece "
                + n + " forward, a wrong one " + n + " back.");
        }
        if (!movement.onSurprise(state, owner, pieceId)) return finishMove(text, turnAgain);
        SurpriseOutcome outcome = surprises.draw();
        lastSurprise = outcome;
        text += " Surprise! " + who + " " + outcome.text() + ".";
        Piece piece = player.pieces().get(pieceId);
        switch (outcome) {
            case TO_FINISH -> {
                piece.setProgress(state.board().finishProgress(player.color()));
                state.recordFinisher(player);
            }
            case TO_CASTLE -> piece.setProgress(-1);
            case BACK_THREE -> {
                int moved = movement.moveBack(state, owner, pieceId, 3);
                if (movement.shieldMessage() != null) text += " " + movement.shieldMessage();
                else if (moved < 3) text += moved == 0 ? " It cannot move back." : " It could only move back " + moved + ".";
                if (moved > 0) return resolveSquare(owner, pieceId, text);
            }
            case LOSE_NEXT_TURN -> {
                // Teacher's answer (forum, 5/12): after a 6 only the extra roll is lost; the next turn is played normally.
                if (mine && turnAgain) { turnAgain = false; text += " Only the extra roll from the 6 is lost."; }
                else losesNextTurn.add(owner);
            }
            case EXTRA_ULTRA_TURN -> {
                if (mine) { bonusRollNext = true; sixPendingAfterBonus = turnAgain; turnAgain = true; }
                else { ultraTurnOnStart.add(owner); text += " " + who + " gets it at the start of their next turn."; }
            }
            case OPPONENT_BACK -> {
                surpriseRoll = surpriseDie.roll();
                if (surpriseRoll < 1 || surpriseRoll > 6) throw new IllegalStateException("The standard die must be 1-6.");
                surpriseSteps = (surpriseRoll + 1) / 2;   // half the roll, rounded up
                surpriseChooser = owner;
                surpriseTargets = opponentTargets(owner);
                if (surpriseTargets.isEmpty()) {
                    text += " " + who + " rolled " + surpriseRoll + ", but no opponent piece can be sent back.";
                } else {
                    phase = TurnPhase.AWAITING_SURPRISE_TARGET;
                    return accept(text + " " + who + " rolled " + surpriseRoll
                        + ": choose an opponent's piece to send back " + surpriseSteps + (surpriseSteps == 1 ? " square." : " squares."));
                }
            }
        }
        return finishMove(text, turnAgain);
    }

    /**
     * Answers the open question (V2 "Questions"): right moves the piece forward 1/2/3 squares by level,
     * wrong moves it back as many. The square it reaches then takes effect too (ANSWERS: a question move can
     * capture and can set off another special square). Any 6 rolled before still gives another roll.
     */
    public MoveResult answer(String questionId, int answerIndex) {
        return answer(questionId, answerIndex, false);
    }

    public MoveResult answer(String questionId, int answerIndex, boolean expired) {
        if (shieldPending()) return new MoveResult(false, "Wait for the shield decision.");
        if (phase != TurnPhase.AWAITING_ANSWER || question == null) return reject("There is no question to answer.");
        if (!question.id().equals(questionId)) return reject("That is not the current question.");
        if (answerIndex < 0 || answerIndex > 3) return reject("Choose one of the four answers.");
        action = expired ? "Timeout" : "Answer";
        boolean correct = question.isCorrect(answerIndex);
        int steps = Math.abs(QuestionEffect.steps(question.difficulty(), correct));
        int player = questionOwner;
        int moved = correct ? movement.moveForward(state, player, questionPiece, steps)
            : movement.moveBack(state, player, questionPiece, steps);
        lastAnswer = new GameSnapshot.AnswerOutcome(player, question.id(), correct, correct ? moved : -moved);
        String who = state.players().get(player).name();
        String text = (correct ? "Right! " + who + "'s piece moves forward " : "Wrong. " + who + "'s piece goes back ")
            + moved + (moved == 1 ? " square." : " squares.")
            + (movement.shieldMessage() != null ? " " + movement.shieldMessage()
                : moved < steps ? (correct ? " A Double Block or the finish stopped it." : " A Double Block or the start square stopped it.") : "")
            + (correct ? "" : " The right answer was: " + question.options().get(question.correctIndex()) + ".");
        question = null;
        phase = TurnPhase.READY_TO_ROLL;
        return moved > 0 ? resolveSquare(player, questionPiece, text) : finishMove(text, turnAgain);
    }

    /**
     * Pieces of the chooser's opponents that can still go back: on the shared route past their start square.
     * Not in a castle, not on the home path (ANSWERS: a piece there never goes back out to the shared route), not finished.
     */
    private List<PieceRef> opponentTargets(int chooser) {
        List<PieceRef> targets = new ArrayList<>();
        for (Player p : state.players()) {
            if (p.id() == chooser || state.hasRank(p)) continue;
            int shared = state.board().sharedLength(p.color());
            for (Piece piece : p.pieces())
                if (!piece.inCastle() && piece.progress() > 0 && piece.progress() < shared) targets.add(new PieceRef(p.id(), piece.id()));
        }
        return List.copyOf(targets);
    }

    private MoveResult chooseSurpriseTarget(int playerId, int pieceId) {
        PieceRef choice = new PieceRef(playerId, pieceId);
        if (!surpriseTargets.contains(choice)) return reject("Choose one of the highlighted opponent pieces.");
        action = "Surprise";
        int moved = movement.moveBack(state, playerId, pieceId, surpriseSteps);
        Player victim = state.players().get(playerId);
        String text = victim.name() + "'s piece " + (pieceId + 1) + " goes back " + moved + (moved == 1 ? " square." : " squares.")
            + (movement.shieldMessage() != null ? " " + movement.shieldMessage()
                : moved < surpriseSteps ? " A Double Block or the start square stopped it." : "");
        surpriseTargets = List.of();
        phase = TurnPhase.READY_TO_ROLL;
        return moved > 0 ? resolveSquare(playerId, pieceId, text) : finishMove(text, turnAgain);
    }

    private MoveResult finishMove(String text, boolean again) {
        if (state.finished()) {
            phase = TurnPhase.FINISHED;
            sixes = 0;
            finishedAt = clock.elapsedSeconds();
            return accept(text + " Match complete.");
        }
        boolean extraRoll = again && !state.hasRank(state.currentPlayer());
        if (!extraRoll) { bonusRollNext = false; advance(); }
        String next = !extraRoll ? nextPrompt()
            : bonusRollNext ? state.currentPlayer().name() + " rolls again now with the UltraBoost dice."
            : "The 6 grants another roll.";
        return accept(text + " " + next);
    }

    private String nextPrompt() { return state.currentPlayer().name() + " can roll now."; }

    private void advance() {
        state.advancePlayer(); sixes = 0; available = List.of(); phase = TurnPhase.READY_TO_ROLL;
        StringBuilder skipped = new StringBuilder();
        while (!state.finished() && losesNextTurn.remove(state.currentPlayerIndex())) {
            skipped.append(state.currentPlayer().name()).append(" loses this turn. ");
            state.advancePlayer();
        }
        skippedNote = skipped.toString();
        if (!state.finished() && ultraTurnOnStart.remove(state.currentPlayerIndex())) {
            // the UltraBoost extra turn won during another player's turn: one UltraBoost roll, then the regular roll
            bonusRollNext = true; sixPendingAfterBonus = true;
        }
    }
    private String skippedNote = "";

    private MoveResult accept(String text) {
        message = skippedNote.isEmpty() ? text : text.replace(nextPrompt(), skippedNote + nextPrompt());
        skippedNote = "";
        log(action, "Roll".equals(action) ? message : message + positionNotes(true));
        return new MoveResult(true, message);
    }
    private MoveResult reject(String text) { message = text; return new MoveResult(false, text); }

    /** True when the game can be saved: a roll is next and nothing (question, surprise, piece choice) is open. */
    public boolean canSave() { return !shieldPending() && phase == TurnPhase.READY_TO_ROLL && !inBonusRoll; }

    /** The turn's own state for a saved game (Memento); call only when {@link #canSave()}. */
    public SavedGame.Turn saveTurn() {
        if (!canSave()) throw new IllegalStateException("A game can be saved only before a roll.");
        return new SavedGame.Turn(state.currentPlayerIndex(), sixes, bonusRollNext, sixPendingAfterBonus, losesNextTurn, ultraTurnOnStart);
    }

    /** Puts back the turn state of a saved game; the game state itself was rebuilt by SavedGame. */
    public void restoreTurn(SavedGame.Turn turn) {
        if (turn.sixes() < 0 || turn.sixes() > 2) throw new IllegalArgumentException("Invalid saved sixes.");
        sixes = turn.sixes();
        bonusRollNext = turn.bonusRollNext(); sixPendingAfterBonus = turn.sixPendingAfterBonus();
        losesNextTurn.clear(); losesNextTurn.addAll(turn.losesNextTurn());
        ultraTurnOnStart.clear(); ultraTurnOnStart.addAll(turn.ultraTurnOnStart());
        phase = state.finished() ? TurnPhase.FINISHED : TurnPhase.READY_TO_ROLL;
        message = "Game continued. " + state.currentPlayer().name() + (bonusRollNext ? " rolls the UltraBoost extra turn." : " can roll now.");
        events.clear();
        positionNotes(false);
        log("Resume", message);
    }

    public boolean computerTurn() {
        return phase != TurnPhase.FINISHED && state.currentPlayer().computer();
    }

    /** Runs one legal step; the controller schedules it on the UI thread between animations. */
    public MoveResult playComputerStep() {
        if (shieldPending()) return new MoveResult(false, "Wait for the shield decision.");
        if (!computerTurn()) return new MoveResult(false, "It is not a computer turn.");
        return switch (phase) {
            case READY_TO_ROLL -> roll();
            case AWAITING_SELECTION -> selectPiece(state.currentPlayerIndex(),
                movement.computerChoice(state, state.currentPlayerIndex(), lastDice));
            default -> new MoveResult(false, "Computer play is available only on Easy.");
        };
    }

    public GameSnapshot snapshot() {
        List<GameSnapshot.PlayerView> players = state.players().stream().map(p -> new GameSnapshot.PlayerView(
            p.id(), p.name(), p.color(), p.pieces().stream().map(piece -> new GameSnapshot.PieceView(piece.id(), piece.progress(),
                phase == TurnPhase.AWAITING_SELECTION && !shieldPending() && p == state.currentPlayer() && !p.computer()
                    ? landings.get(piece.id()) : null)).toList(),
            p.computer(), p.shieldAvailable())).toList();
        boolean waiting = shieldPending();
        return new GameSnapshot(state.board(), players, state.currentPlayerIndex(), waiting ? TurnPhase.AWAITING_SHIELD : phase, lastRoll,
            lastRollPlayer, sixes, waiting ? List.of() : available, phase == TurnPhase.FINISHED ? finishedAt : clock.elapsedSeconds(),
            waiting ? "The pieces share a square. Waiting for the defender's shield decision." : message,
            state.ranking(), bonusRollNext || inBonusRoll ? bonusDice.kind() : dice.kind(), lastDice,
            lastSurprise, waiting ? List.of() : surpriseTargets, List.copyOf(losesNextTurn), bonusRollNext,
            !waiting && phase == TurnPhase.AWAITING_ANSWER ? question : null, lastAnswer);
    }
}
