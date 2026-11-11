# Worod — T02, T09, T12, T14

Read `../TEAM_HANDOFF.md`. Your primary files are `SetupPanel`, `MainWindow`, `Theme`, `GamePanel`, and setup/navigation in `GameController`.

Explain how the player count enables rows, how names/colors become `PlayerSpec` values, why validation errors stay on setup, and how the controller changes screens. `GamePanel` renders a snapshot: current player, die, status and available piece buttons. It does not change positions or decide whose turn it is.

Coordinate `GamePanel`, `MainWindow` and `GameController` changes with Shadi, who owns control/clock behavior. Run all tests and the normal setup-to-board flow. Independently review Ayat's 52-cell topology, four random eligible protections, explicit Regular/Home types, painting and click selection. Record actual findings and fixes on your branch.
