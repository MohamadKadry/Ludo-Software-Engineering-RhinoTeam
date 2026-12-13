# Iteration 3 – Shadi's tests (T104, T105, T106)

Developer: **Shadi** · Class under test: `Model.TurnManager` · Test class: `src/test/java/Model/TurnManagerTest.java`

---

## White-box tests (T104)

### WB-S1 – A roll where no piece can move

**Short description:** After the roll, if no piece of the current player can move, the turn passes, unless the step die showed 6 (or an earlier 6 is still waiting after the surprise UltraBoost roll).

**Code tested** (`TurnManager.roll()`, lines 92–101):

```java
/*1*/ if (available.isEmpty()) {
/*2*/     boolean again = result == 6 || (bonus && sixPendingAfterBonus);
          inBonusRoll = false;
/*3*/     if (!again)
/*4*/         advance();
/*5*/     return accept(what + ": no piece can move. " + (again ? "... another roll." : nextPrompt()));
      }
/*6*/ phase = TurnPhase.AWAITING_SELECTION;
      return accept(what + ". Choose a highlighted piece or its button.");
```

Logical operations: `isEmpty`, `==`, `||`, `&&`, `!` (5).

**Control-flow graph:** `docs/iteration3/WB-S1-cfg.png`
Nodes 1–6 as numbered in the code. Edges: (1,2) T, (1,6) F, (2,3), (3,4) T, (3,5) F, (4,5).

**Coverage type:** branch coverage. This case covers branches (1,2) True and (3,4) True; with node 2 it also evaluates `result == 6` = false and `bonus` = false.

**Test case**

| Input | Expected output | Path |
|---|---|---|
| Easy game, 2 players (Green, Blue), Green to play, all Green pieces in the castle, standard die returns 4, no bonus roll pending (`bonus = false`, `sixPendingAfterBonus = false`) | Roll accepted; message contains "no piece can move"; current player becomes Blue (index 1); phase READY_TO_ROLL | 1 → 2 → 3 → 4 → 5 |

Automated as **TM-01** `noPieceCanMoveWithOneToFivePassesTheTurn` – Pass.

---

### WB-S2 – Skipping players who lost their turn

**Short description:** When the turn passes, every next player who lost a turn on a surprise is skipped once, and is then removed from the lost-turn list.

**Code tested** (`TurnManager.advance()`, lines 241–249):

```java
/*1*/ state.advancePlayer(); sixes = 0; available = List.of(); phase = TurnPhase.READY_TO_ROLL;
      StringBuilder skipped = new StringBuilder();
/*2*/ while (!state.finished() && losesNextTurn.remove(state.currentPlayerIndex())) {
/*3*/     skipped.append(state.currentPlayer().name()).append(" loses this turn. ");
          state.advancePlayer();
      }
/*4*/ skippedNote = skipped.toString();
```

Logical operations: `!`, `&&`, `remove` (3).

**Control-flow graph:** `docs/iteration3/WB-S2-cfg.png`
Edges: (1,2), (2,3) T, (3,2), (2,4) F.

**Coverage type:** branch coverage – 100 % (both outcomes of the loop decision at node 2: (2,3) and (2,4)).

**Test case**

| Input | Expected output | Path |
|---|---|---|
| Easy game, 3 players in order Green, Yellow, Blue; Yellow (index 1) is on the lost-turn list; Green rolls 2 with all pieces in the castle (so `advance()` is called) | Current player is Blue (index 2); message contains "Yellow loses this turn"; lost-turn list is empty; after Blue and Green roll, Yellow plays again (skipped only once) | 1 → 2 → 3 → 2 → 4 |

Automated as **TM-08** `lostTurnIsSkippedOnceWithThreePlayers` – Pass.

---

## Black-box tests (T105)

### BB-S1 – The 6 rule

**Short description:** A 6 gives another roll; a third 6 in a row is cancelled and the turn passes.

**Requirement (Requirements V2, page 5, "The 6 rule"):** A player who rolls 6 gets an extra turn. They may use the 6 to bring a new piece onto the route or to move a piece already on it, and then roll again. In the rare case of rolling 6 three times in a row, the third roll is cancelled and the turn passes to the next player.

**Equivalence classes**

| Input | Valid classes | Invalid classes |
|---|---|---|
| Step die value *v* | EC1: 1 ≤ v ≤ 5 (no extra roll) · EC2: v = 6 (extra roll) | EC5: v < 1 · EC6: v > 6 |
| 6s already rolled in this turn *c* | EC3: c ∈ {0, 1} (this 6 counts) · EC4: c = 2 (this 6 is the third) | EC7: c < 0 · EC8: c > 2 (cannot happen) |

