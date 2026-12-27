package codes.castled.sugartab;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/** A game without a game: remembers what was asked, and has a chat field that behaves like the real one. */
final class FakeGame implements Game, Surface {
    final List<String> asked = new ArrayList<String>();
    final List<byte[]> sent = new ArrayList<byte[]>();
    final List<String> printed = new ArrayList<String>();
    final List<String> drawn = new ArrayList<String>();
    List<String> players = Arrays.asList("Zoe", "alex", "Alice", "Bob");
    boolean nativeTab = true;
    final Field field = new Field();
    final SugarTab mod = new SugarTab(new Config(), this, "test");
    final Chat chat = this.mod.open(this.field);
    long now = 100_000;

    @Override
    public Collection<String> players() {
        return this.players;
    }

    @Override
    public Collection<String> clientCommands() {
        return Arrays.asList("minimap");
    }

    @Override
    public boolean canAskNatively() {
        return this.nativeTab;
    }

    @Override
    public boolean askNatively(String text) {
        return this.asked.add(text);
    }

    @Override
    public boolean send(byte[] message) {
        return this.sent.add(message);
    }

    @Override
    public void print(String line) {
        this.printed.add(line);
    }

    @Override
    public void openSettings() {
        this.printed.add("(settings)");
    }

    /** Types letter by letter, one every 50 milliseconds, with a tick after each. */
    FakeGame type(String letters) {
        for (char letter : letters.toCharArray()) {
            this.field.replace(this.field.cursor, this.field.cursor, String.valueOf(letter));
            this.ticks(1);
        }
        return this;
    }

    FakeGame ticks(int count) {
        for (; count > 0; count--) {
            this.now += 50;
            this.mod.tick(this.now);
        }
        return this;
    }

    boolean key(int key) {
        return this.chat.key(key, false, this.now);
    }

    FakeGame answer(String... lines) {
        this.mod.nativeAnswer(lines);
        return this;
    }

    /** The lines of the list, with the selected one in brackets, or nothing when it is closed. */
    String list() {
        this.draw();
        StringBuilder list = new StringBuilder();
        String[] lines = this.chat.describe().split("\n");
        boolean open = false;
        int selected = 0, index = 0;
        for (String line : lines) {
            open |= line.equals("open=true");
            selected = line.startsWith("selected=") ? Integer.parseInt(line.substring(9)) : selected;
            if (line.startsWith("- ")) {
                String text = line.substring(2).split(" \\(")[0];
                list.append(list.length() == 0 ? "" : " ").append(index++ == selected ? "[" + text + "]" : text);
            }
        }
        return open ? list.toString() : "";
    }

    List<String> draw() {
        return this.draw(-1, -1);
    }

    List<String> draw(int mouseX, int mouseY) {
        this.drawn.clear();
        this.chat.draw(this, mouseX, mouseY, this.now);
        return this.drawn;
    }

    @Override
    public int width() {
        return 400;
    }

    @Override
    public int height() {
        return 240;
    }

    @Override
    public int textWidth(String text) {
        return text.length() * 6;
    }

    @Override
    public void box(int left, int top, int right, int bottom, int color) {
        if (right - left > 1) {
            this.drawn.add("box " + left + "," + top + " " + right + "," + bottom);
        }
    }

    @Override
    public void text(String text, int x, int y, int color) {
        this.drawn.add(text + " " + x + "," + y + " " + Integer.toHexString(color));
    }

    static final class Field implements ChatField {
        String text = "";
        int cursor;

        @Override
        public String text() {
            return this.text;
        }

        @Override
        public int cursor() {
            return this.cursor;
        }

        @Override
        public void replace(int start, int end, String text) {
            text = text.substring(0, Math.min(text.length(), 100 - this.text.length() + end - start));
            this.text = this.text.substring(0, start) + text + this.text.substring(end);
            this.cursor = start + text.length();
        }

        void set(String text) {
            this.text = text;
            this.cursor = text.length();
        }

        @Override
        public int x() {
            return 4;
        }

        @Override
        public int y() {
            return 228;
        }

        @Override
        public int firstVisible() {
            return Math.max(0, this.text.length() - 60);
        }

        @Override
        public int visibleWidth() {
            return 396;
        }
    }
}
