# Iteration 3 – Tests – Worod (T101 white-box, T102 black-box, T103 JUnit)

Feature under test: **game setup screen** (`View.SetupPanel`, branch `iteration3/worod`)

---

## White-box test 1

**i. Test ID:** WB-W1

**ii. Short description:**
When the setup data is invalid, `showError` writes the error message at the bottom of the setup screen. If the message names a player ("Player N …") and N is between 1 and 4, it also marks that player's row as invalid and moves the keyboard focus to that player's name field.

**iii. Code tested:** `SetupPanel.showError(String message)`, lines 327–336 (node numbers in `/* */`)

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

**iii. Code tested:** `SetupPanel.isFree(PlayerColor color, int seat)`, lines 268–272 (node numbers in `/* */`)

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

---
---

# Black-box tests (T102) – Worod

Feature under test: **creating a new game from the setup data** (number of players, names, colours, difficulty).
In a black-box test we do not look at the code. We only use the requirement: what goes in and what must come out.
Requirements are taken word for word from the team SRS (`SRS_Rhino`, IEEE 830 format).
Tested through the game-creation call `GameFactory.create(players, difficulty, random)`, which the setup screen uses when the user presses the create button. Errors are shown on the setup screen.

---

## Black-box test 1

**i. Test ID:** BB-W1

**ii. Short description:**
Check that a game cannot be created with fewer than 2 players. The game must not start, and the user must get a clear error message.

**iii. Chosen requirement (full wording):**
Source: team SRS (`SRS_Rhino`), section 3.2.1 Game Setup and Board Creation.

> **FR-SET-01:** "The system shall support 2-4 human players taking turns on one computer. Importance 3: Defines participation. [P1, P4; Q21, Q102]"
>
> Related: **FR-UI-02:** "Setup shall collect participant count, names, distinct colors and difficulty, displaying validation errors before board creation. Importance 3: Prevents invalid game setup. [P6; FR-SET-01, FR-SET-02, FR-SET-02a, FR-SET-03]"

What this means for the test: a game is created only with 2, 3 or 4 players. Any other number is rejected before the board is created, and the error "Choose between 2 and 4 players." is shown.

**iv. Equivalence classes:**

| Input | Class ID | Equivalence class | Valid / Invalid | Example value |
|---|---|---|---|---|
| Number of players | EC1 | less than 2 (0 or 1) | Invalid | 1 |
| Number of players | EC2 | 2 to 4 | Valid | 3 |
| Number of players | EC3 | more than 4 | Invalid | 5 |
| Each player's name | EC4 | not empty and not only spaces | Valid | "Worod" |
| Each player's colour | EC5 | different from the other players' colours | Valid | Green |
| Difficulty | EC6 | Easy, Medium or Hard | Valid | Easy |

**v. Test case**

1. **Input:**
   - Number of players: **1**
   - Player 1: name **"Worod"**, colour **Green**
   - Difficulty: **Easy**
2. **Expected output:**
   - The game is **not created**. The game screen does not open.
   - The message **"Choose between 2 and 4 players."** is shown.
3. **Equivalence class of each input value:**

| Input value | Belongs to |
|---|---|
| Number of players = 1 | **EC1** (invalid) |
| Name = "Worod" | EC4 (valid) |
| Colour = Green | EC5 (valid) |
| Difficulty = Easy | EC6 (valid) |

Only one input value is in an invalid class (EC1), so if the test fails we know exactly which rule is broken.

Actual result when run (16/12/2026): game not created, message "Choose between 2 and 4 players." – **Pass**.

**vi. Developer:** Worod

---

## Black-box test 2

**i. Test ID:** BB-W2

**ii. Short description:**
Check that a game cannot be created when one of the players has a name made only of spaces. The game must not start, and the message must say which player has no name.

**iii. Chosen requirement (full wording):**
Source: team SRS (`SRS_Rhino`), section 3.2.1 Game Setup and Board Creation.

> **FR-SET-02:** "The system shall require each player to enter a name or nickname; blank or whitespace-only entries shall be rejected. Importance 3: Validates player identity. [P6; T]"
>
> Related: **FR-UI-02:** "Setup shall collect participant count, names, distinct colors and difficulty, displaying validation errors before board creation."

What this means for the test: a name that is empty or made only of spaces is rejected before the board is created, and the error "Player N needs a name. Spaces alone are not a name." is shown.

**iv. Equivalence classes:**

| Input | Class ID | Equivalence class | Valid / Invalid | Example value |
|---|---|---|---|---|
| Player name | EC7 | contains at least one character that is not a space | Valid | "Shadi" |
| Player name | EC8 | empty text | Invalid | "" |
| Player name | EC9 | only spaces | Invalid | "   " |
| Number of players | EC2 | 2 to 4 | Valid | 3 |
| Each player's colour | EC5 | different from the other players' colours | Valid | Red |
| Difficulty | EC6 | Easy, Medium or Hard | Valid | Easy |

**v. Test case**

1. **Input:**
   - Number of players: **3**
   - Player 1: name **"Worod"**, colour **Green**
   - Player 2: name **"   "** (three spaces), colour **Blue**
   - Player 3: name **"Shadi"**, colour **Red**
   - Difficulty: **Easy**
2. **Expected output:**
   - The game is **not created**. The game screen does not open.
   - The message **"Player 2 needs a name. Spaces alone are not a name."** is shown.
3. **Equivalence class of each input value:**