**Test case**

| Input | Class of each value | Expected output |
|---|---|---|
| Easy game, Green and Blue. Green already rolled 6 (piece out) and 6 (piece moved), so c = 2. Green rolls v = 6 | v = 6 → EC2; c = 2 → EC4 | The roll is cancelled ("third consecutive 6"); the turn passes to Blue; six count reset to 0; Green's earlier moves stay |

Automated as **TM-04** `thirdConsecutiveSixIsCancelled` – Pass. (Other classes: EC1 in TM-01/TM-05, EC2+EC3 in TM-03, EC6 in TM-07.)

---

### BB-S2 – Surprise "lose the next turn"

**Short description:** Landing on a surprise square with the "lose next turn" outcome makes the player miss their next turn; if the move was made with a 6, the player loses only the 6's extra roll.

**Requirement (Requirements V2, page 3, surprise outcomes, plus the teacher's answer on the course forum, 5 Dec 2026):** With 30 % probability the player loses the next turn. If the player reached the surprise square with a 6, only the extra roll from the 6 is lost and the player's next turn is played normally.

**Equivalence classes**

| Input | Valid classes | Invalid classes |
|---|---|---|
| Surprise outcome *o* | EC1: o = LOSE_NEXT_TURN · EC2: o = any of the other five outcomes | EC5: no outcome / unknown outcome |
| Roll that reached the square *r* | EC3: r = 6 · EC4: 1 ≤ r ≤ 5 | EC6: r outside 1–6 |

**Test case**

| Input | Class of each value | Expected output |
|---|---|---|
| Test board with a surprise square, Green and Blue. Green piece 6 squares before a surprise square; Green rolls 6; the surprise die gives LOSE_NEXT_TURN; then Blue rolls 1 and moves | o → EC1; r = 6 → EC3 | No extra roll for Green (turn passes to Blue); Green is not on the lost-turn list; after Blue's move Green plays its turn normally |

Automated as **TM-09** `loseNextTurnAfterSixCostsOnlyTheExtraRoll` – Pass.

---

## Unit tests – `TurnManagerTest` (T106)

Run: JUnit 5.10.2 console launcher, OpenJDK 21 (compiled with `--release 19`), 13 Dec 2026. Full suite: 279 tests, 0 failed (after the rule fixes on `iteration3/rules-fixes`).

| Test ID | Description | Expected Value | Actual Value | Result | Developer |
|---|---|---|---|---|---|
| TM-01 | Roll of 4, all pieces in castle (WB-S1) | Turn passes to player 1 | Player 1, "no piece can move" | Pass | Shadi |
| TM-02 | Roll of 6, no piece can move | Same player rolls again, READY_TO_ROLL | Player 0, "The 6 still grants another roll" | Pass | Shadi |
| TM-03 | 6 releases a piece | Piece on progress 0, same player, sixes = 1 | Progress 0, player 0, sixes 1 | Pass | Shadi |
| TM-04 | Third consecutive 6 (BB-S1) | Roll cancelled, player 1, sixes 0, earlier move kept | As expected | Pass | Shadi |
| TM-05 | A non-6 resets the six count | Count = 2 after two new 6s | 2 | Pass | Shadi |
| TM-06 | Select before roll / roll twice / other player's piece | All refused, phase AWAITING_SELECTION | Refused, phase unchanged | Pass | Shadi |
| TM-07 | Die returns 7 | Refused, same player, READY_TO_ROLL | Refused, unchanged | Pass | Shadi |
| TM-08 | Lost turn skipped once, 3 players (WB-S2) | Blue plays, list empty, Yellow plays next round | As expected | Pass | Shadi |
| TM-09 | Lose next turn after a 6 (BB-S2) | Turn passes; Green loses only the extra roll and plays next turn | As expected | Pass | Shadi |
| TM-10 | Surprise extra turn with a 6 already rolled twice | UltraBoost roll, not cancelled as a third 6 | ULTRABOOST, no "third" | Pass | Shadi |
| TM-11 | 6 on the UltraBoost extra turn | Another roll with the level's Boost dice | Player 0, dice BOOST | Pass | Shadi |
| TM-12 | Question square blocks rolling | Roll refused until answered; right Medium answer +2 | Refused; +2; next player | Pass | Shadi |
| TM-13 | Finished player skipped | Blue plays after Green | Player 2 | Pass | Shadi |
| TM-14 | Last piece home ends the match | "Match complete", ranking [0, 1], no more rolls | As expected | Pass | Shadi |
