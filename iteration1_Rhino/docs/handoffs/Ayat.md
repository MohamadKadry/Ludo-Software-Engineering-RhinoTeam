# Ayat — T04, T05, T10, T15

Read `../TEAM_HANDOFF.md`. Your files are `Cell`, `SquareType`, `Square`, `PlayerColor`, `Board`, `EasyBoardFactory`, and `BoardPanel`.

Explain the 15-by-15 display grid, 52-cell clockwise route, per-color starts and arrows, six displayed home cells per color and four random eligible protection cells. `Board.atProgress` offsets shared progress by the color's start. Regular and Home are explicit square types. Protection excludes start, arrow and home cells.

Explain how `BoardPanel` maps snapshots to piece positions, draws stacked pieces, highlights eligible choices and forwards clicks to the controller. Test both board clicks and the alternative Piece buttons. Run all tests. Independently review Mohamad's validation, initial state and release/movement boundaries. Record actual findings and fixes.
