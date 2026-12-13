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
    private long finishedAt;
    private String message;
    // Surprise state
    private SurpriseOutcome lastSurprise;
    private final Set<Integer> losesNextTurn = new HashSet<>();
    private boolean bonusRollNext, inBonusRoll, sixPendingAfterBonus;
    private List<PieceRef> surpriseTargets = List.of();
    private int surpriseSteps, surpriseRoll;
    private boolean continueAfterTarget;
    // Question state
    private final QuestionService questions;  // null: question squares ask nothing (older tests)
    private Question question;
    private int questionPiece;
    private boolean continueAfterAnswer;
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
    }

    public MoveResult roll() {
        if (phase == TurnPhase.FINISHED) return new MoveResult(false, "This game has ended.");
        if (phase == TurnPhase.AWAITING_SURPRISE_TARGET) return reject("Choose an opponent's piece to send back first.");
        if (phase == TurnPhase.AWAITING_ANSWER) return reject("Answer the question first.");
        if (phase != TurnPhase.READY_TO_ROLL) return reject("Choose an eligible piece before rolling again.");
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
        available = movement.availablePieces(state, state.currentPlayerIndex(), rolled);
        String what = player + (bonus ? " (extra turn) rolled " : " rolled ") + describe(rolled);
        if (available.isEmpty()) {
            // A 6 on the step die gives another roll, also on the surprise UltraBoost roll (then with the level's own dice).
            boolean again = result == 6 || (bonus && sixPendingAfterBonus);
            inBonusRoll = false;
            if (!again) advance();
            return accept(what + ": no piece can move. "
                + (again ? (result == 6 ? "The 6 still grants another roll." : "The earlier 6 still grants another roll.") : nextPrompt()));
        }
        phase = TurnPhase.AWAITING_SELECTION;
        return accept(what + ". Choose a highlighted piece or its button.");
    }

    /** "4" for the standard dice; "4 and Boost 3 (4 x 2 = 8)" with a boost die. */
    private static String describe(DiceRoll roll) {
        if (!roll.kind().hasBoost()) return Integer.toString(roll.step());
        return roll.step() + " and " + roll.kind() + " " + roll.boostFace()
            + " (" + roll.step() + " x " + roll.multiplier() + " = " + roll.boosted() + ")";
    }

    public MoveResult selectPiece(int playerId, int pieceId) {
        if (phase == TurnPhase.FINISHED) return new MoveResult(false, "This game has ended.");
        if (phase == TurnPhase.AWAITING_SURPRISE_TARGET) return chooseSurpriseTarget(playerId, pieceId);
        if (phase == TurnPhase.AWAITING_ANSWER) return reject("Answer the question first.");
        if (phase != TurnPhase.AWAITING_SELECTION) return reject("Roll the die before selecting a piece.");
        MoveResult result = movement.move(state, playerId, pieceId, lastDice);
        if (!result.accepted()) return reject(result.message());
        phase = TurnPhase.READY_TO_ROLL; available = List.of();
        // A 6 on the step die gives another roll, also on the surprise UltraBoost roll (then with the level's own dice).
        boolean again = lastRoll == 6 || (inBonusRoll && sixPendingAfterBonus);
        inBonusRoll = false;
        String text = result.message();
        lastAnswer = null;
        Difficulty level = questions == null ? null : movement.questionLevel(state, playerId, pieceId);
        if (level != null) {
            question = questions.select(level);
            questionPiece = pieceId;
            continueAfterAnswer = again;
            phase = TurnPhase.AWAITING_ANSWER;
            int n = Math.abs(QuestionEffect.steps(level, true));
            return accept(text + " Question! A right answer moves the piece " + n + " forward, a wrong one " + n + " back.");
        }
        if (movement.onSurprise(state, playerId, pieceId)) {
            SurpriseOutcome outcome = surprises.draw();
            lastSurprise = outcome;
            text += " Surprise! " + state.currentPlayer().name() + " " + outcome.text() + ".";
            switch (outcome) {
                case TO_FINISH -> {
                    Piece piece = state.currentPlayer().pieces().get(pieceId);
                    piece.setProgress(state.board().finishProgress(state.currentPlayer().color()));
                    state.recordFinisher(state.currentPlayer());
                }
                case TO_CASTLE -> state.currentPlayer().pieces().get(pieceId).setProgress(-1);
                case BACK_THREE -> {
                    int moved = movement.moveBack(state, playerId, pieceId, 3);
                    if (moved < 3) text += moved == 0 ? " It cannot move back." : " It could only move back " + moved + ".";
                }
                case LOSE_NEXT_TURN -> {
                    // The extra roll from a 6 is cancelled AND the player's next regular turn is skipped.
                    if (again) { again = false; text += " The 6 bonus roll is cancelled too."; }
                    losesNextTurn.add(state.currentPlayerIndex());
                }
                case EXTRA_ULTRA_TURN -> {
                    bonusRollNext = true; sixPendingAfterBonus = again; again = true;
                }
                case OPPONENT_BACK -> {
                    surpriseRoll = surpriseDie.roll();
                    if (surpriseRoll < 1 || surpriseRoll > 6) throw new IllegalStateException("The standard die must be 1-6.");
                    surpriseSteps = (surpriseRoll + 1) / 2;   // half the roll, rounded up
                    surpriseTargets = opponentTargets();
                    if (surpriseTargets.isEmpty()) {
                        text += " " + state.currentPlayer().name() + " rolled " + surpriseRoll + ", but no opponent piece can be sent back.";
                    } else {
                        continueAfterTarget = again;
                        phase = TurnPhase.AWAITING_SURPRISE_TARGET;
                        return accept(text + " " + state.currentPlayer().name() + " rolled " + surpriseRoll
                            + ": choose an opponent's piece to send back " + surpriseSteps + (surpriseSteps == 1 ? " square." : " squares."));
                    }
                }
            }
        }
        return finishMove(text, again);
    }

    /**
     * Answers the open question (V2 "Questions"): right moves the piece forward 1/2/3 squares by level,
     * wrong moves it back as many. The effect is applied once; landing there does not ask another question.
     * Any 6 rolled before still gives another roll.
     */
    public MoveResult answer(String questionId, int answerIndex) {
        if (phase != TurnPhase.AWAITING_ANSWER || question == null) return reject("There is no question to answer.");
        if (!question.id().equals(questionId)) return reject("That is not the current question.");
        if (answerIndex < 0 || answerIndex > 3) return reject("Choose one of the four answers.");
        boolean correct = question.isCorrect(answerIndex);
        int steps = Math.abs(QuestionEffect.steps(question.difficulty(), correct));
        int player = state.currentPlayerIndex();
        int moved = correct ? movement.moveForward(state, player, questionPiece, steps)
            : movement.moveBack(state, player, questionPiece, steps);
        lastAnswer = new GameSnapshot.AnswerOutcome(player, question.id(), correct, correct ? moved : -moved);
        String who = state.currentPlayer().name();
        String text = (correct ? "Right! " + who + "'s piece moves forward " : "Wrong. " + who + "'s piece goes back ")
            + moved + (moved == 1 ? " square." : " squares.")
            + (moved < steps ? (correct ? " A Double Block or the finish stopped it." : " A Double Block or the start square stopped it.") : "")
            + (correct ? "" : " The right answer was: " + question.options().get(question.correctIndex()) + ".");
        question = null;
        phase = TurnPhase.READY_TO_ROLL;
        return finishMove(text, continueAfterAnswer);
    }

    /** Pieces of other players that are on the board and can still go back (not in a castle, on a start square or finished). */
    private List<PieceRef> opponentTargets() {
        List<PieceRef> targets = new ArrayList<>();
        for (Player p : state.players()) {
            if (p.id() == state.currentPlayerIndex() || state.hasRank(p)) continue;
            int finish = state.board().finishProgress(p.color());
            for (Piece piece : p.pieces())
                if (!piece.inCastle() && piece.progress() > 0 && piece.progress() < finish) targets.add(new PieceRef(p.id(), piece.id()));
        }
        return List.copyOf(targets);
    }

    private MoveResult chooseSurpriseTarget(int playerId, int pieceId) {
        PieceRef choice = new PieceRef(playerId, pieceId);
        if (!surpriseTargets.contains(choice)) return reject("Choose one of the highlighted opponent pieces.");
        int moved = movement.moveBack(state, playerId, pieceId, surpriseSteps);
        Player victim = state.players().get(playerId);
        String text = victim.name() + "'s piece " + (pieceId + 1) + " goes back " + moved + (moved == 1 ? " square." : " squares.")
            + (moved < surpriseSteps ? " A Double Block or the start square stopped it." : "");
        surpriseTargets = List.of();
        phase = TurnPhase.READY_TO_ROLL;
        return finishMove(text, continueAfterTarget);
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
    }
    private String skippedNote = "";

    private MoveResult accept(String text) {
        message = skippedNote.isEmpty() ? text : text.replace(nextPrompt(), skippedNote + nextPrompt());
        skippedNote = "";
        return new MoveResult(true, message);
    }
    private MoveResult reject(String text) { message = text; return new MoveResult(false, text); }

    public GameSnapshot snapshot() {
        List<GameSnapshot.PlayerView> players = state.players().stream().map(p -> new GameSnapshot.PlayerView(
            p.id(), p.name(), p.color(), p.pieces().stream().map(piece -> new GameSnapshot.PieceView(piece.id(), piece.progress())).toList())).toList();
        return new GameSnapshot(state.board(), players, state.currentPlayerIndex(), phase, lastRoll,
            lastRollPlayer, sixes, available, phase == TurnPhase.FINISHED ? finishedAt : clock.elapsedSeconds(),
            message, state.ranking(), bonusRollNext || inBonusRoll ? bonusDice.kind() : dice.kind(), lastDice,
            lastSurprise, surpriseTargets, List.copyOf(losesNextTurn), bonusRollNext,
            phase == TurnPhase.AWAITING_ANSWER ? question : null, lastAnswer);
    }
}
