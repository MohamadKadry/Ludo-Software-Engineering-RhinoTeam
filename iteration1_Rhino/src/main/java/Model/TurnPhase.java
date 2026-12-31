package Model;

/**
 * AWAITING_SURPRISE_TARGET: a surprise lets the current player pick an opponent's piece to send back.
 * AWAITING_ANSWER: the piece landed on a question square; the turn waits for the answer.
 */
public enum TurnPhase { READY_TO_ROLL, AWAITING_SELECTION, AWAITING_SURPRISE_TARGET, AWAITING_ANSWER, AWAITING_SHIELD, FINISHED }
