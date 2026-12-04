# Chain of Responsibility

Mohamad Kadry · Rhino · Iteration 2 · T48

## Problem

The game needs to decide whether a piece may leave its castle, whether a roll would overshoot its finish, and whether an opposing block stops the move. The same decision must drive the highlighted pieces and the move that is actually executed.

## Implemented solution

`MovementService` sends each candidate piece to the first `MovementRules.Handler`. A handler returns a full or partial move, rejects the move, or passes the request to its successor. The linked handlers check castle release, the finish boundary and opposing blocks. The final handler accepts an unobstructed move. The chain only plans the move. `MovementService` prefers full moves across all pieces and applies capture, movement and ranking after a valid selection.

## Example

If a roll asks a piece to move four spaces and an opposing block is three spaces ahead, the block handler proposes a two-space move. If another piece can complete a legal full move, `MovementService` offers the full move. Otherwise, it offers the partial move.

## Code and verification

- `iteration1_Rhino/src/main/java/Model/MovementRules.java` contains the request, plan and linked handlers.
- `iteration1_Rhino/src/main/java/Model/MovementService.java` calls the chain during move selection and execution.
- The automated model and Swing suites cover blocked starts, partial moves, exact finishes, ranking, Boost and UltraBoost rolls, and question effects.

The chain separates the movement rules and gives them a clear order. Castle release must be resolved before the route and finish checks. Before calling the chain, `MovementService` selects the step count from the normal die or the boosted total based on the piece's position. Question effects still use their separate movement methods and share the Double Block check with the chain.

Course reference: the design-patterns practice slides, page 8, list Chain of Responsibility as a behavioral pattern.

Reference: Erich Gamma, Richard Helm, Ralph Johnson and John Vlissides, *Design Patterns: Elements of Reusable Object-Oriented Software*, Addison-Wesley, “Chain of Responsibility.” https://www.informit.com/articles/article.aspx?p=1398601
