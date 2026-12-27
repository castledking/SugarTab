package codes.castled.sugartab;

import java.util.ArrayList;
import java.util.List;

/** The list above the chat field: what is in it, what is selected, and where it is on the screen. */
final class Popup {
    static final int LINE = 12;

    private Suggestions suggestions = Suggestions.NONE;
    private int selected, scrolled, lines;
    private boolean open;
    // Where it was drawn last
    private int left, top, width = -1;
    private int mouseX = -1, mouseY = -1;

    /** Puts other suggestions in it, but keeps the one that is selected when it is still there. */
    void set(Suggestions suggestions, boolean open) {
        Suggestion before = this.selected > 0 ? this.selected() : null;
        this.suggestions = suggestions;
        this.selected = before == null ? 0 : Math.max(0, suggestions.list.indexOf(before));
        this.scrolled = 0;
        this.width = -1;
        this.open = open && !suggestions.isEmpty();
    }

    Suggestions suggestions() {
        return this.suggestions;
    }

    boolean isOpen() {
        return this.open;
    }

    void close() {
        this.open = false;
    }

    /** Null when there is nothing to select. */
    Suggestion selected() {
        return this.suggestions.isEmpty() ? null : this.suggestions.list.get(this.selected);
    }

    int selectedIndex() {
        return this.selected;
    }

    /** Goes up or down, and around at both ends. */
    void move(int by) {
        int size = this.suggestions.list.size();
        this.selected = ((this.selected + by) % size + size) % size;
        this.reveal();
    }

    private void reveal() {
        if (this.selected < this.scrolled) {
            this.scrolled = this.selected;
        } else if (this.lines > 0 && this.selected >= this.scrolled + this.lines) {
            this.scrolled = this.selected - this.lines + 1;
        }
    }

    boolean contains(int x, int y) {
        return this.open && this.width > 0 && x >= this.left && x < this.left + this.width && y >= this.top && y < this.top + this.lines * LINE;
    }

    void scroll(int by) {
        this.scrolled = Math.max(0, Math.min(this.scrolled + by, this.suggestions.list.size() - this.lines));
        this.selected = Math.max(this.scrolled, Math.min(this.selected, this.scrolled + this.lines - 1));
    }

    /** Selects the line below the mouse. */
    void select(int x, int y) {
        if (this.contains(x, y)) {
            this.selected = this.scrolled + (y - this.top) / LINE;
        }
    }

    /**
     * @param x where the word starts that this completes
     * @param bottom where the list ends
     */
    void draw(Surface on, Config config, int x, int bottom, int mouseX, int mouseY) {
        List<Suggestion> list = this.suggestions.list;
        if (this.width < 0) {
            for (Suggestion suggestion : list) {
                this.width = Math.max(this.width, on.textWidth(suggestion.text) + 2);
            }
        }
        this.lines = Math.max(1, Math.min(Math.min(list.size(), config.lines), bottom / LINE - 1));
        this.scrolled = Math.max(0, Math.min(this.scrolled, list.size() - this.lines));
        this.reveal();
        this.left = Math.max(0, Math.min(x - 1, on.width() - this.width));
        this.top = bottom - this.lines * LINE;
        if ((mouseX != this.mouseX || mouseY != this.mouseY) && this.mouseX >= 0) {
            this.select(mouseX, mouseY); // only when the mouse moves, so the keys work wherever it is
        }
        this.mouseX = mouseX;
        this.mouseY = mouseY;

        int right = this.left + this.width;
        boolean above = this.scrolled > 0, below = this.scrolled + this.lines < list.size();
        on.box(this.left, this.top - (above || below ? 1 : 0), right, bottom + (above || below ? 1 : 0), config.backgroundColor);
        for (int dot = this.left; dot < right; dot += 2) {
            if (above) {
                on.box(dot, this.top - 1, dot + 1, this.top, 0xFFFFFFFF);
            }
            if (below) {
                on.box(dot, bottom, dot + 1, bottom + 1, 0xFFFFFFFF);
            }
        }
        for (int line = 0; line < this.lines; line++) {
            int index = this.scrolled + line;
            on.text(list.get(index).text, this.left + 1, this.top + 2 + line * LINE, index == this.selected ? config.selectedColor : config.textColor);
        }
        if (config.tooltips && !this.selected().tooltip.isEmpty()) {
            this.drawTooltip(on, config, right + 2);
        }
    }

    /** Beside the selected line, or above the list where there is no room for it. */
    private void drawTooltip(Surface on, Config config, int x) {
        int room = on.width() - x - 2;
        boolean beside = room >= Math.min(60, on.textWidth(this.selected().tooltip));
        if (!beside) {
            x = this.left;
            room = on.width() - x - 2;
        }
        List<String> lines = wrap(on, this.selected().tooltip, Math.min(room, 200));
        int width = 0;
        for (String line : lines) {
            width = Math.max(width, on.textWidth(line));
        }
        int height = lines.size() * LINE;
        int y = beside ? this.top + (this.selected - this.scrolled) * LINE : this.top - 2 - height;
        y = Math.max(0, Math.min(y, this.top + this.lines * LINE - height));
        on.box(x, y, x + width + 2, y + height, config.backgroundColor);
        for (int line = 0; line < lines.size(); line++) {
            on.text(lines.get(line), x + 1, y + 2 + line * LINE, config.textColor);
        }
    }

    /** Left, top, width and lines of the list on the screen, and where the mouse is. */
    String place() {
        return this.left + "," + this.top + "," + this.width + "," + this.lines + "," + this.mouseX + "," + this.mouseY;
    }

    static List<String> wrap(Surface on, String text, int width) {
        List<String> lines = new ArrayList<String>();
        for (String paragraph : text.split("\n")) {
            String line = "";
            for (String word : paragraph.split(" ")) {
                String longer = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && on.textWidth(longer) > width) {
                    lines.add(line);
                    longer = word;
                }
                line = longer;
            }
            lines.add(line);
        }
        return lines.size() > 8 ? lines.subList(0, 8) : lines;
    }
}
