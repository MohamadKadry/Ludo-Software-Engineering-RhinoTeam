# Third-party materials

## JUnit test runner

`tools/lib/junit-platform-console-standalone-1.10.2.jar` is an unmodified test-only dependency downloaded from Maven Central:

https://repo.maven.apache.org/maven2/org/junit/platform/junit-platform-console-standalone/1.10.2/junit-platform-console-standalone-1.10.2.jar

The JAR retains its original license and notice files. Copies of the embedded license/notice texts are provided in `tools/licenses/`. It is not included in the production game JAR.

## Course CSV

`src/main/resources/data/history-template.csv` is an unmodified copy of the course-provided `History-DataBase Tempalte - Game.csv`, retained for the future history feature. The code does not claim authorship of that template.

## Java runtime

Java is a separate prerequisite, not bundled in this source ZIP. The verified development toolchain was Eclipse Temurin OpenJDK 19.0.2+7, downloaded from the official Adoptium release with its published SHA-256 verified.

https://github.com/adoptium/temurin19-binaries/releases/tag/jdk-19.0.2%2B7
