# Design pattern — Shadi: Strategy

**Pattern:** Strategy (GoF, behavioural). Learned in the course; no staff approval needed.
**Task:** T51 (with T44/T45 — Boost and UltraBoost dice).

## The problem

Each difficulty rolls different dice (V2, "Game dice"):

| Level | Dice | Result |
|---|---|---|
| Easy | step die 1–6 | the step value |
| Medium | step die + **Boost** die 1–3 | step × (N − 1) |
| Hard | step die + **UltraBoost** die 1–6 | step × (N − 1) |

A surprise square can also give one extra turn with the UltraBoost dice, even in a Medium game.

Without a pattern, `TurnManager` would need `if (difficulty == …)` branches in every place that rolls or shows
dice, and adding a new die would mean changing the turn logic again. The turn rules (sixes, third six, bonus
turns, surprises, questions) should not depend on *how* the dice are rolled.

## The solution

The way of rolling is one interchangeable object. `TurnManager` (the **context**) only asks its strategy to
`roll()` and gets a `DiceRoll` (step value, boost face, multiplier, boosted result). Which strategy it gets is
decided once, when the game is created.

```
            «interface»
           DiceStrategy
       + kind(): DiceKind
       + roll(): DiceRoll
       + forDifficulty(level, stepDie, boostDie)   ← picks the strategy
          ▲          ▲              ▲
          │          │              │
StandardDiceStrategy BoostDiceStrategy UltraBoostDiceStrategy
   (Easy)            (Medium)          (Hard, and the surprise extra turn)

TurnManager ──uses──▶ DiceStrategy  (context: never checks the level)
```

## Where it is in the code

| Role | Class | Location |
|---|---|---|
| Strategy interface | `DiceStrategy` | `src/main/java/Model/DiceStrategy.java` — `kind()`, `roll()` (lines 10–12); `forDifficulty(...)` (line 18) |
| Concrete strategy | `StandardDiceStrategy` | `src/main/java/Model/StandardDiceStrategy.java` — `roll()` line 10 |
| Concrete strategy | `BoostDiceStrategy` | `src/main/java/Model/BoostDiceStrategy.java` — `roll()` line 12 |
| Concrete strategy | `UltraBoostDiceStrategy` | `src/main/java/Model/UltraBoostDiceStrategy.java` — `roll()` line 12 |
| Context | `TurnManager` | `src/main/java/Model/TurnManager.java` — field `dice` (line 11); `DiceStrategy using = bonus ? bonusDice : dice;` then `using.roll()` (lines 71–74) |
| Chosen at game start | `GameController.startGame` | `src/main/java/Controller/GameController.java` — lines 73–74 (level strategy + UltraBoost strategy for the surprise extra turn) |
| Result object | `DiceRoll`, `DiceKind` | `src/main/java/Model/DiceRoll.java`, `DiceKind.java` |

## Why it helps

- **One place per rule:** each die's range and formula lives in its own class.
- **The turn logic stays the same for every level:** `TurnManager` never asks which level is being played.
- **Swapping at run time:** the surprise "extra UltraBoost turn" just uses a different strategy for one roll.
- **Testing:** tests pass fixed dice into a strategy, so every case (×0, ×2, third six, castle exit) is exact — `BoostDiceTest` (32 tests), `BoostDiceUiTest` (3).
- **Open for extension:** a new die only needs a new class and one line in `forDifficulty`.