| Input value | Belongs to |
|---|---|
| Number of players = 3 | EC2 (valid) |
| Player 1 name = "Worod" | EC7 (valid) |
| Player 2 name = "   " | **EC9** (invalid) |
| Player 3 name = "Shadi" | EC7 (valid) |
| Colours = Green, Blue, Red | EC5 (valid) |
| Difficulty = Easy | EC6 (valid) |

Only one input value is in an invalid class (EC9).

Actual result when run (16/12/2026): game not created, message "Player 2 needs a name. Spaces alone are not a name." – **Pass**.

**vi. Developer:** Worod

---
---

# JUnit unit tests (T103) – Worod

**Class under test:** `View.SetupPanel` (the game setup screen)
**Test code:** `src/test/java/View/SetupPanelTest.java` – 16 tests
**How the tests work:** each test opens a new setup screen with a fake controller (`RecordingActions`) that only records what the screen asks for. The tests click buttons and type in fields by their component names, the same way a player uses the screen. No window is opened, so the tests also run without a screen.
**Run on:** 17/12/2026 – `SetupPanelTest` 16/16 pass (with and without a screen); full project suite 315/315 pass.

| Test ID | Description | Expected value | Actual value | Result | Developer |
|---|---|---|---|---|---|
| TU-W1 | Default setup: number of players and colours | 2 players: Green, Yellow | 2 players: Green, Yellow | Pass | Worod |
| TU-W2 | Click "4" players | 4 players, 4 different colours | 4 players, 4 different colours | Pass | Worod |
| TU-W3 | Click "3" players: which name fields can be typed in | Seats 1–3 enabled, seat 4 disabled | Seats 1–3 enabled, seat 4 disabled | Pass | Worod |
| TU-W4 | Type "Worod" and "Shadi" in seats 1 and 2 | Names returned in seat order: Worod, Shadi | Worod, Shadi | Pass | Worod |
| TU-W5 | Player 2 clicks Blue (a free colour) | Player 2's colour = Blue | Blue | Pass | Worod |
| TU-W6 | Player 2 clicks Green, held by Player 1 (black-box side of WB-W2 `isFree`: the colour is not free) | The two players swap: Player 2 = Green, Player 1 = Yellow | Green; Yellow | Pass | Worod |
| TU-W7 | Player 1 changes to Red, then Player 2 picks Green | Green enabled again; Player 2 = Green | Enabled; Green | Pass | Worod |
| TU-W8 | Names Worod, Ayat; choose Hard; click "START THE GAME" | Controller gets startGame with [Worod, Ayat] and Hard | startGame, [Worod, Ayat], Hard | Pass | Worod |
| TU-W9 | `showError("Player 2 needs a name. …")` (WB-W1 path 1→2→4→5→6→7→8→9) | Footer shows the message; Player 2's seat error visible with the message; Player 1's hidden | As expected | Pass | Worod |
| TU-W10 | `showError("Choose a difficulty.")` (WB-W1 edge (5,9) False) | Footer shows the message; no seat marked | As expected | Pass | Worod |
| TU-W11 | `showError("Player 9 is not at the table.")` (WB-W1 edge (7,9) False) | No exception; no seat marked | As expected | Pass | Worod |
| TU-W12 | `showError` about Player 1, then `clearError()` | Footer empty; Player 1's seat error hidden | As expected | Pass | Worod |
| TU-W13 | Click "Main menu" on the setup screen | Controller gets mainMenu only (no game started) | mainMenu only | Pass | Worod |
| TU-W14 | Player 2 picks Blue (Player 3's default), then click "3" players (T82 finding 5) | Player 2 keeps Blue; 3 different colours | Blue; 3 different colours | Pass | Worod |
| TU-W15 | 4 players (every colour taken); Player 2 clicks Player 3's colour | Players 2 and 3 swap colours; still 4 different colours | Swapped; 4 different | Pass | Worod |
| TU-W16 | Player 2 picks Blue; then Player 1 takes Blue from Player 2 | Footer: "Player 2 is now Blue." then "Colours swapped: Player 1 is now Blue, Player 2 is now Green." | Both messages shown | Pass | Worod |

TU-W9, TU-W10 and TU-W11 together cover the branches (5,6), (5,9), (7,8) and (7,9) of WB-W1 (`showError`); TU-W6, TU-W7 and TU-W15 cover a taken colour and a free colour in WB-W2 (`isFree`).

## Additional JUnit tests – end-of-match celebration (`MatchCelebrationTest`)

**Class under test:** `View.MatchCelebration` (the "Match complete" window: podium, compliments, match time, confetti) and the win sound in `View.Sounds`.
**Run on:** 17/12/2026 – 5/5 pass (TU-W21 needs a screen).

| Test ID | Description | Expected value | Actual value | Result | Developer |
|---|---|---|---|---|---|
| TU-W17 | Ranking Ayat, Worod, Mohamad, Shadi | Places 1–4 in that order; 1st "Champion of the table!", 4th "Good game – the next one is yours!"; 1st has Ayat's colour | As expected | Pass | Worod |
| TU-W18 | Headline of the window | "Ayat wins the match!"; with no ranking "Match complete!" | As expected | Pass | Worod |
| TU-W19 | Match time 425 s and 3723 s | "Match time 07:05", "Match time 1:02:03" | As expected | Pass | Worod |
| TU-W20 | The win sound | Fanfare + applause: longer than 3 s and more than 4× the "piece finished" sound | As expected | Pass | Worod |
| TU-W21 | Game ends; the window and the sound both hear it (window first, like in the game) | The win sound starts before the end window is closed | Sound first, then the window | Pass | Worod |
