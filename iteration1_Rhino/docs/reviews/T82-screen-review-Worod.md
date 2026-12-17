# T82 — Screen review against Project V2

**Reviewer:** Worod  **Date:** 17 Dec 2026  **Branch:** `iteration3/worod`
**Fixed in:** T87 (`04cc7d5`, test updates `aaf7c53`, same-name check)

## Scope
Setup screen, board (game screen), question window and its feedback, end of match (winner / ranking),
game history screen and question management (admin) screen.
Each screen was opened in the running game and compared with the expected flow in Project V2 and
the team SRS (`SRS_Rhino`, FR-UI-01 – FR-UI-03, FR-SET-01 – FR-SET-03).

## Findings

| # | Screen | Finding | Severity | Status | Fix / where |
|---|---|---|---|---|---|
| 1 | Question window | A long feedback message ("Wrong. …" with the effect explanation) was cut off at the end of one line, so the player could not read the whole explanation. | Medium | **Fixed (T87)** | Feedback is now a read-only `JTextArea` with line wrap (3 rows, scroll if needed). `View/QuestionPanel.java` |
| 2 | Question window | After a new question opened, the feedback kept the colour of the previous result (green/red) on "Select one answer." | Low | **Fixed (T87)** | Colour is reset to the normal text colour in `showQuestion`. `View/QuestionPanel.java` |
| 3 | Admin | "Log out" left question management at once, with no confirmation, unlike "Delete", which asks first. A mis-click closed the admin session. | Medium | **Fixed (T87)** | "Log out" now asks with the same confirm dialog as Delete (`MainWindow.choose`). `View/AdminPanel.java` |
| 4 | Admin, History | The "Log out" and "Main menu" buttons were narrow, so their text was squeezed. | Low | **Fixed (T87)** | Wider preferred size for both buttons. `View/AdminPanel.java`, `View/HistoryPanel.java` |
| 5 | Setup | With 2 players, Player 2 picks Blue; when the count is then changed to 3, **Player 2 loses Blue** and gets Yellow, because the new Player 3 starts with Blue by default and the rows are re-checked in order. The player who already chose keeps losing the colour instead of the new player. | Medium | **Open** (found while designing WB-W2, see `iteration3/Worod-tests.md`) | Suggested fix: in `SetupPanel.updateEnabledRows()`, give a newly enabled seat a free colour first, so seats that were already active keep their choice. |
| 6 | Setup | Two players could start a game with the same name (also "Worod" and " worod "). In the history the ranking then shows the same name twice, so it is not clear who won (V2 p. 6, 2.5; edge cases, V2 p. 7). | Medium | **Fixed (T87)**, agreed with the team | `GameFactory.create` rejects a name already used by an earlier player (case and outer spaces ignored): "Player N has the same name as Player M. Each player needs a different name." The setup screen marks seat N. Test `ModelTest.rejectsTheSameNameTwiceIgnoringCaseAndSpaces`; the old test that allowed duplicate nicknames was replaced. |
| 7 | Admin | When a level had only 10 questions, Delete first asked "Delete question #N?" and only then showed the refusal as a small line at the bottom right, easy to miss. | Low | **Fixed (T87)** | Delete now checks the level first and opens a "Cannot delete" window (same dialog style as Delete/Log out) with the reason and an OK button. The rule itself stays in the Model (`QuestionCatalog.MINIMUM_PER_LEVEL`). `View/AdminPanel.java` |

## Screens with no new defect
- **Board:** routes, pieces, square types, current player, elapsed time and dice are shown (FR-UI-03).
- **End of match:** winner and ranking are shown and the game is saved to history.

## Tests
- `QuestionUiTest` and `AdminUiTest` updated for findings 1 and 3 (feedback is read from a text area; the logout confirm is answered).
- `ModelTest.rejectsTheSameNameTwiceIgnoringCaseAndSpaces` added for finding 6.
- Note for the team: `QuestionUiTest` (a full Hard game through the question window) sometimes does not finish (about 1 run in 4, also on `main`), so it is a timing problem in that test, not in these changes.
- Full suite with a display: **294 tests, 0 failed** (17 Dec 2026).

## Decision
Findings 1–4, 6 and 7 fixed in T87. Finding 5 is open and handed to the team for Iteration 3 / 4.
