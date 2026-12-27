package codes.castled.sugartab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SettingsViewTest {
    private final FakeGame game = new FakeGame();
    private final Config config = this.game.mod.config;
    private final SettingsView view = this.game.mod.settings();

    /** The texts on the screen, or only those which start like this. */
    private String shown(String start) {
        this.game.drawn.clear();
        this.view.draw(this.game, -1, -1);
        for (String line : this.game.drawn) {
            if (line.startsWith(start)) {
                return line.substring(0, line.indexOf(' ', start.length()) < 0 ? line.length() : line.lastIndexOf(' ', line.lastIndexOf(' ') - 1));
            }
        }
        return null;
    }

    private void goTo(String name) {
        for (int i = 0; i < 30; i++) {
            this.view.key(Chat.UP);
        }
        for (int i = Config.names().indexOf(name); i > 0; i--) {
            this.view.key(Chat.DOWN);
        }
    }

    private void type(String text) {
        for (char letter : text.toCharArray()) {
            this.view.type(letter);
        }
    }

    @Test
    void theCommandOpensItAfterTheChatIsGone() {
        assertTrue(this.game.mod.sent("/sugartab", this.game.now));
        assertTrue(this.game.printed.isEmpty());
        this.game.ticks(3);
        assertEquals(java.util.Collections.singletonList("(settings)"), this.game.printed);
        assertTrue(this.game.mod.sent("/sugartab list", this.game.now));
        assertEquals(2 + Config.names().size(), this.game.printed.size());
    }

    @Test
    void aClickSwitches() {
        this.shown("");
        this.view.click(200, 32 + 13 + 2); // the second row
        assertFalse(this.config.whileTyping);
        this.view.click(200, 32 + 13 + 2);
        assertTrue(this.config.whileTyping);
        this.view.click(2, 32 + 13 + 2);
        assertTrue(this.config.whileTyping, "beside the list");
    }

    @Test
    void numbersAndColorsAreTyped() {
        this.goTo("lines");
        this.view.key(SettingsView.ENTER);
        this.view.key(SettingsView.BACKSPACE);
        this.view.key(SettingsView.BACKSPACE);
        this.type("99");
        this.view.key(SettingsView.ENTER);
        assertEquals(10, this.config.lines);
        assertEquals("This setting cannot be 99", this.shown("This setting"));
        this.view.key(SettingsView.BACKSPACE);
        this.view.key(SettingsView.ENTER);
        assertEquals(9, this.config.lines);
        this.goTo("errorColor");
        this.view.key(SettingsView.ENTER);
        for (int i = 0; i < 9; i++) {
            this.view.key(SettingsView.BACKSPACE);
        }
        this.type("#0 0ff00\n\u00a7");
        this.view.key(SettingsView.ENTER);
        assertEquals("#FF00FF00", this.config.get("errorColor"));
    }

    @Test
    void escapeFirstForgetsWhatWasTyped() {
        this.goTo("delay");
        this.view.key(SettingsView.ENTER);
        this.type("0");
        assertTrue(this.view.key(Chat.ESCAPE));
        assertFalse(this.view.isDone());
        assertEquals(120, this.config.delay);
        assertTrue(this.view.key(Chat.ESCAPE));
        assertTrue(this.view.isDone());
    }

    @Test
    void everySettingCanBeReached() {
        for (String name : Config.names()) {
            this.goTo(name);
            assertTrue(this.shown(SettingsView.title(name) + " ") != null, name);
        }
        this.view.scroll(-100);
        assertEquals("Enabled", SettingsView.title(Config.names().get(0)));
        assertTrue(this.shown("Enabled") != null);
        this.view.scroll(100);
        assertTrue(this.shown("Argument colors") != null);
        assertNull(this.shown("Enabled"));
    }

    @Test
    void buttonsAreAtTheBottom() {
        this.config.set("lines", "3");
        this.config.set("highlight", "false");
        this.shown("");
        this.view.click(100, 240 - 13);
        assertEquals(10, this.config.lines);
        assertTrue(this.config.highlight);
        assertFalse(this.view.isDone());
        this.view.click(300, 240 - 13);
        assertTrue(this.view.isDone());
    }

    @Test
    void nothingIsDrawnOutsideOfASmallWindow() {
        List<String> drawn = this.game.drawn;
        this.view.draw(this.game, 10, 10);
        for (String line : drawn) {
            String[] words = line.split(" ");
            String[] at = words[words.length - (line.startsWith("box ") ? 1 : 2)].split(",");
            assertTrue(Integer.parseInt(at[0]) <= 400 && Integer.parseInt(at[1]) <= 240, line);
        }
    }
}
