import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;
import java.util.regex.Pattern;

/** Run from iteration1_Rhino with java qa/ReleaseQA.java. No build or test framework needed on PATH. */
class ReleaseQA {
    static final String GAME = "Rhino-iteration3.jar";
    static final String SQLITE = "tools/lib/sqlite-jdbc-3.46.1.0.jar";
    static final List<String> LIBS = List.of(SQLITE, "tools/lib/slf4j-api-1.7.36.jar", "tools/lib/slf4j-nop-1.7.36.jar");
    static final Path JUNIT = Path.of("tools/lib/junit-platform-console-standalone-1.10.2.jar").toAbsolutePath();
    final Path run;
    final Path release;
    final Path probes;
    final Path tests;

    ReleaseQA() throws IOException {
        run = Files.createTempDirectory(Files.createDirectories(Path.of("build")), "qa-").toAbsolutePath();
        release = run.resolve("release copy");
        probes = run.resolve("probes");
        tests = run.resolve("tests");
    }

    public static void main(String[] args) throws Exception {
        var qa = new ReleaseQA();
        System.out.println("Report: " + qa.run.resolve("summary.md"));
        qa.note("# Rhino release QA - " + Instant.now() + "\n");
        try {
            qa.check();
            qa.note("**PASS** - all release checks completed.");
        } catch (Exception | AssertionError e) {
            qa.note("**FAIL** - " + e);
            throw e;
        }
    }

    void check() throws Exception {
        note("JDK " + Runtime.version());
        require(Runtime.version().feature() == 19, "Use JDK 19 for the bytecode comparison");
        Path classes = run.resolve("classes");
        compile("game", Path.of("src/main/java"), classes, classes.toString());
        verifyJar(classes);
        stage(release, true);
        compile("probes", Path.of("qa"), probes, release.resolve(GAME).toString());
        Path broken = run.resolve("without SQLite");
        stage(broken, false);
        String negative = launch("missing-driver", broken, true, probes, "StartupProbe");
        require(negative.contains("java.sql.SQLException: No suitable driver"), "Wrong error in missing-driver.log");
        note("PASS - detected missing SQLite driver in deliberately incomplete copy.");
        String startup = launch("startup", release, false, probes, "StartupProbe");
        require(startup.contains("PASS: visible"), "Startup incomplete");
        note(startup.substring(startup.indexOf("PASS: visible")).lines().findFirst().orElseThrow());
        String cp = release.resolve(GAME) + File.pathSeparator + JUNIT;
        compile("tests", Path.of("src/test/java"), tests, cp);
        String log = launch("junit", release, false, tests, "org.junit.platform.console.ConsoleLauncher",
                "execute", "--scan-class-path=" + tests, "--disable-ansi-colors", "--details=summary", "--fail-if-no-tests");
        int count = count(log, "tests successful");
        require(count >= 408 && count == count(log, "tests found") && count(log, "containers failed") == 0,
                "Expected at least 408 tests, all successful. See junit.log");
        note("PASS - JUnit including Swing: " + count + " successful, none skipped or aborted.");
        String games = launch("matches", release, false, probes, "Model.MatchAudit");
        require(games.contains("PASS: 900 matches"), "Simulation incomplete");
        note("\n```text\n" + games.strip() + "\n```\n");
    }

    static int count(String log, String field) {
        var match = Pattern.compile("(\\d+) " + field).matcher(log);
        require(match.find(), "No JUnit count for " + field);
        return Integer.parseInt(match.group(1));
    }

    void verifyJar(Path classes) throws Exception {
        try (var jar = new JarFile(GAME)) {
            var manifest = jar.getManifest().getMainAttributes();
            require("Controller.Main".equals(manifest.getValue("Main-Class")), "Incorrect entry point");
            require(Arrays.asList(manifest.getValue("Class-Path").trim().split("\\s+")).equals(LIBS),
                    "Unexpected runtime class path");
            Set<String> entries = new HashSet<>();
            jar.stream().filter(e -> !e.isDirectory() && !e.getName().equals("META-INF/MANIFEST.MF"))
                    .forEach(e -> require(entries.add(e.getName()), "Duplicate " + e.getName()));
            int total = entries.size();
            for (Path root : List.of(classes, Path.of("src/main/resources"))) {
                try (var files = Files.walk(root)) {
                    for (Path file : files.filter(Files::isRegularFile).toList()) {
                        String name = root.relativize(file).toString().replace('\\', '/');
                        require(entries.remove(name), "Missing JAR entry " + name);
                        try (var input = jar.getInputStream(jar.getJarEntry(name))) {
                            byte[] actual = input.readAllBytes();
                            boolean same = name.matches(".*\\.(csv|tsv|txt)")
                                    ? Files.readString(file).replace("\r\n","\n").equals(
                                        new String(actual, java.nio.charset.StandardCharsets.UTF_8).replace("\r\n","\n"))
                                    : Arrays.equals(Files.readAllBytes(file), actual);
                            require(same, "Stale entry or compiler mismatch: " + name);
                        }
                    }
                }
            }
            require(entries.isEmpty(), "Unexpected JAR entries: " + entries);
            var hash = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Path.of(GAME)));
            note("PASS - manifest and " + total + " compiled files/resources match. JAR SHA-256: `"
                    + HexFormat.of().formatHex(hash) + "`");
        }
    }

    void stage(Path folder, boolean complete) throws IOException {
        Files.createDirectories(folder.resolve("tools/lib"));
        Files.copy(Path.of(GAME), folder.resolve(GAME));
        for (String lib : LIBS) {
            if (complete || !lib.equals(SQLITE)) Files.copy(Path.of(lib), folder.resolve(lib));
        }
    }

    void compile(String name, Path root, Path dest, String cp) throws Exception {
        var cmd = new ArrayList<>(List.of(tool("javac"), "--release", "19", "-encoding", "UTF-8",
                "-cp", cp, "-d", dest.toString()));
        try (var files = Files.walk(root)) {
            files.filter(f -> f.toString().endsWith(".java")).sorted().forEach(f -> cmd.add(f.toString()));
        }
        execute("compile-" + name, Path.of("."), cmd, false);
    }

    String launch(String name, Path folder, boolean expectFailure, Path extra, String... args) throws Exception {
        String cp = GAME + File.pathSeparator + extra;
        if (extra.equals(tests)) cp += File.pathSeparator + JUNIT;
        var cmd = new ArrayList<>(List.of(tool("java"), "-Xmx512m", "-Duser.language=en",
                "-Duser.home=" + folder, "-cp", cp));
        Collections.addAll(cmd, args);
        return execute(name, folder, cmd, expectFailure);
    }

    String execute(String name, Path cwd, List<String> cmd, boolean expectFailure) throws Exception {
        Path log = run.resolve(name + ".log");
        System.out.println("Running " + name + " ...");
        var process = new ProcessBuilder(cmd).directory(cwd.toFile()).redirectErrorStream(true)
                .redirectOutput(log.toFile()).start();
        if (!process.waitFor(300, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException(name + " timed out");
        }
        require((process.exitValue() != 0) == expectFailure, "Unexpected exit " + process.exitValue() + " in " + log.getFileName());
        return new String(Files.readAllBytes(log), java.nio.charset.StandardCharsets.UTF_8);
    }

    static String tool(String name) { return Path.of(System.getProperty("java.home"), "bin", name).toString(); }
    static void require(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    void note(String line) throws IOException {
        System.out.println(line);
        Files.writeString(run.resolve("summary.md"), line + "\n\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }
}
