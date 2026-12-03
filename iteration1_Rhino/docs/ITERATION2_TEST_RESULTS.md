# Iteration 2 verification (T55, T68)

Recorded 3 December 2026 on branch `feature/shadi-finish` (dice, Rules V2, surprises, questions during play,
game history, question management, Observer). Build target: Java release 19.

## Automated suite

- Command: `build.ps1 -Test -GuiTest` (Windows) / JUnit 5 console with a virtual display (Linux).
- Result: **237 tests, 0 failed, 0 skipped.** Iteration 1 tests (ModelTest 46, ControllerUiTest 4, view tests) still pass unchanged.

| Area | Test classes | Tests |
|---|---|---|
| Dice (Strategy), Boost / UltraBoost, castle exit, home path | BoostDiceTest, BoostDiceUiTest | 35 |
| Rules V2 (Easy starts, Hard arrows, question effect) | RulesV2Test, AyatIteration2Test | 11 |
| Surprise squares (10/10/10/30/30/10 %) and effects | SurpriseTest | 23 |
| Questions during play: level, wait, right/wrong effect once, sixes, Double Block, finish | QuestionFlowTest, QuestionUiTest | 8 |
| Observer: every move published once to every listener | ObserverTest | 2 |
| Game history CSV (course template) and screen | HistoryStoreTest, HistoryUiTest | 14 |
| Question management, password, lockout, encryption, Proxy | AdminSecurityTest, AdminUiTest | 13 |
| Board drawing and hover | BoardPanelTest | 6 |

## Integrated scenarios (T68)

Random full games driven through `TurnManager` with the real dice, surprises and questions (random answers):

| Levels | Players | Games | Ended with full ranking | Questions answered | Right answers |
|---|---|---|---|---|---|
| Easy, Medium, Hard (120 each) | 2, 3 and 4 | 360 | 360 | 3,827 | 935 |

Average 772 actions per game, longest 2,020. Every state was checked: piece positions always inside the board,
a selectable piece whenever selection was asked, the turn always moving on. Answer effects are applied once and
never ask a second question (V2 gives no chaining rule; this avoids endless chains).

A full Hard game was also played through the real question window (`QuestionUiTest`): answer, see the result,
press Continue, until the match ended.

## Manual checks on Windows (Shadi)

Windows 11, JDK 23, release JAR started by double-click outside an IDE (3 Dec 2026): home screen; Game history
(empty state, file location `data\history.csv` next to the JAR); setup; a 2-player Hard game with UltraBoost dice,
pieces leaving the castle and moving round the board. Earlier builds of the same branches were also checked by hand:
setup with Hebrew/Arabic names and duplicate colours, Medium game, question management login.
The question window was checked through the automated window test above (no question square was reached by hand).

Still needed: the same JAR on a second team member's computer (T70).

Environment for the automated run: Linux, openjdk version 21.0.13.0.3 2026-10-24, compiled with `--release 19`, JUnit 5.10 console.
