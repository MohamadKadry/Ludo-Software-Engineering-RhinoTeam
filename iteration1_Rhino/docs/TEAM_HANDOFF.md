# Team handoff and ownership

This integrated implementation was prepared centrally with AI assistance. The names below describe the approved task ownership and next review responsibilities, not independently completed authorship. Members should read the code, run the tests, make any needed changes and report their real contributions.

## Iteration 1 roles

Mohamad: Scrum Master and developer. Shadi: Product Owner and developer. Worod and Ayat: developers. Everyone participates in coding review, testing and integration.

## Approved split mapped to the implemented code

| Owner | Tasks | Main implementation area |
|---|---|---|
| Mohamad | T01 MVC foundation; T03 valid game creation; T07 shared movement | `Model/GameFactory`, `GameState`, `PlayerSpec`, `Player`, `Piece`, `GameSnapshot`, `MoveResult`, `Difficulty`; `View/GameActions`; `Controller/Main`; build configuration; `Model/MovementService` |
| Worod | T02 setup UI; T09 creation/navigation connection; T12 status | `View/SetupPanel`, `MainWindow`, `Theme`, `GamePanel`; `Controller/GameController` setup/navigation methods |
| Ayat | T04 board; T05 rendering; T10 selection | `Model/Cell`, `SquareType`, `Square`, `PlayerColor`, `Board`, `EasyBoardFactory`; `View/BoardPanel` |
| Shadi | T06 die; T08 turns; T11 controls and clock | `Model/Die`, `RandomDie`, `TurnPhase`, `TurnManager`, `GameClock`; control and clock wiring in `GameController`, `GamePanel`, `MainWindow` |

All class names in the table refer to `.java` files under `src/main/java`. `GamePanel`, `GameController` and `MainWindow` contain shared integration work: Worod coordinates edits to these files with Shadi. They should not upload conflicting whole-file versions. Tests are shared: each member explains and extends checks for their own rules.

The approved estimates remain 16 task hours plus four coordination/documentation hours per person. They are planning estimates. Enter actual effort after work is performed.

| Review task | Responsible member | Review target |
|---|---|---|
| T13 | Mohamad | Shadi: die, turn handling, input locking and clock |
| T14 | Worod | Ayat: board topology, rendering and selection |
| T15 | Ayat | Mohamad: initial state, validation and movement |
| T16 | Shadi | Worod: setup, navigation and status; release packaging and two-computer execution |

## Git workflow

Repository: https://github.com/MohamadKadry/Ludo-Software-Engineering-RhinoTeam

1. Agree on one common repository baseline. Import this integrated project once, clearly identifying it as an AI-assisted initial implementation. Do not upload `build/`, a JDK, credentials or IDE caches.
2. Each member uses their own account and creates a personal branch from that same baseline, such as `iter1/mohamad`, `iter1/worod`, `iter1/ayat`, `iter1/shadi`.
3. Each member reads their handoff, runs the full project, reviews their area and performs their assigned independent review. Record concrete findings, tests and any real corrections on the personal branch. A branch alone is not evidence of contribution.
4. Commit actual changes and push the branch. Open a pull request describing what was checked or changed and its test results. Resolve shared-file edits together, then merge reviewed changes into the common branch.
5. Build and test the merged source. Freeze one release JAR and check it on the second computer. Record its SHA-256 so both machines test the same binary.

No commits, pushes, branches, pull requests, invites or repository permission changes have been made by this local implementation. Do not split one prepared codebase into artificial historical commits attributed to work that has not occurred.

## Integration contracts to explain

- `GameFactory.create(...)` validates and returns a complete initial `GameState`.
- `Board.atProgress(color, progress)` maps a player's shared progress to one board coordinate.
- `MovementService.availablePieces(...)` provides supported choices; `move(...)` validates before mutation.
- `TurnManager.roll()` and `selectPiece(...)` enforce the action phase, ownership and turn rules.
- `TurnManager.snapshot()` exposes immutable display data; the view never mutates pieces.
- `GameActions` connects UI events to the controller; the Swing timer refreshes the clock without rolling or advancing a turn.

Read the four files in `handoffs/` together before dividing further edits. Keep this one integrated source as the common reference.
