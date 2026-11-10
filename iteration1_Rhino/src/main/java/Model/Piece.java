package Model;

/** Progress is -1 in the castle, or 0..51 on the shared route. Home movement is Iteration 2. */
public final class Piece {
    private final int id;
    private int progress = -1;
    Piece(int id) { this.id = id; }
    public int id() { return id; }
    public int progress() { return progress; }
    public boolean inCastle() { return progress == -1; }
    void setProgress(int progress) {
        if (progress < -1 || progress > 51) throw new IllegalArgumentException("Progress is outside this release's route.");
        this.progress = progress;
    }
}
