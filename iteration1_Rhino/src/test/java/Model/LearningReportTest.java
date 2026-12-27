package Model;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LearningReportTest {
    private final Question q = new Question("17", Difficulty.HARD, "What is a unit test?",
            List.of("בדיקה", "B", "C", "D"), 0);
    private final List<LearningReport.Attempt> log = List.of(
            new LearningReport.Attempt(1, q, 2), new LearningReport.Attempt(0, q, 0),
            new LearningReport.Attempt(1, q, -1), new LearningReport.Attempt(1, q, 0));

    @Test void groupsByOwnerAndQuestionLevel() {
        var r = LearningReport.forPlayer(log, 1);
        assertEquals(3, r.total());
        assertEquals("33%", r.accuracy());
        assertEquals(1, r.timeouts());
        assertEquals(2, r.missed().size());
        assertEquals(1, r.level(Difficulty.HARD).correct());
        assertEquals(0, r.level(Difficulty.EASY).total());
        assertEquals("100%", LearningReport.forPlayer(log, 0).accuracy());
    }

    @Test void noQuestionsIsNotZeroPercent() {
        assertEquals("–", LearningReport.forPlayer(log, 2).accuracy());
    }

    @Test void resumeKeepsOriginalQuestionsWithoutPlaintext() {
        var g = SavedGameTest.sample();
        var saved = new SavedGame(g.settings(), g.boardSeed(), g.startedAt(), g.elapsed(),
                g.players(), g.ranking(), g.turn(), log);
        var data = SavedGameStore.write(saved);
        assertFalse(data.toString().contains(q.prompt()));
        assertEquals(saved, SavedGameStore.read(data));
        data.remove("learning");
        assertEquals(g, SavedGameStore.read(data));
    }
}
