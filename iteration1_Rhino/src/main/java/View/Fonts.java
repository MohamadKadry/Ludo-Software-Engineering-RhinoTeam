package View;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;

/**
 * Bundled UI fonts: Rubik for English and Hebrew, Noto Sans Arabic for text that contains Arabic.
 *
 * <p>Fonts loaded from files have no automatic fallback in Java, so a Rubik label would draw
 * boxes for Arabic letters. {@link #forText} therefore picks Noto Sans Arabic (which also has
 * English letters and digits) whenever the text contains Arabic. If a bundled file cannot be
 * loaded, the Java logical font "Dialog" is used, which falls back to the system fonts.
 *
 * <p>Files and licences: {@code /fonts/} in the JAR, SIL Open Font License 1.1.
 * UI-only utility; not used by any screen yet.
 */
public final class Fonts {
    /** Available weights. Noto Sans Arabic ships Regular and SemiBold; Medium and Bold map to the nearest. */
    public enum Weight { REGULAR, MEDIUM, SEMIBOLD, BOLD }

    private static final String RUBIK = "/fonts/Rubik-%s.ttf";
    private static final String ARABIC = "/fonts/NotoSansArabic-%s.ttf";

    private Fonts() { }

    /** Loaded once, on first use, thread-safely (initialization-on-demand holder). */
    private static final class Holder {
        static final Map<Weight, Font> RUBIK_FONTS = new EnumMap<>(Weight.class);
        static final Map<Weight, Font> ARABIC_FONTS = new EnumMap<>(Weight.class);
        static {
            for (Weight w : Weight.values()) {
                Font r = load(String.format(RUBIK, fileStyle(w)));
                if (r != null) RUBIK_FONTS.put(w, r);
                Font a = load(String.format(ARABIC, arabicStyle(w)));
                if (a != null) ARABIC_FONTS.put(w, a);
            }
        }
    }

    /** Rubik at the given weight and size, or the logical Dialog font if Rubik could not be loaded. */
    public static Font ui(Weight weight, float size) {
        return derive(Holder.RUBIK_FONTS.get(weight), weight, size);
    }

    /** Noto Sans Arabic at the given weight and size, or the logical Dialog font if it could not be loaded. */
    public static Font arabic(Weight weight, float size) {
        return derive(Holder.ARABIC_FONTS.get(weight), weight, size);
    }

    /**
     * The font to draw this exact text with: Noto Sans Arabic when the text contains Arabic,
     * otherwise Rubik. If the chosen font still cannot display every character (for example
     * Hebrew and Arabic in one string), the logical Dialog font is returned instead.
     */
    public static Font forText(String text, Weight weight, float size) {
        Font chosen = Bidi.containsArabic(text) ? arabic(weight, size) : ui(weight, size);
        if (text != null && chosen.canDisplayUpTo(visibleOnly(text)) != -1) return fallback(weight, size);
        return chosen;
    }

    /**
     * The text without invisible formatting characters (Unicode category Cf), such as the
     * direction isolates added by {@link Bidi#isolate}. Fonts have no glyphs for them and Java
     * does not draw them, so they must not count when checking whether a font can draw the text.
     */
    static String visibleOnly(String text) {
        StringBuilder out = new StringBuilder(text.length());
        text.codePoints().filter(cp -> Character.getType(cp) != Character.FORMAT).forEach(out::appendCodePoint);
        return out.toString();
    }

    /** True when every bundled Rubik and Noto Sans Arabic file loaded. */
    public static boolean allBundledFontsLoaded() {
        return Holder.RUBIK_FONTS.size() == Weight.values().length && Holder.ARABIC_FONTS.size() == Weight.values().length;
    }

    private static Font derive(Font base, Weight weight, float size) {
        if (!(size > 0)) throw new IllegalArgumentException("Font size must be positive.");
        return base == null ? fallback(weight, size) : base.deriveFont(size);
    }

    private static Font fallback(Weight weight, float size) {
        int style = weight == Weight.SEMIBOLD || weight == Weight.BOLD ? Font.BOLD : Font.PLAIN;
        return new Font(Font.DIALOG, style, 1).deriveFont(size);
    }

    private static Font load(String resource) {
        try (InputStream in = Fonts.class.getResourceAsStream(resource)) {
            if (in == null) return null;
            Font font = Font.createFont(Font.TRUETYPE_FONT, in);
            try { GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font); }
            catch (RuntimeException headless) { /* Registration is optional; the Font object still works. */ }
            return font;
        } catch (IOException | FontFormatException error) {
            return null;
        }
    }

    private static String fileStyle(Weight w) {
        return switch (w) { case REGULAR -> "Regular"; case MEDIUM -> "Medium"; case SEMIBOLD -> "SemiBold"; case BOLD -> "Bold"; };
    }

    private static String arabicStyle(Weight w) {
        return w == Weight.REGULAR || w == Weight.MEDIUM ? "Regular" : "SemiBold";
    }
}
