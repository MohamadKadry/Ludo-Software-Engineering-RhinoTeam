package View;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Feature: clicking an answer only marks it; the answer is sent when the player confirms. */
class QuestionConfirmTest {
    private QuestionPanel panel;
    private final List<Integer> sent = new ArrayList<>(), picked = new ArrayList<>();

    @BeforeEach void ask() {
        panel = new QuestionPanel();
        panel.setChoiceListener(picked::add);
        panel.showQuestion("2 + 2 = ?", List.of("3", "4", "5", "22"), sent::add);
    }

    private JButton answer(int i) { return (JButton) find(panel, "answer" + i); }

    static Component find(Container root, String name) {
        for (Component c : root.getComponents()) {
            if (name.equals(c.getName())) return c;
            if (c instanceof Container nested) { Component r = find(nested, name); if (r != null) return r; }
        }
        return null;
    }

    @Test void clickingAnAnswerDoesNotSendIt() {
        answer(2).doClick();
        assertTrue(sent.isEmpty(), "no result before the player confirms");
        assertTrue(panel.hasChoice());
        assertFalse(panel.isAnswered());
        assertEquals(Boolean.TRUE, answer(2).getClientProperty("rhino.selected"), "the picked answer is marked");
        assertEquals(List.of(2), picked, "the window is told an answer was picked, so it can enable Confirm");
    }

    @Test void thePlayerCanChangeTheAnswerBeforeConfirming() {
        answer(2).doClick();
        answer(1).doClick();
        assertEquals(Boolean.FALSE, answer(2).getClientProperty("rhino.selected"));
        assertEquals(Boolean.TRUE, answer(1).getClientProperty("rhino.selected"));
        panel.confirmChoice();
        assertEquals(List.of(1), sent, "the last picked answer is the one sent");
    }

    @Test void confirmingSendsOnceAndLocksTheAnswers() {
        answer(0).doClick();
        panel.confirmChoice();
        panel.confirmChoice();
        assertEquals(List.of(0), sent);
        assertTrue(panel.isAnswered());
        assertFalse(answer(3).isEnabled(), "after confirming the answers cannot be clicked");
    }

    @Test void confirmingWithoutAnAnswerDoesNothing() {
        panel.confirmChoice();
        assertTrue(sent.isEmpty());
        assertFalse(panel.hasChoice());
    }

    @Test void whenTimeRunsOutTheGivenWrongAnswerIsSentEvenIfOneWasPicked() {
        answer(1).doClick();            // picked, but never confirmed
        panel.timeUp(3);
        assertEquals(List.of(3), sent, "running out of time counts as a wrong answer");
        assertTrue(panel.isAnswered());
        assertFalse(panel.hasChoice());
        assertEquals(Boolean.FALSE, answer(1).getClientProperty("rhino.selected"), "the unconfirmed pick is cleared");
        panel.timeUp(3);
        panel.confirmChoice();
        assertEquals(List.of(3), sent, "nothing more is sent afterwards");
    }

    @Test void timeLimitsFollowTheLevel() {
        assertEquals(0, Model.Difficulty.EASY.questionSeconds(), "Easy has no question timer");
        assertEquals(60, Model.Difficulty.MEDIUM.questionSeconds());
        assertEquals(30, Model.Difficulty.HARD.questionSeconds());
    }
}
