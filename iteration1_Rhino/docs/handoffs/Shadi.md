# Shadi — T06, T08, T11, T16

Read `../TEAM_HANDOFF.md`. Your primary files are `Die`, `RandomDie`, `TurnPhase`, `TurnManager`, `GameClock`, with control and clock integration in `GameController`, `GamePanel`, `MainWindow`. Coordinate edits to those shared files with Worod. You are Iteration 1 Product Owner.

Explain READY_TO_ROLL versus AWAITING_SELECTION, six-count reset rules, the bonus for an unusable six, third-six cancellation preserving earlier moves, automatic passing on an unusable 1–5, and rejection of a reroll while selection is pending. Production randomness uses `nextInt(6) + 1`; deterministic injected dice are for tests. The clock uses monotonic elapsed time; its Swing refresh never changes gameplay state.

Run all tests. Independently review Worod's setup, navigation and status. Coordinate acceptance and release packaging. Run the same release JAR on a second physical computer and record tester, OS, Java version, JAR SHA-256, steps and result. The second-computer check is still pending; do not replace it with two processes on one computer.
