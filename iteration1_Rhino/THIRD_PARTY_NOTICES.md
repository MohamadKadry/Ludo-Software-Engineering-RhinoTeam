# Third-party materials

## JUnit test runner

`tools/lib/junit-platform-console-standalone-1.10.2.jar` is an unmodified test-only dependency downloaded from Maven Central:

https://repo.maven.apache.org/maven2/org/junit/platform/junit-platform-console-standalone/1.10.2/junit-platform-console-standalone-1.10.2.jar

The JAR retains its original license and notice files. Copies of the embedded license/notice texts are provided in `tools/licenses/`. It is not included in the production game JAR.

## Course CSV

`src/main/resources/data/history-template.csv` is an unmodified copy of the course-provided `History-DataBase Tempalte - Game.csv`, retained for the future history feature. The code does not claim authorship of that template.

## Fonts (UI redesign)

`src/main/resources/fonts/` contains two font families, each under the SIL Open Font License 1.1. The licence texts ship beside the fonts in the same folder and inside the JAR. Neither licence declares a Reserved Font Name.

- **Rubik** (English and Hebrew): `Rubik-Regular.ttf`, `Rubik-Medium.ttf`, `Rubik-SemiBold.ttf`, `Rubik-Bold.ttf`. Copyright 2015 The Rubik Project Authors (https://github.com/googlefonts/rubik). Licence: `OFL-Rubik.txt`.
- **Noto Sans Arabic** (fallback for names containing Arabic): `NotoSansArabic-Regular.ttf`, `NotoSansArabic-SemiBold.ttf`. Copyright 2022 The Noto Project Authors (https://github.com/notofonts/arabic). Licence: `OFL-NotoSansArabic.txt`.

Source: npm packages `@fontsource/rubik` 5.3.0 and `@fontsource/noto-sans-arabic` 5.3.0 (WOFF2 files split by script). Modification: converted to TrueType with fontTools and merged per weight, Rubik from its Latin and Hebrew files, Noto Sans Arabic from its Latin and Arabic files, with the name table set to the family and weight. Rubik's own Arabic files are deliberately not included: Arabic text uses Noto Sans Arabic.

## Java runtime

Java is a separate prerequisite, not bundled in this source ZIP. The verified development toolchain was Eclipse Temurin OpenJDK 19.0.2+7, downloaded from the official Adoptium release with its published SHA-256 verified.

https://github.com/adoptium/temurin19-binaries/releases/tag/jdk-19.0.2%2B7
