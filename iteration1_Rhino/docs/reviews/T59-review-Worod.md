# T59 — Review of Worod's interface and design pattern

**Reviewer:** Shadi  **Date:** 3 Dec 2026  **Result:** approved after fixes

## Scope
Setup screen, game screen side panel, question window (`QuestionPanel`, `MainWindow.showQuestion`),
end-of-game state, and Worod's design pattern (Observer: `GameObserver`, `GameStatePublisher`).

## Findings and fixes

| # | Finding | Severity | Fix | Where |
|---|---|---|---|---|
| 1 | The Observer classes existed but nothing used them: the controller called `window.display(...)` directly, so the pattern had no effect. | High (pattern would not count) | `GameController` now owns a `GameStatePublisher`; the window subscribes (`publisher.addObserver(window::display)`) and every move is published with `notifyObservers(...)`. | `Controller/GameController.java` |
| 2 | `answerQuestion` only printed to the console (TODO), so answering did nothing. | High | Connected to the turn logic: the answer applies the V2 effect once and the result is shown in the window. | `GameController.answerQuestion`, `TurnManager.answer` |
| 3 | The question window could be skipped if the same question came up twice (`activeQuestionId` was not cleared), leaving the game stuck. | Medium | The question is cleared whenever the window closes. | `MainWindow.showQuestion` |
| 4 | Question text was cream on white and unreadable. | Medium | Panel is transparent on the felt; text colours fixed. | `View/QuestionPanel.java` |
| 5 | After answering, the player was not told whether the answer was right. | Low | The right answer is lit, the player's choice is labelled, and the effect is explained. | `QuestionPanel.showResult` |

## Tests
- `ObserverTest` (2): every move is published once to every observer; duplicates ignored; remove works.
- `QuestionUiTest` (1): a full Hard game played through the real question window.
- Full suite: all tests pass (see `TEST_RESULTS.md`).

## Decision
Approved. Worod's Observer now meets the requirement; documentation for T49 can point to
`GameStatePublisher`, `GameObserver` and the subscription in `GameController`.
