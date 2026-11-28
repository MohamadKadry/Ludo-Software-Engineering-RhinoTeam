package Model;

/** Progress is -1 in the castle; board routes determine all other positions. */
public final class Piece {
    private final int id;
    private int progress = -1;
    Piece(int id) { this.id = id; }
    public int id() { return id; }
    public int progress() { return progress; }
    public boolean inCastle() { return progress == -1; }
    void setProgress(int progress) {
        if (progress < -1) throw new IllegalArgumentException("Progress cannot precede the castle.");
        this.progress = progress;
    }
}
