# Iteration 3 – White-box tests (T101) – Worod

Feature under test: **game setup screen** (`View.SetupPanel`, branch `iteration3/worod`)

---

## White-box test 1

**i. Test ID:** WB-W1

**ii. Short description:**
When the setup data is invalid, `showError` writes the error message at the bottom of the setup screen. If the message names a player ("Player N …") and N is between 1 and 4, it also marks that player's row as invalid and moves the keyboard focus to that player's name field.

**iii. Code tested:** `SetupPanel.showError(String message)`, lines 313–322 (node numbers in `/* */`)

```java
private static final Pattern PLAYER = Pattern.compile("Player (\\d)");

public void showError(String message) {
/*1*/ Theme.setText(error, message, Fonts.Weight.MEDIUM, 14f);
      error.setForeground(ERROR_SOFT);
      error.setToolTipText(message);
/*2*/ Matcher m = PLAYER.matcher(message == null
/*3*/                             ? ""
/*4*/                             : message);
/*5*/ if (m.find()) {
/*6*/     int seat = Integer.parseInt(m.group(1)) - 1;
/*7*/     if (seat >= 0 && seat < 4) {
/*8*/         markSeat(seat, message);
              names.get(seat).requestFocusInWindow();
          }
      }
/*9*/ }
```

Logical operations: `message == null`, `m.find()`, `seat >= 0`, `&&`, `seat < 4` (5).

**iv. Control-flow graph:** `WB-W1-cfg.png` (the path of the test case is drawn in bold)

| Node | Meaning |
|---|---|
| 1 | Show the message in the footer |
| 2 | Decision: `message == null`? |
| 3 | Use `""` |
| 4 | Use `message` |
| 5 | Decision: does the message contain "Player" + digit? |
| 6 | `seat = digit − 1` |
| 7 | Decision: `seat >= 0 && seat < 4`? |
| 8 | Mark the seat as invalid and focus its name field |
| 9 | End |

Edges (11): (1,2), (2,3) T, (2,4) F, (3,5), (4,5), (5,6) T, (5,9) F, (6,7), (7,8) T, (7,9) F, (8,9).
Cyclomatic complexity: V(G) = 3 decisions + 1 = **4**.

**v. Coverage type:** **Branch (edge) coverage.**
Edges covered by this test: **(1,2), (2,4) F, (4,5), (5,6) T, (6,7), (7,8) T, (8,9)**, which is 7 of 11 edges.
Not covered by this test: (2,3), (3,5), (5,9), (7,9).

**vi. Test case**

1. **Input:** The setup screen is open with 2 players. The method is called with
   `showError("Player 2 needs a name. Spaces alone are not a name.")`
   (the real message the game gives when Player 2's name is empty).
2. **Expected output:**
   - The footer error label shows `Player 2 needs a name. Spaces alone are not a name.`
   - Player 2's row error label is visible and shows the same message, and Player 2's name field is underlined as invalid.
   - The keyboard focus moves to Player 2's name field.
   - Player 1's row error label stays hidden.
3. **Path in the graph:** **1 → 2 → 4 → 5 → 6 → 7 → 8 → 9**
   Edges chosen by this input: (1,2), (2,4) F because the message is not null, (4,5), (5,6) T because "Player 2" is found, (6,7) with seat = 1, (7,8) T because 0 ≤ 1 < 4, (8,9).

Actual result when run (15/12/2026): as expected – **Pass**.

**vii. Developer:** Worod

---

## White-box test 2

**i. Test ID:** WB-W2

**ii. Short description:**
Each player must have a different colour. `isFree` checks whether a colour is still free for a given seat: it goes over the active players, skips the asking seat, and returns `false` as soon as another active player already has that colour; otherwise it returns `true`.

**iii. Code tested:** `SetupPanel.isFree(PlayerColor color, int seat)`, lines 255–259 (node numbers in `/* */`)

```java
private boolean isFree(PlayerColor color, int seat) {
/*1*/ int n = (Integer) count.getSelectedItem();       // also j = 0
/*2*/ for (int j = 0; j < n; j++)                       // 2 = test j < n, 5 = j++
/*3*/     if (j != seat && chosen[j] == color)
/*4*/         return false;
/*6*/ return true;
}
```

Logical operations: `j < n`, `j != seat`, `&&`, `chosen[j] == color` (4).

**iv. Control-flow graph:** `WB-W2-cfg.png` (the path of the test case is drawn in bold)

| Node | Meaning |
|---|---|
| 1 | Read the number of players `n`, start with `j = 0` |
| 2 | Decision: `j < n`? |
| 3 | Decision: `j != seat && chosen[j] == color`? |
| 4 | `return false` (colour taken) – end |
| 5 | `j++` (next player) |
| 6 | `return true` (colour free) – end |

Edges (6): (1,2), (2,3) T, (2,6) F, (3,4) T, (3,5) F, (5,2).
Cyclomatic complexity: V(G) = 2 decisions + 1 = **3**.

**v. Coverage type:** **Branch (edge) coverage.**
Edges covered by this test: **(1,2), (2,3) T, (3,5) F, (5,2), (3,4) T**, which is 5 of 6 edges.
Not covered by this test: (2,6).

**vi. Test case**

1. **Input:** The number of players is 3. The chosen colours are:
   - Player 1 (seat 0): Green
   - Player 2 (seat 1): Blue
   - Player 3 (seat 2): Blue
   - Player 4 (seat 3, not active): Red

   The method is called as `isFree(BLUE, 2)`, which asks: "Is Blue free for Player 3?"
2. **Expected output:** `false`, because Blue is already taken by Player 2.
3. **Path in the graph:** **1 → 2 → 3 → 5 → 2 → 3 → 4**
   Edges chosen by this input:
   - (1,2): n = 3, j = 0.
   - (2,3) T: 0 < 3.
   - (3,5) F: j = 0 is Green, which is not Blue.
   - (5,2): j = 1.
   - (2,3) T: 1 < 3.
   - (3,4) T: j = 1 is not seat 2 and is Blue, so the method returns false.

Actual result when run (15/12/2026): `false` – **Pass**.

**vii. Developer:** Worod
