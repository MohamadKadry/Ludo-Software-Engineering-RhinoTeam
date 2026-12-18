package View;

import Model.GameSnapshot.PlayerView;
import Model.PlayerColor;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/** The end-of-match celebration: finishing order, compliments, headline, match time and the win sound. */
class MatchCelebrationTest {
    static final List<PlayerView> PLAYERS = List.of(
        new PlayerView(0, "Worod", PlayerColor.GREEN, List.of()),
        new PlayerView(1, "Shadi", PlayerColor.YELLOW, List.of()),
        new PlayerView(2, "Ayat", PlayerColor.BLUE, List.of()),
        new PlayerView(3, "Mohamad", PlayerColor.RED, List.of()));

    /** TU-W17 */
    @Test void placesFollowTheRankingWithAComplimentForEachPlace() {
        List<MatchCelebration.Place> p = MatchCelebration.places(PLAYERS, List.of(2, 0, 3, 1));
        assertEquals(List.of("Ayat", "Worod", "Mohamad", "Shadi"), p.stream().map(MatchCelebration.Place::name).toList());
        assertEquals(List.of(1, 2, 3, 4), p.stream().map(MatchCelebration.Place::place).toList());
        assertEquals("Champion of the table!", p.get(0).compliment());
        assertEquals("Good game – the next one is yours!", p.get(3).compliment());
        assertEquals(PlayerColor.BLUE, p.get(0).color());
    }

    /** TU-W18 */
    @Test void headlineNamesTheWinner() {
        assertEquals("Ayat wins the match!", MatchCelebration.headline(MatchCelebration.places(PLAYERS, List.of(2, 0, 3, 1))));
        assertEquals("Match complete!", MatchCelebration.headline(List.of()));
    }

    /** TU-W19 */
    @Test void matchTimeIsShownAsMinutesAndSeconds() {
        assertEquals("Match time 07:05", MatchCelebration.matchTime(425));
        assertEquals("Match time 1:02:03", MatchCelebration.matchTime(3723));
    }

    /** TU-W20 */
    @Test void theWinSoundIsAFanfareFollowedByApplause() {
        int bytesPerSecond = 2 * 44_100;
        byte[] win = Sounds.render(Sounds.Effect.WIN), finish = Sounds.render(Sounds.Effect.FINISH);
        assertTrue(win.length > 3 * bytesPerSecond, "fanfare plus about 2.6 s of applause");
        assertTrue(win.length > 4 * finish.length, "much longer than the sound for one finished piece");
    }
}
