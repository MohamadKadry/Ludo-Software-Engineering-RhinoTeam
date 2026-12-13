package Model;

import View.GameSounds;
import View.Sounds;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static Model.TurnManagerTest.*;

/** Which sound plays after each game step (sound effects added in Iteration 3). */
class GameSoundsTest {

    /** Runs the steps and returns the sound picked after each one. */
    static List<Sounds.Effect> sounds(TurnManager t, Runnable... steps) {
        List<Sounds.Effect> heard = new ArrayList<>();
        GameSounds observer = new GameSounds(heard::add);
        observer.onGameStateChanged(t.snapshot());
        for (Runnable step : steps) {
            int before = heard.size();
            step.run();
            observer.onGameStateChanged(t.snapshot());
            if (heard.size() == before) heard.add(null);
        }
        return heard;
    }

    @Test void rollingPlaysTheDiceAndMovingPlaysTheMove() {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.BLUE);
        TurnManager t = turns(s, 6);
        assertEquals(java.util.Arrays.asList(Sounds.Effect.DICE, Sounds.Effect.MOVE), sounds(t, t::roll, () -> t.selectPiece(0, 0)));
    }

    @Test void knockingAnOpponentBackPlaysTheCapture() {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.BLUE);
        piece(s, 0, 0).setProgress(5);
        Square square = s.board().sharedPath(PlayerColor.GREEN).get(8);
        // put Blue's piece on the square Green reaches with a 3
        piece(s, 1, 0).setProgress(s.board().sharedPath(PlayerColor.BLUE).indexOf(square));
        TurnManager t = turns(s, 3);
        List<Sounds.Effect> heard = sounds(t, t::roll, () -> t.selectPiece(0, 0));
        assertTrue(piece(s, 1, 0).inCastle(), "precondition: Blue was captured");
        assertEquals(Sounds.Effect.CAPTURE, heard.get(1));
    }

    @Test void aSurpriseSquarePlaysTheSurprise() {
        SurpriseTest.Scene s = new SurpriseTest.Scene();
        TurnManager t = s.turns(SurpriseOutcome.LOSE_NEXT_TURN, 1, 3, 1);
        assertEquals(Sounds.Effect.SURPRISE, sounds(t, t::roll, () -> t.selectPiece(0, 0)).get(1));
    }

    @Test void aQuestionThenARightOrWrongAnswer() {
        QuestionFlowTest.Scene right = new QuestionFlowTest.Scene(Difficulty.MEDIUM);
        TurnManager t = right.turns(3, 1);
        List<Sounds.Effect> heard = sounds(t, t::roll, () -> t.selectPiece(0, 0),
            () -> t.answer(t.snapshot().question().id(), t.snapshot().question().correctIndex()));
        assertEquals(List.of(Sounds.Effect.DICE, Sounds.Effect.QUESTION, Sounds.Effect.RIGHT), heard);

        QuestionFlowTest.Scene wrong = new QuestionFlowTest.Scene(Difficulty.MEDIUM);
        TurnManager w = wrong.turns(3, 1);
        heard = sounds(w, w::roll, () -> w.selectPiece(0, 0),
            () -> w.answer(w.snapshot().question().id(), QuestionFlowTest.wrong(w.snapshot().question())));
        assertEquals(Sounds.Effect.WRONG, heard.get(2));
    }

    @Test void theLastPieceHomePlaysTheWin() {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.BLUE);
        int finish = s.board().finishProgress(PlayerColor.GREEN);
        for (int k = 1; k < 4; k++) piece(s, 0, k).setProgress(finish);
        piece(s, 0, 0).setProgress(finish - 3);
        TurnManager t = turns(s, 3);
        assertEquals(Sounds.Effect.WIN, sounds(t, t::roll, () -> t.selectPiece(0, 0)).get(1));
    }

    @Test void aRefusedActionAndANewGameAreSilent() {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.BLUE);
        TurnManager t = turns(s, 6);
        assertNull(sounds(t, () -> t.selectPiece(0, 0)).get(0), "selecting before rolling changes nothing");
        TurnManager other = turns(easy(PlayerColor.GREEN, PlayerColor.BLUE), 6);
        assertNull(GameSounds.pick(t.snapshot(), other.snapshot()), "a different board means a new game");
    }

    @Test void mutedOrSilentSoundsNeverFail() {
        Sounds silent = Sounds.silent();
        for (Sounds.Effect e : Sounds.Effect.values()) silent.play(e);
        Sounds real = Sounds.system();
        real.setMuted(true);
        assertTrue(real.muted());
        for (Sounds.Effect e : Sounds.Effect.values()) {
            real.play(e);
            assertTrue(Sounds.render(e).length > 4000, e + " has sound data");
        }
    }
}
