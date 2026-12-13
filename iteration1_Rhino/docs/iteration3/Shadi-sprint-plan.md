# Iteration 3 – sprint plan, checks and status (Shadi, Scrum master)

Deadline: **Sunday 20 Dec 2026, 23:59**. Base: `main` at b11b197 (PR #13 merged).

## T80 – Plan, owners and checkpoints

| Checkpoint | Date | What must be in `main` |
|---|---|---|
| CP1 – Database | Tue 15 Dec | Ayat's SQLite question repository (T84), passing `QuestionRepositoryContract` |
| CP2 – Tests in code | Thu 17 Dec | Each student's ≥10 JUnit tests; 2 white-box + 2 black-box designs sent to Shadi |
| CP3 – Freeze | Fri 18 Dec 20:00 | Screens and fixes done (Worod's screens reviewed – T108); no new features after this |
| CP4 – Release | Sat 19 Dec | Regression run (T113), `iteration3_Rhino` JAR from a clean folder (T115), reports compiled (T111) |
| Submit | Sun 20 Dec, before 23:59 | Four files checked and submitted (T116) |

Dependencies and blockers:

| Blocks | Waiting on | Status 13 Dec | Plan |
|---|---|---|---|
| T85, T113, T115 (database part) | Ayat – T84 SQLite repository | Not pushed yet | The controller already uses only `QuestionRepository`. Ayat's class extends `QuestionRepositoryContract`; when its 9 tests pass, it is swapped in for `QuestionCatalog` in `GameController`. The sqlite-jdbc driver must be packed inside the JAR. |
| T108 | Worod – screens and tests | Branch `iteration3/worod` has no commits yet | Review on the day her PR opens |
| T111 | Everyone – 2 WB + 2 BB + ≥10 JUnit rows | Mohamad: T97 tests pushed (206 lines); Shadi: done | Use the table format in `Shadi-tests.md` |
| Question bank to 40 | Everyone – 2–3 questions each | Shadi added #31, #32 (32/40) | Next free numbers: 33–40. Tests no longer assume 30 questions. |

## T93 – Shadi's course questions (added to `src/main/resources/data/questions.tsv`)

| # | Topic | Difficulty | Question | Choices (correct in bold) |
|---|---|---|---|---|
| 31 | Testing – regression | Medium | A bug fix changes TurnManager. Which test run best shows that the fix did not break other features? | Run only the new test for the fix · **Rerun the full existing test suite (regression testing)** · Ask a teammate to play one game · Check that the code compiles |
| 32 | Testing – white-box coverage | Hard | A white-box test of a block with 2 independent if statements (no loops) must reach 100% branch coverage. What is the minimum number of test cases? | 1 · **2** · 3 · 4 |

Why 2 for #32: one case takes both ifs as true, a second takes both as false, so all four branches are covered.

## T85 – Database-ready wiring

- `GameController` reads and edits questions only through the `QuestionRepository` interface, behind the protection proxy `SecuredQuestionRepository`, so admin authorization stays in place whatever store is used.
- New `QuestionRepositoryContract` (9 tests): built-in questions present, at least 10 per level, add/update/delete, minimum per level kept, invalid input refused, **changes survive a restart**, and **admin edits reach gameplay**.
- `QuestionCatalogContractTest` runs the contract on today's encrypted file store: 9/9 pass.
- Remaining once T84 lands: `SqliteQuestionRepositoryTest extends QuestionRepositoryContract`, switch `openCatalog()` to the SQLite store, and check the driver loads from the JAR.

## T89 – Verification of turns, surprises and history (13 Dec, on `iteration3/shadi`)

| Check | Evidence | Result |
|---|---|---|
| Six rule, third 6, skip/bonus rules | TurnManagerTest TM-01…TM-11, SurpriseTest (25) | Pass |
| Special outcomes (6 surprises) | SurpriseTest | Pass |
| Signed-in admin flow, refused without login | AdminUiTest, AdminSecurityTest | Pass |
| History and question edits after restart | HistoryStoreTest, contract `changesSurviveARestart` | Pass |
| 360 random full games (Easy/Medium/Hard × 2–4 players) | Simulation: 360/360 finished, 3,908 questions asked, longest game 2,099 steps | Pass |
| Manual run of the JAR on Windows | To do with the release JAR (T115) | Pending |

## T113 – Regression baseline (13 Dec)

Full JUnit suite on `iteration3/shadi`: **262 tests, 0 failed** (Iteration 2 had 239). New: TurnManagerTest 14, QuestionCatalogContractTest 9. Rerun after every merge into `main` and at CP4.
