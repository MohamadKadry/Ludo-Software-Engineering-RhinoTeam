package Model;

/** Test helper in package Model: places pieces directly (Piece.setProgress is package-private). */
public final class TestAccess {
    private TestAccess() { }
    public static void finish(GameState state, int player, int count) {
        Player p = state.players().get(player);
        for (int k = 0; k < count; k++) p.pieces().get(k).setProgress(state.board().finishProgress(p.color()));
    }
}
