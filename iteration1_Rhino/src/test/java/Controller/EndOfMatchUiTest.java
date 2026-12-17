package Controller;

import Model.*;
import View.GameStatePublisher;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.*;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/** TU-W21 – the win sound must not wait for the end-of-match window to be closed. */
@Tag("gui")
class EndOfMatchUiTest {
    GameController controller;
    javax.swing.Timer closer;

    @AfterEach void close() throws Exception {
        if (closer != null) closer.stop();
        SwingUtilities.invokeAndWait(() -> { if (controller != null) controller.window().dispose(); });
    }

    @Test void theWinSoundIsHeardBeforeTheEndWindowIsClosed() throws Exception {
        List<String> heard = Collections.synchronizedList(new ArrayList<>());
        SwingUtilities.invokeAndWait(() -> {
            controller = new GameController(RandomDie::new, RandomDie::new, HistoryStore.inMemory(),
                AdminAuth.inMemory(Clock.systemUTC()), null, null);
            controller.show();
            controller.window().setAnimated(false);
            controller.startGame(List.of(new PlayerSpec("Worod", PlayerColor.GREEN), new PlayerSpec("Ayat", PlayerColor.BLUE)), Difficulty.EASY);
        });
        closer = new javax.swing.Timer(40, e -> {
            for (Window w : Window.getWindows())
                if (w instanceof JDialog d && d.isShowing()) { heard.add("end window"); d.dispose(); }
        });
        closer.start();
        SwingUtilities.invokeAndWait(() -> {
            // the same order as the game: the window first, then the sound
            GameStatePublisher publisher = new GameStatePublisher();
            publisher.addObserver(controller.window()::display);
            publisher.addObserver(s -> { if (s.finished()) heard.add("win sound"); });
            GameSnapshot s = controller.snapshot();
            publisher.notifyObservers(new GameSnapshot(s.board(), s.players(), 0, TurnPhase.FINISHED, 6, 0, 0,
                List.of(), 10, "done", List.of(1, 0)));
        });
        for (int i = 0; i < 50 && heard.size() < 2; i++) Thread.sleep(40);
        assertEquals(List.of("win sound", "end window"), heard);
    }
}
