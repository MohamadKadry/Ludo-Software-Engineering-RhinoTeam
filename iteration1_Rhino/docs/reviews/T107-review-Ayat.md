# T107 — Review of Ayat's database and tests (Iteration 3)

**Reviewer:** Worod  **Date:** 18 Dec 2026  **Result:** approved with comments (PR #20, merged into `main`)
**Reviewed:** `iteration3/Ayat` up to `94378a7` (T83, T84, T88, T91, T94, T98–T100), re-checked on `main` at `c1707d8`

T107 asks to check four things: the repository contract, the seeded questions, persistence and the test evidence.

## 1. Repository contract — OK
- `SqliteQuestionRepository` implements `QuestionRepository` (`findAll`, `add`, `update`, `delete`) and passes the team's
  `QuestionRepositoryContract`, so `GameController` and the admin protection proxy use it the same way as before.
- Every change goes through `QuestionCatalog`, so the rules still hold: a question must be valid, and
  **each level keeps at least 10 questions** (checked: deleting question 10 is refused with
  "Easy needs at least 10 questions, so none can be deleted. Add one first.").

## 2. Seeded questions — open (finding 2)
- On first start the database is filled from `questions.tsv` (or from an existing `questions.dat`, so admin edits are kept).
- Currently 34 questions are seeded (32 + Ayat's 2); the bank must reach 40.

## 3. Persistence — OK
- Questions are kept in `data/questions.db` (SQLite) with the content encrypted.
- Each change is one transaction with rollback on error.
- Restore now rebuilds the bank without reading it first (`SqliteQuestionRepository.restoreBuiltIn(Path)`):
  checked with a damaged row → restore works and the bank opens again with 34 questions.

## 4. Test evidence — OK, table missing (finding 3)
- Tests: `SqliteQuestionRepositoryTest`, `BoardQuestionIntegrationTest`, `QuestionBankSeedingTest`,
  `QuestionBankBlackBoxTest`, `QuestionHandlingWhiteBoxTest`.
- `main` with PRs #17, #18 and #20 together, full suite with a display: **343 tests, 0 failed**.

## Findings

| # | Finding | Severity | Status | Suggested fix | Where |
|---|---|---|---|---|---|
| 1 | "Restore built-in questions" could not repair a database with a damaged row (it read the bank before restoring). | High | **Fixed** (`restoreBuiltIn(Path)`) — re-checked 18 Dec. Small leftover: if the whole file is not a SQLite database (e.g. overwritten), restore still fails with `SQLITE_NOTADB`. | For the leftover: delete or rename the broken file and create a new database before writing the built-in questions. | `SqliteQuestionRepository.restoreBuiltIn` |
| 2 | Question numbers clash: Ayat's 2 questions are #33–34 in `questions.tsv`, while Mohamad's T90 (33–35) and Worod's T92 (36–38) are in `docs/iteration3`; only `questions.tsv` is seeded, so the bank has 34 of 40. | Medium | **Open** — Shadi will seed all 40 in one integration PR (T94). | One list in `questions.tsv` without gaps; then update `AdminSecurityTest.eachLevelKeepsAtLeastTenQuestions`, which assumes exactly 10 Easy questions. | `questions.tsv` |
| 3 | The JUnit results table (Test ID, Description, Expected Value, Actual Value, Result, Developer) for `SqliteQuestionRepositoryTest` is missing; Shadi needs it for T111. | Medium | **Open** | Add `docs/iteration3/Ayat-tests.md` with the table, like `Shadi-tests.md`. | docs |
| 4 | The restore window says "the 30 questions that ship with the game", but the game ships with 34 (40 after T94). | Low | **Open** | Use the real count (`QuestionCatalog.builtIn().size()`). | `View/AdminPanel.java` |
| 5 | `GameController.restoreQuestions`, `openCatalog`, `questionBank` and `openAdmin` are not indented like the rest of the class. | Low | **Open** | Format the file (Shift+Alt+F / Shift+Option+F). | `Controller/GameController.java` |

## Decision
**Approved with comments.** The repository, persistence and tests work (343/343). Findings 2 and 3 are needed
before the submission (40 questions, results table for T111); 1 (leftover), 4 and 5 are small.
