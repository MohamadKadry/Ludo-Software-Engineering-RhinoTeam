package Model;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * Game history kept as a CSV file in the course format (Exercise 2, "History DataBase Template"):
 *
 * <pre>gameID,difficulty,timestamp(DD/MM/YYYY; HH:MM:SS),1st_place_name,2nd_place_name,3rd_place_name,4rd_place_name,game_duration(HH:MM:SS)
 * 1,hard,19/10/2026;12:01:00,Mor,Noy,Safa,Muhammed,01:05:04</pre>
 *
 * The header is written exactly as in the template. Names are quoted only when they contain a comma,
 * a quote, a line break or edge spaces. The file is UTF-8 with a byte order mark so Excel shows Hebrew
 * and Arabic names correctly; reading accepts it with or without the mark. Lines that cannot be read
 * are skipped (and counted), so one bad line never hides the rest of the history.
 */
public final class HistoryStore {
    public static final String HEADER = "gameID,difficulty,timestamp(DD/MM/YYYY; HH:MM:SS),1st_place_name,2nd_place_name,"
        + "3rd_place_name,4rd_place_name,game_duration(HH:MM:SS)";
    static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("dd/MM/uuuu;HH:mm:ss");
    private static final String BOM = "﻿";
    /** Overrides where the history is kept: {@code java -Drhino.history=path\to\history.csv -jar ...}. */
    public static final String LOCATION_PROPERTY = "rhino.history";

    private final Path file;                       // null: kept in memory only (tests)
    private final List<GameRecord> memory = new ArrayList<>();
    private int skippedLines;

    private HistoryStore(Path file) { this.file = file; }

    /** History in the given CSV file. The file and its folder are created on the first save. */
    public static HistoryStore at(Path file) { return new HistoryStore(Objects.requireNonNull(file).toAbsolutePath()); }

    /** History that lives only while the program runs; nothing is written to disk. */
    public static HistoryStore inMemory() { return new HistoryStore(null); }

    /**
     * The game's own history file: {@code data/history.csv} next to the game's JAR (or the working folder
     * when run from classes), unless {@value #LOCATION_PROPERTY} names another file. When that folder cannot
     * be written, falls back to {@code RhinoLudo/history.csv} in the user's home folder.
     */
    public static HistoryStore atDefaultLocation() {
        String override = System.getProperty(LOCATION_PROPERTY);
        if (override != null && !override.isBlank()) return at(Paths.get(override));
        Path base = Paths.get("").toAbsolutePath();
        try {
            Path code = Paths.get(HistoryStore.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (Files.isRegularFile(code)) base = code.getParent();   // running from the JAR
        } catch (URISyntaxException | RuntimeException ignored) { /* keep the working folder */ }
        Path folder = base.resolve("data");
        if (writable(folder)) return at(folder.resolve("history.csv"));
        return at(Paths.get(System.getProperty("user.home"), "RhinoLudo", "history.csv"));
    }

    /** Whether games can be saved in the folder; checked without creating anything. */
    private static boolean writable(Path folder) {
        try {
            if (Files.isDirectory(folder)) return Files.isWritable(folder);
            Path parent = folder.getParent();
            return parent != null && Files.isDirectory(parent) && Files.isWritable(parent);
        } catch (SecurityException e) { return false; }
    }

    /** Where the history is kept, or empty for an in-memory store. */
    public Optional<Path> location() { return Optional.ofNullable(file); }

    /** How many lines the last {@link #load()} had to skip because they could not be read. */
    public int skippedLines() { return skippedLines; }

    /** All saved games in file order (oldest first). A missing file is an empty history. */
    public List<GameRecord> load() {
        skippedLines = 0;
        if (file == null) return List.copyOf(memory);
        if (!Files.exists(file)) return List.of();
        List<String> lines;
        try { lines = Files.readAllLines(file, StandardCharsets.UTF_8); }
        catch (IOException e) { throw new UncheckedIOException("The game history could not be read: " + file, e); }
        List<GameRecord> records = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = i == 0 && lines.get(0).startsWith(BOM) ? lines.get(0).substring(1) : lines.get(i);
            if (line.isBlank() || (i == 0 && line.trim().startsWith("gameID"))) continue;
            try { records.add(parse(line)); }
            catch (RuntimeException bad) { skippedLines++; }
        }
        return records;
    }

