package Model;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Keeps one saved game, in {@code data/saved-game.properties} (a small text file), or only in memory for tests.
 * A file that cannot be read (changed by hand, or from an older version) is treated as no saved game.
 */
public final class SavedGameStore {
    private static final int VERSION = 1;
    private final Path file;   // null: in memory only
    private Properties memory;

    private SavedGameStore(Path file) { this.file = file; }

    public static SavedGameStore atDefaultLocation() { return new SavedGameStore(DataFolder.file("saved-game.properties")); }
    public static SavedGameStore at(Path file) { return new SavedGameStore(Objects.requireNonNull(file)); }
    public static SavedGameStore inMemory() { return new SavedGameStore(null); }

    public Optional<Path> location() { return Optional.ofNullable(file); }

    public void save(SavedGame game) {
        Properties p = write(game);
        if (file == null) { memory = p; return; }
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer out = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) { p.store(out, "Rhino Ludo - game in progress"); }
            Files.move(temp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);   // never leave half a file behind
        } catch (IOException e) {
            throw new IllegalStateException("The game could not be saved: " + e.getMessage(), e);
        }
    }

    public Optional<SavedGame> load() {
        Properties p;
        if (file == null) p = memory;
        else {
            if (!Files.isRegularFile(file)) return Optional.empty();
            p = new Properties();
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) { p.load(in); }
            catch (IOException | IllegalArgumentException e) { return Optional.empty(); }
        }
        if (p == null) return Optional.empty();
        try { return Optional.of(read(p)); }
        catch (RuntimeException e) { return Optional.empty(); }   // damaged or from another version
    }

    public boolean exists() { return load().isPresent(); }

    public void delete() {
        if (file == null) { memory = null; return; }
        try { Files.deleteIfExists(file); } catch (IOException ignored) { /* an old file is ignored next time anyway */ }
    }

    // ---- the file format: one key per value ----

    static Properties write(SavedGame g) {
        Properties p = new Properties();
        p.setProperty("version", Integer.toString(VERSION));
        p.setProperty("level", g.level().name());
        GameSettings s = g.settings();
        if (!s.custom() && s.questionSeconds() == 0) p.setProperty("timerOff", "true");
        if (s.custom())
            p.setProperty("custom", s.easyQuestions() + "," + s.mediumQuestions() + "," + s.hardQuestions() + ","
                + s.surprises() + "," + s.questionSeconds() + "," + s.dice().name());
        p.setProperty("boardSeed", Long.toString(g.boardSeed()));
        p.setProperty("startedAt", g.startedAt());
        p.setProperty("elapsed", Long.toString(g.elapsed()));
        p.setProperty("players", Integer.toString(g.players().size()));
        for (int i = 0; i < g.players().size(); i++) {
            SavedGame.SavedPlayer pl = g.players().get(i);
            p.setProperty("player." + i + ".name", pl.name());
            p.setProperty("player." + i + ".color", pl.color().name());
            p.setProperty("player." + i + ".pieces", join(pl.progress()));
        }
        p.setProperty("ranking", join(g.ranking()));
        SavedGame.Turn t = g.turn();
        p.setProperty("turn.current", Integer.toString(t.currentPlayer()));
        p.setProperty("turn.sixes", Integer.toString(t.sixes()));
        p.setProperty("turn.bonusRollNext", Boolean.toString(t.bonusRollNext()));
        p.setProperty("turn.sixPendingAfterBonus", Boolean.toString(t.sixPendingAfterBonus()));
        p.setProperty("turn.losesNextTurn", join(new ArrayList<>(new TreeSet<>(t.losesNextTurn()))));
        p.setProperty("turn.ultraTurnOnStart", join(new ArrayList<>(new TreeSet<>(t.ultraTurnOnStart()))));
        return p;
    }

    static SavedGame read(Properties p) {
        if (!Integer.toString(VERSION).equals(p.getProperty("version"))) throw new IllegalArgumentException("Unknown save version.");
        int n = Integer.parseInt(need(p, "players"));
        List<SavedGame.SavedPlayer> players = new ArrayList<>();
        for (int i = 0; i < n; i++)
            players.add(new SavedGame.SavedPlayer(need(p, "player." + i + ".name"),
                PlayerColor.valueOf(need(p, "player." + i + ".color")), split(need(p, "player." + i + ".pieces"))));
        SavedGame.Turn turn = new SavedGame.Turn(Integer.parseInt(need(p, "turn.current")), Integer.parseInt(need(p, "turn.sixes")),
            Boolean.parseBoolean(need(p, "turn.bonusRollNext")), Boolean.parseBoolean(need(p, "turn.sixPendingAfterBonus")),
            new HashSet<>(split(p.getProperty("turn.losesNextTurn", ""))), new HashSet<>(split(p.getProperty("turn.ultraTurnOnStart", ""))));
        Difficulty level = Difficulty.valueOf(need(p, "level"));
        GameSettings settings = GameSettings.preset(level, !Boolean.parseBoolean(p.getProperty("timerOff")));
        String custom = p.getProperty("custom");
        if (custom != null) {
            String[] c = custom.split(",");
            if (c.length != 6) throw new IllegalArgumentException("Damaged custom rules.");
            settings = GameSettings.custom(level, Integer.parseInt(c[0].strip()), Integer.parseInt(c[1].strip()), Integer.parseInt(c[2].strip()),
                Integer.parseInt(c[3].strip()), Integer.parseInt(c[4].strip()), DiceKind.valueOf(c[5].strip()));
        }
        SavedGame game = new SavedGame(settings, Long.parseLong(need(p, "boardSeed")),
            need(p, "startedAt"), Long.parseLong(need(p, "elapsed")), players, split(p.getProperty("ranking", "")), turn);
        game.rebuild();   // checks that the pieces fit the board; throws if the file was damaged
        return game;
    }

    private static String need(Properties p, String key) {
        String v = p.getProperty(key);
        if (v == null) throw new IllegalArgumentException("Missing " + key);
        return v;
    }
    private static String join(List<Integer> values) {
        StringJoiner j = new StringJoiner(",");
        for (int v : values) j.add(Integer.toString(v));
        return j.toString();
    }
    private static List<Integer> split(String text) {
        List<Integer> out = new ArrayList<>();
        for (String part : text.split(",")) if (!part.isBlank()) out.add(Integer.parseInt(part.strip()));
        return out;
    }
}
