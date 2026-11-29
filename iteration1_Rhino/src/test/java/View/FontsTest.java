package View;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.awt.Font;
import java.io.InputStream;
import static org.junit.jupiter.api.Assertions.*;

/** Bundled fonts load from the classpath and cover the scripts the game displays. */
class FontsTest {
    static final String ENGLISH = "ABCDEFGHIJKLMNOPQRSTUVWXYZ abcdefghijklmnopqrstuvwxyz 0123456789 .,:;!?()-–— #";
    static final String HEBREW = "אבגדהוזחטיכךלמםנןסעפףצץקרשת ׳ ״ ־";
    static final String ARABIC = "ابتثجحخدذرزسشصضطظعغفقكلمنهوي ٠١٢٣٤٥٦٧٨٩";

    @Test void everyBundledFontFileLoads() { assertTrue(Fonts.allBundledFontsLoaded()); }

    @Test void licencesShipBesideTheFonts() throws Exception {
        for (String name : new String[]{"/fonts/OFL-Rubik.txt", "/fonts/OFL-NotoSansArabic.txt"}) {
            try (InputStream in = Fonts.class.getResourceAsStream(name)) {
                assertNotNull(in, name);
                String text = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                assertTrue(text.contains("SIL Open Font License, Version 1.1"), name);
            }
        }
    }

    @ParameterizedTest @EnumSource(Fonts.Weight.class)
    void rubikCoversEnglishAndHebrewButIsNotUsedForArabic(Fonts.Weight weight) {
        Font rubik = Fonts.ui(weight, 16f);
        assertTrue(rubik.getFamily().startsWith("Rubik"), rubik.getFamily());
        assertEquals(-1, rubik.canDisplayUpTo(ENGLISH), "English");
        assertEquals(-1, rubik.canDisplayUpTo(HEBREW), "Hebrew");
        assertFalse(rubik.canDisplay('ا'), "Arabic comes from Noto Sans Arabic by design");
    }

    @ParameterizedTest @EnumSource(Fonts.Weight.class)
    void notoSansArabicCoversArabicPlusEnglishLettersAndDigits(Fonts.Weight weight) {
        Font arabic = Fonts.arabic(weight, 16f);
        assertTrue(arabic.getFamily().startsWith("Noto Sans Arabic"), arabic.getFamily());
        assertEquals(-1, arabic.canDisplayUpTo(ARABIC), "Arabic");
        assertEquals(-1, arabic.canDisplayUpTo("Player 4 - 1/4 on route"), "English mixed into an Arabic line");
    }

    @Test void forTextPicksTheFontThatCanDrawTheWholeString() {
        assertTrue(Fonts.forText("שאדי - 2/4 on route", Fonts.Weight.MEDIUM, 15f).getFamily().startsWith("Rubik"));
        assertTrue(Fonts.forText("محمد - 1/4 on route", Fonts.Weight.MEDIUM, 15f).getFamily().startsWith("Noto Sans Arabic"));
        Font mixed = Fonts.forText("שאדי vs محمد", Fonts.Weight.MEDIUM, 15f);
        assertEquals(Font.DIALOG, mixed.getFamily(), "neither bundled font has both scripts: system fallback");
        assertEquals(15f, Fonts.forText(null, Fonts.Weight.REGULAR, 15f).getSize2D());
    }

    /** Regression: names wrapped by Bidi.isolate() must still get the bundled fonts, not the system fallback. */
    @Test void isolatedNamesStillGetTheBundledFont() {
        Fonts.Weight w = Fonts.Weight.MEDIUM;
        assertTrue(Fonts.forText(Bidi.isolate("Maya") + " - 2/4 on route", w, 15f).getFamily().startsWith("Rubik"));
        assertTrue(Fonts.forText(Bidi.isolate("שאדי מג׳דוב") + " - 2/4 on route", w, 15f).getFamily().startsWith("Rubik"));
        assertTrue(Fonts.forText(Bidi.isolate("محمد قادري") + " - 1/4 on route", w, 15f).getFamily().startsWith("Noto Sans Arabic"));
        assertTrue(Fonts.forText(Bidi.isolate(""), w, 15f).getFamily().startsWith("Rubik"), "empty isolate");
        assertEquals(Font.DIALOG, Fonts.forText(Bidi.isolate("שאדי") + " " + Bidi.isolate("محمد"), w, 15f).getFamily(),
            "visible characters no bundled font has still fall back");
        assertEquals("Maya - 1", Fonts.visibleOnly("⁨Maya⁩ - 1"));
    }

    @Test void sizeIsAppliedAndInvalidSizesAreRejected() {
        assertEquals(22f, Fonts.ui(Fonts.Weight.BOLD, 22f).getSize2D());
        assertThrows(IllegalArgumentException.class, () -> Fonts.ui(Fonts.Weight.BOLD, 0f));
        assertThrows(IllegalArgumentException.class, () -> Fonts.arabic(Fonts.Weight.REGULAR, Float.NaN));
    }
}
