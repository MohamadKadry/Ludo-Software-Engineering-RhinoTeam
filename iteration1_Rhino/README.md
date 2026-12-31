# Rhino ג€” Educational Ludo, Project closure

Java 19 / Swing / MVC. Entry point: `Controller.Main`. Team Rhino: Shadi, Mohamad, Ayat, Worod.

This is the complete game: 2ג€“4 players can play a full Ludo match on the Easy, Medium or Hard board, answer questions from the question database, and finish with a ranking. An admin can manage the questions.

## Run

1. Extract the entire repository ZIP and open `iteration1_Rhino`, or launch `Play.cmd` from the extracted root. Keep `Rhino-iteration3.jar` next to its `tools/lib` folder, because the JAR loads the SQLite driver from there.
2. Use Java 19 or newer. The course baseline is JDK 19.
3. On Windows, double-click `run.cmd`, or double-click `Rhino-iteration3.jar` itself. `run.cmd` uses `JAVA_HOME`, otherwise Java on PATH, and shows a message if the game cannot start.
4. Or open a terminal in this folder and run:

```text
java -jar Rhino-iteration3.jar
```

No Maven, internet connection, database server or IDE is needed at runtime.

## Where the game keeps its data

The game writes into a `data` folder next to the JAR. If that folder cannot be written, it uses `RhinoLudo` in the user's home folder.

- `data/questions.db`: the SQLite question database. On first start it is created with the 40 built-in questions (Easy 12, Medium 14, Hard 14). The question text and answers are stored encrypted, and the game checks every row for changes when it reads the database.
- `data/history.csv`: the game history, in the course's eight-column template.
- `data/admin.properties` and `data/admin-log.csv`: the admin password (a protected hash only) and a log of the admin's changes.

Deleting the `data` folder gives a fresh start with the built-in questions.

## Optional features

- Open How to play for instructions. Change themes, toggle sound or pause during a match.
- In setup, uncheck Timer on Medium (60 seconds) or Hard (30 seconds) for unlimited time. Confirm your choice before time runs out. A timeout counts as a wrong answer.
- Custom lets you choose the board, dice, timer and special squares.
- Continue saved game restores one local game. Starting another replaces it. An unfinished turn resumes before the pending roll. Keep the data folder to retain the save.

## Board assistance and game timeline

- **Move preview**: after a roll, hover over a highlighted piece or focus its numbered button with Tab. The gold outline marks its legal landing before any question or surprise. There is no preview for an automatic move.
- **Shapes**: toggle this during play to match the badges on pieces, castles, start squares, arrows, home lanes and player indicators. Green uses a circle, yellow a square, blue a diamond and red a triangle. Question labels show E, M or H for difficulty.
- **Timeline**: open it beside Player ranking to search the last 250 events, newest first. Try a name, "Double Block", "castle", "shield" or "Timeout". The clock and computer turns pause while reading. Escape returns to play and preserves an existing pause. The log is local to this session and starts fresh on Continue.

## Learning dashboard

After a match, choose **Learning dashboard** on the podium or the finished board.
Choose a player to see accuracy, incorrect answers, timeouts and scores by question difficulty.
Use **All answers** or **Missed only** to review attempts. **Try again** repeats a missed question without a timer.
Confirm the answer to see feedback. Practice changes neither the original score nor the match ranking.

The report covers this match only. A saved game includes encrypted question attempts up to its last checkpoint.
Older saves still open, with results counted from the first answer recorded by this version.
The eight-column history CSV stays unchanged. Review the results before leaving the finished board.

## Computer mode and one-time capture shield

On Easy, check **Play vs computer** in setup. The first seat is human and the other
one to three seats are computer opponents. The computer rolls and chooses legal moves
automatically. Medium, Hard and Custom remain local multiplayer.

Capture shields are off by default. Check **Capture shields** in setup to give each player one shield on any level. When an opponent
lands on a capturable piece's square, the defender can use the shield or save it for
later. The prompt appears after the moving piece arrives. Using it prevents capture,
so both pieces stay together on the landing square; movement and normal turn rules
continue (a six still grants an extra roll). A computer uses its shield when threatened. Safe squares and Double Blocks retain their original rules;
the shield does not prevent a surprise that sends its owner directly to the castle.

The remaining shield and computer seats are saved at the same completed-turn
checkpoints as the rest of the game. Older saves have local players and one shield
per player. The question statistics and history formats are unchanged.

## Question statistics (admin)

Log in through Question management, then choose **Question statistics**. The dashboard shows
each current question's appearances, correct answers, wrong answers, timeouts and accuracy.
Filter by question difficulty or sort the table by a column. The cards summarize the selected level.
Accuracy counts correct answers out of all completed attempts (including timeouts); an unanswered
dialog only increases appearances. Review/practice answers in the learning dashboard are excluded.

Counts are stored in `data/question-statistics.db` and survive restarts. Only a fingerprint of the
question and numeric counts are stored there, never its text or answer choices. Editing a question
creates a separate set of counts for the revised version. Deleted questions are not displayed.
Statistics start collecting with this version; past games are not retroactively counted.

## What is in the game

- Setup for 2ג€“4 players with names, colours and difficulty, with checks and clear error messages.
- Easy, Medium and Hard boards with protected squares, question squares and surprise squares.
- The standard die, plus Boost and UltraBoost dice on the harder levels.
- Rolling a 6 releases a piece and gives another roll. A third 6 in a row cancels that roll and passes the turn.
- Capture: landing on an unprotected opponent piece sends it back to its castle. Two pieces together make a Double Block.
- The home path and the finish square, which needs an exact roll. The match ends with a ranking and a celebration screen.
- Questions by level: a correct answer moves the piece forward, a wrong answer moves it back.
- Surprises: go to the finish, send an opponent back, return to the castle, go back 3 squares, lose the next turn, or an extra turn with the UltraBoost dice.
- History screen of finished games.
- Question management for the admin: add, edit and delete questions. The first admin chooses the password.
- Piece animation and sound effects. Hebrew and English text are shown correctly.

## Build and test on Windows

Set `JAVA_HOME` to an installed **JDK 19** folder, not its `bin` folder:

```powershell
$env:JAVA_HOME = 'C:\path\to\jdk-19'
.\build.ps1                 # builds Rhino-iteration3.jar
.\build.ps1 -Test           # model tests
.\build.ps1 -GuiTest        # Swing / controller tests (needs a desktop)
.\build.ps1 -Test -GuiTest  # all tests
```

The project closure build passed 450 JUnit tests, including Swing tests. The JUnit runner is in `tools/lib`, so no download is needed.

An optional `pom.xml` is supplied for IDEs: `mvn test package` creates `target/Rhino-iteration3.jar`. The checked build path is `build.ps1`.

## Code map

- `Model`: board and board factories (Easy, Medium, Hard), players and pieces, movement rules (Chain of Responsibility), dice strategies (Strategy), turns, surprises, questions and the SQLite repository, admin access, history. It has no Swing code.
- `View`: home, setup, game, question, history and admin screens; board painting, dice, animation and sounds. It shows snapshots of the game and observes changes (Observer).
- `Controller`: creates the model, receives the screen's actions and updates the screens. `Main` starts Swing.
- `src/test/java`: JUnit 5 tests for the model, the database and the screens.
- `docs/`: team notes, test documents, reviews and the database schema (`docs/database/schema.sql`).
