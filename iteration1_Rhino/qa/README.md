# Automated release QA

Use this check before sharing a build. It tests the game that a player actually downloads, including its external SQLite dependency. It does not rebuild or replace the distributed JAR.

## Run it

1. Extract the full repository to a writable folder. Use Windows with an interactive desktop and a full JDK 19 (tested with Temurin 19.0.2+7). Set JAVA_HOME to the JDK folder or put its bin folder on PATH.
2. Double-click **Run-QA.cmd** in the repository root. Let the Swing windows open and close without interacting with them.
3. Read the final **PASS** or **FAIL** and open the printed `build/qa-.../summary.md` path. Each run creates an independent folder under `iteration1_Rhino`. The adjacent logs explain failures. Keep the summary when sharing results. The entire generated run folder can be discarded after the run.

For a non-pausing command use `Run-QA.cmd --ci` from the repository root. It returns zero on success. A desktop is still required. To run directly from `iteration1_Rhino`, use `java qa/ReleaseQA.java`.

## What would stop a release?

| Check | Acceptance criterion | Evidence |
| --- | --- | --- |
| Build and packaging | Fresh Java 19 classes match the shipped JAR byte for byte. Resources match, allowing LF/CRLF for text. The manifest names the expected entry point and libraries. | summary.md, compile-game.log |
| Negative control | A separate copy without SQLite JDBC must fail with a missing driver error. A different error fails QA. | missing-driver.log |
| First launch | Using only the staged runtime and probe, the main entry point opens a visible window and initializes a database with 40 questions. | startup.log |
| Regression | The full JUnit suite, including GUI tests, runs against the staged JAR. At least 408 tests must be found and all must pass. | junit.log |
| Game simulation | Each of nine combinations finishes 100 games. Every requested action must be accepted and each game must end within 30,000 actions. Final rankings contain all players exactly once. | matches.log |
| Persistence | The 40 SQLite records match the built-in bank after reopening. After each match a new history reader must recover every expected CSV record in order with no skipped rows. | matches.log |

## How to demonstrate it

Open [the recorded run](evidence/summary.md). Compare the [expected missing-driver failure](evidence/missing-driver.log) with the passing startup check. The two copies use the same game JAR. The only intentional difference in the distributed files is the omitted SQLite library. The real game files stay intact.

In a separate [stale-package experiment](evidence/stale-package.md), we appended a line to a disposable copy of the question seed file without rebuilding the JAR. QA stopped at the changed resource as expected. This experiment is separate from the standard run.

The simulator calls the game model directly. It rotates player colors, chooses legal moves using a seeded random generator and mixes correct and incorrect answers. It checks board dimensions and special-square counts, requires no questions on Easy and some on Medium and Hard, and requires all surprise types across the run. Seed ranges are printed so a failure can be reproduced. The 900 simulations are separate from the JUnit test count.

This is a repeatable sample of standard games. It cannot establish that every rule is correct, assess visual quality or replace manual play on another computer. A compiler change can also produce bytecode differences. Confirm the JDK version before rebuilding a flagged release.
