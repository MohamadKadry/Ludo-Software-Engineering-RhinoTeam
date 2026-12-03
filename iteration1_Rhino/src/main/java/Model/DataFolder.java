package Model;

import java.net.URISyntaxException;
import java.nio.file.*;

/**
 * Where the game keeps its files: {@code data/} next to the game's JAR (or the working folder when run
 * from classes). When that folder cannot be written, {@code RhinoLudo/} in the user's home folder.
 */
public final class DataFolder {
    private DataFolder() { }

    /** The path of a data file such as {@code history.csv}; nothing is created. */
    public static Path file(String name) {
        Path base = Paths.get("").toAbsolutePath();
        try {
            Path code = Paths.get(DataFolder.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (Files.isRegularFile(code)) base = code.getParent();   // running from the JAR
        } catch (URISyntaxException | RuntimeException ignored) { /* keep the working folder */ }
        Path folder = base.resolve("data");
        if (writable(folder)) return folder.resolve(name);
        return Paths.get(System.getProperty("user.home"), "RhinoLudo", name);
    }

    /** Whether files can be saved in the folder; checked without creating anything. */
    static boolean writable(Path folder) {
        try {
            if (Files.isDirectory(folder)) return Files.isWritable(folder);
            Path parent = folder.getParent();
            return parent != null && Files.isDirectory(parent) && Files.isWritable(parent);
        } catch (SecurityException e) { return false; }
    }
}
