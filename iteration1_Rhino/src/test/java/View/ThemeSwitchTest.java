package View;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import javax.swing.border.MatteBorder;
import java.awt.*;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Bonus: light and dark mode. Runs without a window, so it is part of the normal test run. */
class ThemeSwitchTest {

    @AfterEach void backToDark() { Theme.use(Theme.Mode.DARK); }

    @Test void darkIsTheDefaultAndUseSwapsThePalette() {
        Theme.use(Theme.Mode.DARK);
        assertEquals(Theme.Mode.DARK, Theme.mode());
        assertEquals(new Color(0xF6F0DC), Theme.TEXT, "dark mode keeps the original cream text");
        Theme.use(Theme.Mode.LIGHT);
        assertEquals(Theme.Mode.LIGHT, Theme.mode());
        assertNotEquals(new Color(0xF6F0DC), Theme.TEXT);
        assertSame(Theme.TEXT, Theme.INK, "the compatibility names follow the mode");
        assertSame(Theme.TABLE, Theme.BACKGROUND);
    }

    @Test void everyPaletteColourIsDifferentInBothModes() {
        for (Theme.Mode mode : Theme.Mode.values()) {
            Theme.use(mode);
            Set<Color> seen = new HashSet<>();
            for (Color c : Theme.palette()) assertTrue(seen.add(c), mode + ": two palette entries share " + c + ", so recolouring could pick the wrong one");
        }
    }

    @Test void lightModeTextIsReadable() {
        Theme.use(Theme.Mode.LIGHT);
        for (Color surface : new Color[]{Theme.TABLE, Theme.PANEL, Theme.FELT_CENTRE, Theme.ROW, Theme.ROW_ALT}) {
            assertTrue(contrast(Theme.TEXT, surface) >= 7, "main text on " + surface);
            assertTrue(contrast(Theme.MUTED, surface) >= 4.5, "secondary text on " + surface);
            for (Model.PlayerColor p : Model.PlayerColor.values())
                assertTrue(contrast(Theme.text(p), surface) >= 4.5, p + " player text on " + surface);
        }
        assertTrue(contrast(Theme.ERROR, Theme.PANEL) >= 4.5, "error text");
        assertTrue(contrast(Theme.OK, Theme.PANEL) >= 4.5, "success text");
    }

    @Test void switchingRecoloursComponentsBuiltInTheOtherMode() {
        Theme.use(Theme.Mode.DARK);
        JPanel screen = new JPanel(new BorderLayout());
        screen.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.LINE_SOFT));
        JLabel title = Theme.label("Rhino Ludo", 14f, Fonts.Weight.REGULAR, Theme.TEXT);
        JLabel player = Theme.label("Worod", 14f, Fonts.Weight.REGULAR, Theme.text(Model.PlayerColor.YELLOW));
        JLabel other = Theme.label("white stays white", 14f, Fonts.Weight.REGULAR, Color.WHITE);
        JTextField field = Theme.textField("name", "Ayat");
        Theme.Card card = Theme.card(new FlowLayout());
        card.add(title); card.add(player); card.add(other); card.add(field);
        screen.add(card);

        Map<Color, Color> toLight = ThemeSwitch.switchPalette(Theme.Mode.LIGHT);
        ThemeSwitch.recolor(screen, toLight);
        assertEquals(Theme.TEXT, title.getForeground());
        assertEquals(Theme.text(Model.PlayerColor.YELLOW), player.getForeground(), "player names switch to the darker light-mode colour");
        assertNotEquals(new Color(0xF2C451), player.getForeground());
        assertEquals(Color.WHITE, other.getForeground(), "colours outside the palette are left alone");
        assertEquals(Theme.TEXT, field.getForeground());
        assertEquals(Theme.TEXT, field.getCaretColor());
        assertEquals(Theme.LINE_SOFT, ((MatteBorder) screen.getBorder()).getMatteColor());

        ThemeSwitch.recolor(screen, ThemeSwitch.switchPalette(Theme.Mode.DARK));
        assertEquals(new Color(0xF6F0DC), title.getForeground(), "switching back restores the dark colours");
        assertEquals(Theme.text(Model.PlayerColor.YELLOW), player.getForeground());
    }

    @Test void theButtonNamesTheModeItSwitchesTo() {
        Theme.use(Theme.Mode.DARK);
        JButton toggle = ThemeSwitch.button();
        assertEquals("themeToggle", toggle.getName());
        assertEquals("Light mode", toggle.getText());
        JPanel holder = new JPanel(); holder.add(toggle);
        ThemeSwitch.recolor(holder, ThemeSwitch.switchPalette(Theme.Mode.LIGHT));
        assertEquals("Dark mode", toggle.getText());
        assertEquals("Dark mode", toggle.getAccessibleContext().getAccessibleName());
    }

    private static double contrast(Color a, Color b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }
    private static double luminance(Color c) {
        double[] v = {c.getRed() / 255.0, c.getGreen() / 255.0, c.getBlue() / 255.0};
        for (int i = 0; i < 3; i++) v[i] = v[i] <= 0.03928 ? v[i] / 12.92 : Math.pow((v[i] + 0.055) / 1.055, 2.4);
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }
}
