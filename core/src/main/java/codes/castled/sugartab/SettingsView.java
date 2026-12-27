package codes.castled.sugartab;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The settings on a screen. The version adapters tell it what happens, as they do for {@link Chat}, and close the screen
 * when {@link #isDone()}.
 */
public final class SettingsView {
    public static final int ENTER = 28, BACKSPACE = 14, SPACE = 57;

    private static final int ROW = 13, WHITE = 0xFFFFFFFF, GRAY = 0xFFAAAAAA, GREEN = 0xFF55FF55, RED = 0xFFFF5555;
    /** What the picture below the settings needs: two lines of a list, and the chat field. */
    private static final int PREVIEW = 2 * Popup.LINE + 18;

    private final SugarTab mod;
    private final List<String> names = Config.names();
    private int selected, scrolled;
    /** The text that is being typed for the selected setting, or null. */
    private String typed;
    private boolean wrong, done;
    // Where it was drawn last
    private int left, right, top, rows, buttons = -1;
    private int mouseX = -1, mouseY = -1;

    SettingsView(SugarTab mod) {
        this.mod = mod;
    }

    public boolean isDone() {
        return this.done;
    }

    private String name() {
        return this.names.get(this.selected);
    }

    private static boolean isSwitch(String value) {
        return value.equals("true") || value.equals("false");
    }

    /** whileTyping becomes While typing. */
    static String title(String name) {
        String words = name.replaceAll("([A-Z])", " $1").toLowerCase(Locale.ROOT);
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    private void set(String name, String value) {
        if (this.mod.config.set(name, value)) {
            this.mod.configured();
            this.typed = null;
            this.wrong = false;
        } else {
            this.wrong = true;
        }
    }

    private void use() {
        String value = this.mod.config.get(this.name());
        if (isSwitch(value)) {
            this.set(this.name(), String.valueOf(value.equals("false")));
        } else {
            this.typed = value;
            this.wrong = false;
        }
    }

    /** Selects another setting, and forgets what was typed for this one. */
    private void select(int index) {
        this.selected = Math.max(0, Math.min(index, this.names.size() - 1));
        this.typed = null;
        this.wrong = false;
        this.scrolled = Math.max(this.selected - Math.max(this.rows, 1) + 1, Math.min(this.scrolled, this.selected));
    }

    /**
     * @param key with the numbers of {@link Chat} and this class
     * @return true when nothing else must happen with this key
     */
    public boolean key(int key) {
        if (key == Chat.ESCAPE) {
            if (this.typed == null) {
                this.done = true;
            }
            this.typed = null;
            this.wrong = false;
        } else if (key == Chat.UP || key == Chat.DOWN) {
            this.select(this.selected + (key == Chat.UP ? -1 : 1));
        } else if (this.typed != null && key == BACKSPACE) {
            this.typed = this.typed.substring(0, Math.max(0, this.typed.length() - 1));
            this.wrong = false;
        } else if (this.typed != null && key == ENTER) {
            this.set(this.name(), this.typed.trim());
        } else if (this.typed == null && (key == ENTER || key == SPACE)) {
            this.use();
        } else {
            return false;
        }
        return true;
    }

    /** A letter that the player typed. Everything else is ignored. */
    public void type(char letter) {
        if (this.typed != null && letter > ' ' && letter < 127 && this.typed.length() < 120) {
            this.typed += letter;
            this.wrong = false;
        }
    }

    public void click(int x, int y) {
        int row = this.row(x, y);
        if (row >= 0) {
            if (row != this.selected || this.typed == null) {
                this.select(row);
                this.use();
            }
        } else if (this.buttons >= 0 && y >= this.buttons && y < this.buttons + ROW + 2 && x >= this.left && x < this.right) {
            if (x < (this.left + this.right) / 2) {
                this.typed = null;
                this.wrong = false;
                this.mod.config.reset();
                this.mod.configured();
            } else {
                this.done = true;
            }
        }
    }

    /** @param lines more than 0 to go down */
    public void scroll(int lines) {
        this.scrolled = Math.max(0, Math.min(this.scrolled + lines, this.names.size() - this.rows));
    }

    private int row(int x, int y) {
        int row = y < this.top || x < this.left || x >= this.right ? -1 : (y - this.top) / ROW;
        return row < 0 || row >= this.rows || row + this.scrolled >= this.names.size() ? -1 : row + this.scrolled;
    }

    /** After the game has drawn the background of its menus. */
    public void draw(Surface on, int mouseX, int mouseY) {
        int width = Math.min(on.width() - 16, 320);
        this.left = (on.width() - width) / 2;
        this.right = this.left + width;
        this.top = 32;
        this.buttons = on.height() - ROW - 6;
        int preview = this.buttons - PREVIEW - 4, info = preview - 2 * 10 - 4;
        this.rows = Math.max(1, Math.min((info - this.top - 2) / ROW, this.names.size()));
        this.scroll(0);
        if ((mouseX != this.mouseX || mouseY != this.mouseY) && this.typed == null && this.row(mouseX, mouseY) >= 0) {
            this.selected = this.row(mouseX, mouseY); // only when the mouse moves, so the keys work wherever it is
        }
        this.mouseX = mouseX;
        this.mouseY = mouseY;

        this.center(on, "SugarTab " + SugarTab.VERSION, 8, WHITE);
        this.center(on, this.mod.isConnected() ? "Works " + this.mod.level() : "Command completion", 19, GRAY);
        on.box(this.left - 2, this.top - 2, this.right + 2, this.top + this.rows * ROW + 1, 0x90000000);
        for (int row = 0; row < this.rows; row++) {
            this.drawRow(on, row + this.scrolled, this.top + row * ROW);
        }
        if (this.rows < this.names.size()) {
            int height = this.rows * ROW, size = height * this.rows / this.names.size();
            int at = this.top + (height - size) * this.scrolled / (this.names.size() - this.rows);
            on.box(this.right, at, this.right + 2, at + size, GRAY);
        }
        String text = this.wrong ? "This setting cannot be " + this.typed : this.typed != null ? "Enter saves it, Escape keeps the old one" : this.info(this.name());
        List<String> lines = Popup.wrap(on, text, width);
        for (int line = 0; line < Math.min(2, lines.size()); line++) {
            on.text(lines.get(line), this.left, info + line * 10, this.wrong ? RED : GRAY);
        }
        this.drawPreview(on, preview);
        int middle = (this.left + this.right) / 2;
        this.button(on, "Defaults", this.left, middle - 2);
        this.button(on, "Done", middle + 2, this.right);
    }

    private String info(String name) {
        String info = Config.info(name);
        return info.isEmpty() ? "Colors are written like #AARRGGBB or #RRGGBB" : info;
    }

    private void center(Surface on, String text, int y, int color) {
        on.text(text, (on.width() - on.textWidth(text)) / 2, y, color);
    }

    private void button(Surface on, String text, int from, int to) {
        boolean over = this.mouseX >= from && this.mouseX < to && this.mouseY >= this.buttons && this.mouseY < this.buttons + ROW + 2;
        on.box(from, this.buttons, to, this.buttons + ROW + 2, over ? 0xFF6070A0 : 0xFF505050);
        on.text(text, (from + to - on.textWidth(text)) / 2, this.buttons + 4, over ? 0xFFFFFFA0 : WHITE);
    }

    private void drawRow(Surface on, int index, int y) {
        String name = this.names.get(index), value = this.mod.config.get(name);
        boolean here = index == this.selected;
        if (here) {
            on.box(this.left, y, this.right - 1, y + ROW - 1, 0x40FFFFFF);
        }
        on.text(title(name), this.left + 3, y + 2, here ? WHITE : 0xFFE0E0E0);
        int end = this.right - 5;
        if (here && this.typed != null) {
            String text = this.typed;
            while (!text.isEmpty() && on.textWidth(text + "_") > (this.right - this.left) * 2 / 3) {
                text = text.substring(1);
            }
            on.text(text + "_", end - on.textWidth(text + "_"), y + 2, this.wrong ? RED : 0xFFFFFF55);
        } else if (isSwitch(value)) {
            String text = value.equals("true") ? "On" : "Off";
            on.text(text, end - on.textWidth(text), y + 2, value.equals("true") ? GREEN : RED);
        } else if (value.startsWith("#")) {
            List<String> colors = Arrays.asList(value.split(","));
            if (colors.size() == 1) {
                on.text(value, end - on.textWidth(value), y + 2, WHITE);
                end -= on.textWidth(value) + 4;
            }
            for (int i = colors.size() - 1; i >= 0; i--, end -= 12) {
                on.box(end - 10, y + 1, end, y + ROW - 2, 0xFF000000);
                on.box(end - 9, y + 2, end - 1, y + ROW - 3, (int) Long.parseLong(colors.get(i).substring(1), 16) | 0xFF000000);
            }
        } else {
            on.text(value, end - on.textWidth(value), y + 2, WHITE);
        }
    }

    /** A chat that looks as the settings say. */
    private void drawPreview(Surface on, int y) {
        Config config = this.mod.config;
        String command = "/give ", typed = "St", name = "Steve", other = "Stella", error = "Unknown item";
        int field = y + 2 * Popup.LINE + 5, x = this.left + 2 + on.textWidth(command);
        on.box(this.left - 2, y - 2, this.right + 2, y + PREVIEW - 2, 0x50000000);
        on.box(this.left, field - 2, this.right, field + 10, 0x80000000);
        on.text(command, this.left + 2, field, config.enabled && config.highlight ? config.literalColor : 0xFFE0E0E0);
        on.text(typed, x, field, config.enabled && config.highlight ? config.argumentColors[0] : 0xFFE0E0E0);
        if (!config.enabled) {
            return;
        }
        if (config.errors) {
            on.text(error, this.right - 3 - on.textWidth(error), y + 2 + Popup.LINE, config.errorColor);
        }
        if (!config.whileTyping) {
            return;
        }
        if (config.ghostText) {
            on.text(name.substring(typed.length()), x + on.textWidth(typed), field, config.ghostColor);
        }
        on.box(x - 1, y, x + on.textWidth(other) + 1, y + 2 * Popup.LINE, config.backgroundColor);
        on.text(name, x, y + 2, config.selectedColor);
        on.text(other, x, y + 2 + Popup.LINE, config.textColor);
    }

    /** For the tests with the real game, which read this from a file. */
    String describe() {
        StringBuilder out = new StringBuilder("settings=open\nsetting=").append(this.name()).append("\ntyped=").append(this.typed).append("\nwrong=").append(this.wrong)
            .append("\nsettingsPlace=").append(this.left + "," + this.top + "," + (this.right - this.left) + "," + this.rows + "," + this.scrolled + "," + this.buttons).append('\n');
        for (String name : this.names) {
            out.append(name).append('=').append(this.mod.config.get(name)).append('\n');
        }
        return out.toString();
    }
}
