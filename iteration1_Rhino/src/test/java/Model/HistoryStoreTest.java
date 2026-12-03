package Model;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/** The history CSV follows the course template (Exercise 2) exactly and reads back what it writes. */
class HistoryStoreTest {
    @TempDir Path dir;
    static final String TEMPLATE_ROW = "1,hard,19/10/2026;12:01:00 ,Mor,Noy,Safa,Muhammed,01:05:04";
    static GameRecord game(Difficulty level, String... names) {
        return new GameRecord(1, level, LocalDateTime.of(2026, 10, 19, 12, 1, 0), List.of(names), 3904);
    }

    @Test void headerIsExactlyTheTemplateHeader() {
        assertEquals("gameID,difficulty,timestamp(DD/MM/YYYY; HH:MM:SS),1st_place_name,2nd_place_name,3rd_place_name,4rd_place_name,game_duration(HH:MM:SS)",
            HistoryStore.HEADER);
    }
    @Test void aRowHasTheTemplateColumnsAndFormats() {
        assertEquals("1,hard,19/10/2026;12:01:00,Mor,Noy,Safa,Muhammed,01:05:04",
            HistoryStore.format(game(Difficulty.HARD, "Mor", "Noy", "Safa", "Muhammed")));
    }
    @Test void readsTheTemplateExampleRowIncludingItsTrailingSpace() {
        GameRecord g = HistoryStore.parse(TEMPLATE_ROW);
        assertEquals(1, g.gameId()); assertEquals(Difficulty.HARD, g.difficulty());
        assertEquals(LocalDateTime.of(2026, 10, 19, 12, 1, 0), g.startedAt());
        assertEquals(List.of("Mor", "Noy", "Safa", "Muhammed"), g.placings());
        assertEquals(3600 + 5 * 60 + 4, g.durationSeconds());
    }
    @Test void twoAndThreePlayerGamesLeaveTheMissingPlacesEmpty() {
        assertEquals("1,easy,19/10/2026;12:01:00,Maya,Omar,,,01:05:04", HistoryStore.format(game(Difficulty.EASY, "Maya", "Omar")));
        assertEquals("1,medium,19/10/2026;12:01:00,A,B,C,,01:05:04", HistoryStore.format(game(Difficulty.MEDIUM, "A", "B", "C")));
        assertEquals(List.of("Maya", "Omar"), HistoryStore.parse("1,easy,19/10/2026;12:01:00,Maya,Omar,,,01:05:04").placings());
    }
    @Test void savesWithHeaderAndNumbersGamesInOrder() throws Exception {
        Path file = dir.resolve("data").resolve("history.csv");
        HistoryStore store = HistoryStore.at(file);
        assertEquals(List.of(), store.load());
        assertEquals(1, store.save(game(Difficulty.EASY, "Maya", "Omar")).gameId());
        assertEquals(2, store.save(game(Difficulty.HARD, "Mor", "Noy", "Safa", "Muhammed")).gameId());
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        assertEquals("﻿" + HistoryStore.HEADER, lines.get(0));
        assertEquals(3, lines.size());
        assertTrue(lines.get(2).startsWith("2,hard,"));
        List<GameRecord> back = HistoryStore.at(file).load();
        assertEquals(2, back.size());
        assertEquals(List.of("Mor", "Noy", "Safa", "Muhammed"), back.get(1).placings());
    }
    @Test void continuesTheCourseTemplateFile() throws Exception {
        Path file = dir.resolve("history.csv");
        Files.writeString(file, HistoryStore.HEADER + "\n" + TEMPLATE_ROW + "\n", StandardCharsets.UTF_8);
        HistoryStore store = HistoryStore.at(file);
        assertEquals(2, store.save(game(Difficulty.MEDIUM, "Maya", "Omar")).gameId());
        assertEquals(2, store.load().size());
        assertEquals(HistoryStore.HEADER, Files.readAllLines(file).get(0));   // the existing header is kept as it is
    }
    @Test void namesWithCommasQuotesHebrewAndArabicSurviveTheRoundTrip() {
        HistoryStore store = HistoryStore.at(dir.resolve("h.csv"));
        store.save(game(Difficulty.EASY, "שאדי", "محمد", "Smith, Jr.", "The \"Rhino\""));
        assertEquals(List.of("שאדי", "محمد", "Smith, Jr.", "The \"Rhino\""), store.load().get(0).placings());
    }
    @Test void aBrokenLineIsSkippedAndTheRestIsKept() throws Exception {
        Path file = dir.resolve("h.csv");
        Files.writeString(file, HistoryStore.HEADER + "\n" + TEMPLATE_ROW + "\nthis is not a game\n"
            + "3,easy,01/12/2026;09:00:00,A,B,,,00:10:00\n", StandardCharsets.UTF_8);
        HistoryStore store = HistoryStore.at(file);
        assertEquals(List.of(1, 3), store.load().stream().map(GameRecord::gameId).toList());
        assertEquals(1, store.skippedLines());
        assertEquals(4, store.save(game(Difficulty.EASY, "C", "D")).gameId());
    }
    @Test void inMemoryStoreWritesNothing() {
        HistoryStore store = HistoryStore.inMemory();
        store.save(game(Difficulty.EASY, "A", "B"));
        assertEquals(1, store.load().size());
        assertTrue(store.location().isEmpty());
    }
    @Test void aRecordComesFromTheFinalSnapshotInRankingOrder() {
        List<GameSnapshot.PlayerView> players = List.of(
            new GameSnapshot.PlayerView(0, "Maya", PlayerColor.GREEN, List.of()),
            new GameSnapshot.PlayerView(1, "Omar", PlayerColor.BLUE, List.of()),
            new GameSnapshot.PlayerView(2, "Noy", PlayerColor.RED, List.of()));
        GameSnapshot end = new GameSnapshot(null, players, 0, TurnPhase.FINISHED, 6, 0, 0, List.of(), 754, "", List.of(2, 0, 1));
        GameRecord g = GameRecord.of(end, Difficulty.MEDIUM, LocalDateTime.of(2026, 12, 3, 13, 0, 0));
        assertEquals(List.of("Noy", "Maya", "Omar"), g.placings());
        assertEquals("1,medium,03/12/2026;13:00:00,Noy,Maya,Omar,,00:12:34", HistoryStore.format(g));
        GameSnapshot playing = new GameSnapshot(null, players, 0, TurnPhase.READY_TO_ROLL, 6, 0, 0, List.of(), 754, "", List.of());
        assertThrows(IllegalArgumentException.class, () -> GameRecord.of(playing, Difficulty.MEDIUM, LocalDateTime.now()));
    }
    @Test void badRecordsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> game(Difficulty.EASY, "Solo"));
        assertThrows(IllegalArgumentException.class, () -> HistoryStore.parse("1,impossible,19/10/2026;12:01:00,A,B,,,00:01:00"));
        assertThrows(IllegalArgumentException.class, () -> HistoryStore.parse("1,easy,19/10/2026;12:01:00,A,B,,,00:61:00"));
    }
}