    /** Adds a finished game with the next free number (highest so far + 1) and returns it as saved. */
    public synchronized GameRecord save(GameRecord game) {
        int next = load().stream().mapToInt(GameRecord::gameId).max().orElse(0) + 1;
        GameRecord saved = game.withId(next);
        if (file == null) { memory.add(saved); return saved; }
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            boolean fresh = !Files.exists(file) || Files.size(file) == 0;
            StringBuilder text = new StringBuilder();
            if (fresh) text.append(BOM).append(HEADER).append("\r\n");
            else if (!endsWithNewline()) text.append("\r\n");
            text.append(format(saved)).append("\r\n");
            Files.writeString(file, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException("The game could not be saved to the history: " + file, e);
        }
        return saved;
    }

    private boolean endsWithNewline() throws IOException {
        byte[] all = Files.readAllBytes(file);
        return all.length == 0 || all[all.length - 1] == '\n';
    }

    /** One CSV line for a game, in the template's column order. */
    public static String format(GameRecord g) {
        List<String> cells = new ArrayList<>(List.of(
            String.valueOf(g.gameId()), g.difficulty().name().toLowerCase(Locale.ROOT), TIMESTAMP.format(g.startedAt())));
        for (int place = 1; place <= 4; place++) cells.add(g.place(place));
        cells.add(GameClock.format(g.durationSeconds()));
        StringJoiner line = new StringJoiner(",");
        for (String cell : cells) line.add(quote(cell));
        return line.toString();
    }

    /** Reads one CSV line in the template's format. */
    public static GameRecord parse(String line) {
        List<String> c = split(line);
        if (c.size() < 8) throw new IllegalArgumentException("A history line needs 8 columns: " + line);
        int id = Integer.parseInt(c.get(0).trim());
        Difficulty level = Difficulty.valueOf(c.get(1).trim().toUpperCase(Locale.ROOT));
        LocalDateTime when;
        try { when = LocalDateTime.parse(c.get(2).replace(" ", ""), TIMESTAMP); }
        catch (DateTimeParseException e) { throw new IllegalArgumentException("Bad timestamp: " + c.get(2), e); }
        List<String> places = new ArrayList<>();
        for (int i = 3; i <= 6; i++) if (!c.get(i).isBlank()) places.add(c.get(i).strip());
        return new GameRecord(id, level, when, places, seconds(c.get(7).trim()));
    }

    static long seconds(String hhmmss) {
        String[] p = hhmmss.split(":");
        if (p.length != 3) throw new IllegalArgumentException("Bad duration: " + hhmmss);
        long h = Long.parseLong(p[0]), m = Long.parseLong(p[1]), s = Long.parseLong(p[2]);
        if (h < 0 || m < 0 || m > 59 || s < 0 || s > 59) throw new IllegalArgumentException("Bad duration: " + hhmmss);
        return h * 3600 + m * 60 + s;
    }

    static String quote(String cell) {
        boolean needs = cell.contains(",") || cell.contains("\"") || cell.contains("\n") || cell.contains("\r")
            || (!cell.isEmpty() && (Character.isWhitespace(cell.charAt(0)) || Character.isWhitespace(cell.charAt(cell.length() - 1))));
        return needs ? "\"" + cell.replace("\"", "\"\"") + "\"" : cell;
    }

    static List<String> split(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (quoted) {
                if (ch == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') { cell.append('"'); i++; }
                else if (ch == '"') quoted = false;
                else cell.append(ch);
            } else if (ch == '"') quoted = true;
            else if (ch == ',') { cells.add(cell.toString()); cell.setLength(0); }
            else cell.append(ch);
        }
        cells.add(cell.toString());
        return cells;
    }
}
