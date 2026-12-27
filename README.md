# Rhino Ludo

On Windows, choose **Code > Download ZIP**, extract the entire archive and double-click **Play.cmd**. Java 19 or newer is required. No rebuild is needed.

The game is in `iteration1_Rhino`. Keep its JAR together with `tools/lib`. See the [game guide](iteration1_Rhino/README.md) for gameplay, saved data and build instructions.

## Automated QA

With JDK 19 and a Windows desktop, run **Run-QA.cmd** from the extracted repository. It checks the shipped JAR, tests startup with and without SQLite, runs JUnit and simulates 900 games. See the [QA guide](iteration1_Rhino/qa/README.md) and [recorded results](iteration1_Rhino/qa/evidence/summary.md).
