# Rhino — Educational Ludo, Iteration 1

Java 19 / Swing / MVC. Entry point: `Controller.Main`.

This is the integrated Easy-game increment agreed in the SDP. It is a partial release: players can set up a match, release pieces, move around the shared route and take turns. It does not yet finish a complete Ludo match.

## Run

1. Extract the complete project folder from the ZIP.
2. Use Java 19 or newer. The course baseline and tested version are JDK 19.0.2.
3. On Windows, double-click `run.cmd`. It uses `JAVA_HOME`, otherwise Java on PATH. On the original development computer it can also find the adjacent local JDK downloaded for this build.
4. Alternatively, open a terminal in this folder and run:

```text
java -jar Rhino-iteration1.jar
```

If Java is not on PATH, use its full executable path. The JAR needs no Maven, internet connection, database or IDE at runtime. The JDK itself is not included in the submission ZIP.

## Play and demonstrate

1. Choose **New game** on the home screen.
2. Choose 2–4 players. Enter a nonblank name and a different color for each active player. Select Easy.
3. Choose **Create Easy game**. The first entered player starts; each player has four pieces in the matching castle.
4. Choose **Roll die**. If a supported move exists, choose a gold-ringed piece on the board or its **Piece 1–4** button. The roll button stays disabled until that selection is resolved.
5. A 6 can release a castle piece onto its start square, or move an eligible piece already on the route. Releasing consumes the move; it does not move another six squares.
6. The first and second consecutive sixes grant another roll. A third consecutive six cancels that roll and passes the turn, retaining previous completed moves. An unusable six still grants a further roll, subject to this third-six rule.
7. An unusable 1–5 passes the turn automatically. A successful 1–5 move also passes the turn. There is no voluntary pass while a supported move exists.
8. **New game** asks before discarding the current unsaved game. The clock shows elapsed time as HH:MM:SS.

The board has 52 shared squares, four colored starts, four colored arrows, six displayed home-path squares per color, and four randomly placed protection squares on eligible ordinary route cells. A star marks protection; `#` marks a start. Protection behavior belongs to the later capture rules.

## Release boundary

Home paths are drawn, but movement into them and finishing are Iteration 2 work. This release permits progress 0–51 on the shared route and rejects a move that would leave it. It never silently starts a second lap. If no supported move remains, the normal no-move turn handling applies. With all pieces at that boundary, start a new demonstration game; this release has no win screen.

Capture, blockades, questions, additional difficulty rules, surprises, question administration and history screens are future increments. Pieces may share squares in this release. History and question-management home buttons are disabled and marked for later work. The supplied eight-column history CSV is preserved in resources without implementing history persistence yet.

## Build and test on Windows

Set `JAVA_HOME` to an installed **JDK 19** folder, not its `bin` folder. These commands affect only the current PowerShell session:

```powershell
$env:JAVA_HOME = 'C:\path\to\jdk-19.0.2'
.\build.ps1
.\build.ps1 -Test
.\build.ps1 -GuiTest
.\build.ps1 -Test -GuiTest
```

The last command runs all 46 tests. GUI tests require a graphical desktop. `-Test` alone runs the 42 model tests; `-GuiTest` alone runs the four controller/Swing integration tests. The standalone test runner is bundled, so this build needs no dependency download. Generated compilation directories stay under `build/` and are ignored by Git.

If PowerShell reports a local script-policy restriction, use an IDE configured for JDK 19 or the Maven alternative below, or ask for help with that specific message. No system security settings need to be changed by this project.

An optional `pom.xml` is supplied for IDEs and Maven: `mvn test package` compiles, runs model tests and creates `target/Rhino-iteration1.jar`. Maven itself and its dependencies are not bundled. The verified build path is `build.ps1`; Maven execution has not been verified on this computer.

## Code map

- `Model`: board topology, game creation, players/pieces, legal shared movement, die, turns, immutable view snapshots and a monotonic clock. This package has no Swing dependency.
- `View`: home/setup/game screens, board painting, legal-selection highlighting and input events. It displays snapshots and never changes a piece's position itself.
- `Controller`: creates the model, receives view actions and refreshes the display. `Main` starts Swing on its event thread.
- `src/test/java`: model rules and controller/Swing integration tests.
- `src/main/resources/data/history-template.csv`: original course template, included in the JAR.
- `tools/GuiSmokeLauncher.java`: separate deterministic manual-test launcher; excluded from the production JAR.

Read `docs/TEAM_HANDOFF.md` for the approved task split and Git workflow, and `docs/TEST_RESULTS.md` for actual checks and outstanding checks. Individual handoff notes are in `docs/handoffs/`.

## Before submission

The code and JAR have been checked on one Windows computer. Another team member must run this same JAR on a second computer and record the result. Each member must understand, review and test their assigned area, recording their actual work and AI assistance accurately. No personal GitHub commits or independent team reviews are claimed by this package.

Exercise 4 also requires the official Scrum spreadsheet, iteration report, full-system class diagram and architecture-question spreadsheet. These are separate submission artifacts; this source ZIP does not claim to complete them.
