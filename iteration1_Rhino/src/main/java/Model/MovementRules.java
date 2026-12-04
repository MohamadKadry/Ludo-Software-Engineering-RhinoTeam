package Model;

import java.util.Optional;

/** Chain of Responsibility for planning a single piece's rolled move. */
final class MovementRules {
    private record Request(GameState state, Player player, Piece piece, int steps) {
        int target() { return piece.progress() + steps; }
    }

    record Plan(int destination, boolean full) { }

    @FunctionalInterface
    private interface Rule {
        // null delegates. An empty result is a handled rejection.
        Optional<Plan> handle(Request request);
    }

    private record Handler(Rule rule, Handler next) {
        Optional<Plan> evaluate(Request request) {
            Optional<Plan> result = rule.handle(request);
            return result != null ? result : next.evaluate(request);
        }
    }

    private final Handler first = new Handler(this::castleRelease,
        new Handler(this::finishBoundary,
            new Handler(this::opposingBlock,
                new Handler(request -> Optional.of(new Plan(request.target(), true)), null))));

    Optional<Plan> plan(GameState state, Player player, Piece piece, int steps) {
        return first.evaluate(new Request(state, player, piece, steps));
    }

    private Optional<Plan> castleRelease(Request request) {
        if (!request.piece().inCastle()) return null;
        if (request.steps() != 6 || hasOpposingBlock(request.state(), request.player(), 0)) {
            return Optional.empty();
        }
        return Optional.of(new Plan(0, true));
    }

    private Optional<Plan> finishBoundary(Request request) {
        int finish = request.state().board().finishProgress(request.player().color());
        return request.steps() == 0 || request.target() > finish ? Optional.empty() : null;
    }

    private Optional<Plan> opposingBlock(Request request) {
        int from = request.piece().progress();
        for (int step = from + 1; step <= request.target(); step++) {
            if (hasOpposingBlock(request.state(), request.player(), step)) {
                return step == from + 1 ? Optional.empty() : Optional.of(new Plan(step - 1, false));
            }
        }
        return null;
    }

    static boolean hasOpposingBlock(GameState state, Player mover, int progress) {
        Board board = state.board();
        if (progress >= board.sharedLength(mover.color())) return false;
        Cell destination = board.atProgress(mover.color(), progress).cell();
        for (Player opponent : state.players()) {
            if (opponent == mover) continue;
            int occupants = 0;
            for (Piece piece : opponent.pieces()) {
                if (onSharedRoute(board, opponent, piece)
                        && board.atProgress(opponent.color(), piece.progress()).cell().equals(destination)
                        && ++occupants == 2) return true;
            }
        }
        return false;
    }

    static boolean onSharedRoute(Board board, Player owner, Piece piece) {
        return !piece.inCastle() && piece.progress() < board.sharedLength(owner.color());
    }
}
