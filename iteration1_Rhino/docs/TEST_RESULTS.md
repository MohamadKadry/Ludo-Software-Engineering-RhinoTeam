# Iteration 1 verification

Recorded 9 November 2026. Executed by the coding assistant on Mohamad's Windows computer. These are implementation checks, not claims of independent teammate review.

## Environment and build

- Windows, Eclipse Temurin OpenJDK 19.0.2+7, `javac 19.0.2`, UTF-8, Java release 19.
- Runnable root JAR with manifest entry `Controller.Main`.
- No production dependencies outside the Java desktop runtime.
- Final integrated command: `build.ps1 -Test -GuiTest` with `JAVA_HOME` set to the local JDK.
- Result: **46 tests found, 46 started, 46 successful, 0 failed or skipped**.
- Submission ZIP extracted into a clean folder whose path contains spaces; its own `build.ps1 -Test -GuiTest` also passed all 46 tests. All 38 production class/resource entries in the rebuilt JAR matched the delivered JAR byte for byte. ZIP integrity, manifest entry point, original CSV bytes and exclusion of test-only launchers were checked.

## Automated checks

| Area | Checks |
|---|---|
| Setup | 2/3/4 players, four castle pieces, entry-order turn sequence, blank/Unicode-whitespace names, duplicate colors, unsupported difficulty, null/invalid inputs. Unicode names and duplicate display names are supported; color distinguishes players. |
| Board | 52 unique connected shared cells; source-diagram start/arrow coordinates; six disjoint home cells per color; explicit Regular/Home types; four eligible random protections across 200 seeded boards; immutable exposed collections. |
| Movement | Release only on 6, release consumes the move, alternative on-route move, ownership/piece validation, shared-route limits, no extra lap, no accidental capture/block behavior. |
| Turns | Player-order wrap, usable/unusable 1–5, first/second six bonuses, third-six cancellation retaining earlier moves, unusable-six bonus, six-count resets, rejection of premature rolls and invalid/double selections. |
| Clock and die | Injected monotonic clock boundaries and formatting, invalid injected die values, 10,000 generated rolls within 1–6. Code uses `nextInt(6) + 1`; a sample does not prove statistical fairness. |
| State robustness | 20 seeded runs of 500 events each check positions, ownership, available choices and phase invariants. |
| Controller + Swing | Four tests on Swing's event thread: inline setup error, scripted turns and selection, unsupported difficulty and clock display, inactive player-field disabling. No OS-input simulation is used by these tests. |

Counts: 42 model tests and four controller/Swing tests, including expanded parameterized test cases.

## Manual desktop checks

- Launched the production JAR outside an IDE.
- Home to setup navigation; blank-name inline error; four-player match; Hebrew player name accepted and displayed.
- Board and castle pieces visible; game clock updates; unusable rolls pass through the players.
- Separate test-only launcher with fixed rolls: 6 highlights castle pieces and locks reroll; board click releases piece 1 onto the green start; bonus roll 3 makes only that on-route piece eligible; piece-button selection advances it three cells and passes play to Worod.
- Fixed a sidebar alignment defect found during manual checks, then repeated the complete automated suite and the deterministic release/move flow. The ordinary player name and color now fit visibly.

The deterministic launcher only replaces the die through the same controller constructor used by tests. It is not in the production JAR and is not evidence of randomness in a live production roll.

## Still required from the team

| Check | Status |
|---|---|
| Mohamad reviews Shadi's dice, turns and controls (T13) | Pending actual teammate review |
| Worod reviews Ayat's board and selection (T14) | Pending actual teammate review |
| Ayat reviews Mohamad's setup/model/movement (T15) | Pending actual teammate review |
| Shadi reviews Worod's setup/navigation/status (T16) | Pending actual teammate review |
| Same release JAR on a second physical computer, outside an IDE | Pending; record tester, OS, Java version, date, scenario and result |
| Product Owner acceptance and actual Scrum effort/status entries | Pending team confirmation |
| Optional Maven build | Not executed; use the verified PowerShell build |

Repeated builds or processes on this computer do not count as a second computer. Later-iteration gameplay is outside these passing results.
