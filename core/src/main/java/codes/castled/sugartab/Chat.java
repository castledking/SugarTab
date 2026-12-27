package codes.castled.sugartab;

import codes.castled.sugartab.command.CommandTree;
import codes.castled.sugartab.command.ParsedCommand;
import codes.castled.sugartab.protocol.Protocol;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * One open chat. Watches what the player types, and has the list, the colors and the keys. The version adapters call this
 * for everything that happens on their chat screen, and do what they always did where it returns false.
 */
public final class Chat {
    /** Keys have had these numbers in every version up to 1.12.2. */
    public static final int ESCAPE = 1, TAB = 15, UP = 200, DOWN = 208;

    private final SugarTab mod;
    private final ChatField field;
    private final Popup popup = new Popup();

    private String text;
    private int cursor;
    private long changedAt;
    /** The text up to the cursor that the suggestions belong to, and whether the server gave them. */
    private String basis = "";
    private boolean fromServer;
    /** The text up to the cursor that the server was asked about last. */
    private String asked;
    private long askedAt;
    /** The player pressed Tab and still waits. */
    private boolean pressed;
    /** Not to be opened until the player types: after Escape, and for messages from the history. */
    private boolean hidden;
    private boolean historyKey;
    /** The text with a suggestion in it, and where that suggestion ends. */
    private String applied;
    private int appliedEnd;
    private boolean tabbed;
    /** What the server said about a command, and the text up to the cursor that it means. */
    private Protocol.Answer details;
    private String detailsFor;

    Chat(SugarTab mod, ChatField field) {
        this.mod = mod;
        this.field = field;
    }

    private Config config() {
        return this.mod.config;
    }

    private String before() {
        return this.text.substring(0, this.cursor);
    }

    private boolean isCommand() {
        return this.text.startsWith("/");
    }

    /** Finds out whether the text is another one than before. Whoever changed it, and however. */
    private void look(long now) {
        String text = this.field.text();
        int cursor = Math.max(0, Math.min(this.field.cursor(), text.length()));
        boolean historyKey = this.historyKey;
        this.historyKey = false;
        if (text.equals(this.text) && cursor == this.cursor) {
            return;
        }
        this.text = text;
        this.cursor = cursor;
        this.changedAt = now;
        this.pressed = false;
        this.applied = null;
        this.tabbed = false;
        this.hidden = historyKey;
        this.refresh();
    }

    /** Shows what is known right away, before any server answers. */
    private void refresh() {
        String before = this.before();
        if (!this.isCommand()) {
            boolean names = this.config().namesWhileTyping && !before.isEmpty() && !before.endsWith(" ");
            this.show(names ? Suggestions.ofNames(before, this.mod.players()) : Suggestions.NONE, before, false);
            return;
        }
        Suggestions still = this.fromServer ? this.popup.suggestions().narrowed(this.basis, before) : Suggestions.NONE;
        this.show(still.isEmpty() ? this.local(before) : still, before, !still.isEmpty());
    }

    private void show(Suggestions suggestions, String basis, boolean fromServer) {
        this.basis = basis;
        this.fromServer = fromServer;
        String typed = basis.substring(Math.min(suggestions.start, basis.length()));
        if (!typed.isEmpty()) {
            List<Suggestion> others = new ArrayList<Suggestion>();
            for (Suggestion entry : suggestions.list) {
                if (!entry.text.equals(typed)) {
                    others.add(entry);
                }
            }
            if (others.size() < suggestions.list.size()) {
                suggestions = new Suggestions(suggestions.start, suggestions.end, others);
            }
        }
        this.popup.set(suggestions, this.config().whileTyping && !this.hidden);
    }

    /** What the client knows on its own. */
    private Suggestions local(String before) {
        Suggestions own = this.mod.command.suggest(before);
        if (own != null) {
            return own;
        }
        CommandTree tree = this.mod.session.tree();
        if (tree != null) {
            ParsedCommand parsed = ParsedCommand.parse(tree, before);
            if (parsed.error >= 0) {
                return Suggestions.NONE;
            }
            List<Suggestion> literals = CommandTree.literals(Collections.singletonList(parsed.parent), before.substring(parsed.lastWord));
            return parsed.lastWord > 1 ? new Suggestions(parsed.lastWord, before.length(), literals) : this.withClientCommands(new Suggestions(1, before.length(), literals), before);
        }
        if (before.indexOf(' ') < 0) {
            return this.withClientCommands(Suggestions.ofNames(before.substring(1), this.mod.usedCommands()).moved(1), before);
        }
        return this.mod.canAsk() ? Suggestions.NONE : Suggestions.ofNames(before, this.mod.players());
    }

    /** Commands that this mod and others handle in the client are not in any answer from a server. */
    private Suggestions withClientCommands(Suggestions suggestions, String before) {
        List<Suggestion> list = new ArrayList<Suggestion>(suggestions.list);
        for (Suggestion command : Suggestions.ofNames(before.substring(1), this.mod.clientCommands()).list) {
            if (!list.contains(command)) {
                list.add(command);
            }
        }
        if (list.size() > suggestions.list.size()) {
            Collections.sort(list, new Comparator<Suggestion>() {
                @Override
                public int compare(Suggestion a, Suggestion b) {
                    return a.text.compareToIgnoreCase(b.text);
                }
            });
        }
        return new Suggestions(suggestions.start, suggestions.end, list);
    }

    /** Once per game tick. */
    public void tick(long now) {
        if (!this.config().enabled) {
            return;
        }
        this.look(now);
        String before = this.before();
        if (!this.pressed && (!this.isCommand() || this.hidden || this.applied != null || !this.config().whileTyping && !this.mod.session.welcomed()) || this.mod.command.suggest(before) != null) {
            return;
        }
        if (before.equals(this.asked)) {
            if (this.pressed && now - this.askedAt > 1_500) {
                this.offerNames(before); // this server does not answer
            }
            return;
        }
        // While something still fits, there is no hurry to ask an old server again
        int wait = this.pressed ? 0 : this.fromServer && !this.mod.session.welcomed() ? this.config().delay * 4 : this.config().delay;
        if (now - this.changedAt >= wait) {
            if (this.mod.ask(before, now, this.pressed)) {
                this.asked = before;
                this.askedAt = now;
            } else if (this.pressed && !this.mod.canAsk()) {
                this.offerNames(before);
            }
        }
    }

    private void offerNames(String before) {
        this.pressed = false;
        this.show(Suggestions.ofNames(before, this.mod.players()), before, false);
        this.chooseFirst();
    }

    /** From an old server. */
    void answered(String before, String[] answer) {
        Suggestions suggestions = Suggestions.ofNativeAnswer(before, answer);
        if (suggestions.start == 1 && before.startsWith("/")) {
            suggestions = this.withClientCommands(suggestions, before);
        }
        this.take(before, suggestions);
    }

    /** From a server with SugarTab support, to the last request. */
    void answered(Protocol.Answer answer) {
        if (this.asked == null || this.text == null || !this.asked.equals(this.before())
                || !this.field.text().equals(this.text) || this.field.cursor() != this.cursor) return;
        this.details = answer;
        String before = this.detailsFor = this.asked;
        Suggestions suggestions = answer.suggestions;
        if (suggestions.end > before.length() || suggestions.start > suggestions.end) {
            return;
        }
        if (suggestions.start == 1 && this.mod.session.tree() != null) {
            // A server reply can refine the list without repeating the descriptions in the tree.
            java.util.Map<String, String> descriptions = new java.util.HashMap<String, String>();
            for (CommandTree.Node node : this.mod.session.tree().root.children()) {
                if (node.literal != null && !node.description.isEmpty()) descriptions.put(node.literal, node.description);
            }
            List<Suggestion> described = new ArrayList<Suggestion>();
            for (Suggestion entry : suggestions.list) {
                String tip = descriptions.get(entry.text);
                described.add(entry.tooltip.isEmpty() && tip != null ? new Suggestion(entry.text, tip) : entry);
            }
            suggestions = new Suggestions(suggestions.start, suggestions.end, described);
        }
        this.take(before, suggestions.start == 1 ? this.withClientCommands(suggestions, before) : suggestions);
    }

    private void take(String before, Suggestions suggestions) {
        if (this.text == null || this.applied != null) {
            return; // the player is already choosing
        }
        String now = this.before();
        Suggestions fitting = suggestions.narrowed(before, now);
        if (before.equals(now)) {
            if (this.pressed && fitting.isEmpty()) {
                this.offerNames(now);
                return;
            }
            this.show(fitting, now, true);
            if (this.pressed) {
                this.pressed = false;
                this.chooseFirst();
            }
        } else if (!fitting.isEmpty()) {
            this.show(fitting, now, true);
        }
    }

    /** After Tab: completes a word that was started, and only opens the list where everything is possible. */
    private void chooseFirst() {
        Suggestions suggestions = this.popup.suggestions();
        if (suggestions.isEmpty()) {
            return;
        }
        this.popup.set(suggestions, true);
        if (suggestions.end > suggestions.start || suggestions.list.size() == 1) {
            this.choose();
        }
    }

    private void choose() {
        Suggestions suggestions = this.popup.suggestions();
        this.field.replace(suggestions.start, this.applied != null ? this.appliedEnd : suggestions.end, this.popup.selected().text);
        this.applied = this.text = this.field.text();
        this.appliedEnd = this.cursor = Math.max(suggestions.start, Math.min(this.field.cursor(), this.text.length()));
        this.tabbed = true;
    }

    /** @return true when the game must not do anything with this key */
    public boolean key(int key, boolean shift, long now) {
        if (!this.config().enabled) {
            return false;
        }
        this.look(now);
        if (key == TAB) {
            if (this.popup.isOpen()) {
                if (this.tabbed) {
                    this.popup.move(shift ? -1 : 1);
                }
                this.choose();
                return true;
            }
            this.hidden = false;
            String before = this.before();
            if (!this.popup.suggestions().isEmpty()) {
                this.chooseFirst();
                return true;
            }
            if (!this.isCommand()) {
                Suggestions names = Suggestions.ofNames(before, this.mod.players());
                if (!names.isEmpty()) {
                    this.show(names, before, false);
                    this.chooseFirst();
                    return true;
                }
            }
            if (before.isEmpty()) {
                return true;
            }
            this.pressed = true;
            this.asked = null; // ask again, even when it is the same
            this.tick(now);
            return true;
        }
        if (key == UP || key == DOWN) {
            if (this.popup.isOpen()) {
                this.popup.move(key == UP ? -1 : 1);
                this.tabbed = false;
                return true;
            }
            this.historyKey = true;
        } else if (key == ESCAPE && this.popup.isOpen()) {
            this.popup.close();
            this.hidden = true;
            return true;
        }
        return false;
    }

    /** @return true when it was on the list */
    public boolean click(int x, int y, long now) {
        if (!this.config().enabled) {
            return false;
        }
        this.look(now);
        if (!this.popup.contains(x, y)) {
            return false;
        }
        this.popup.select(x, y);
        this.choose();
        return true;
    }

    /**
     * @param lines more than 0 to go down
     * @return true when the mouse is on the list, so the messages must not scroll
     */
    public boolean scroll(int x, int y, int lines) {
        if (!this.config().enabled || !this.popup.contains(x, y)) {
            return false;
        }
        this.popup.scroll(lines);
        return true;
    }

    /** After the game has drawn its chat. */
    public void draw(Surface on, int mouseX, int mouseY, long now) {
        if (!this.config().enabled) {
            return;
        }
        this.look(now);
        int first = Math.max(0, Math.min(this.field.firstVisible(), this.text.length())), last = this.text.length();
        while (last > first && on.textWidth(this.text.substring(first, last)) > this.field.visibleWidth()) {
            last--;
        }
        if (this.config().highlight && this.isCommand()) {
            for (Span span : this.colored()) {
                int start = Math.max(first, span.start), end = Math.min(last, span.end);
                if (start < end) {
                    on.text(this.text.substring(start, end), this.x(on, first, start), this.field.y(), span.kind);
                }
            }
        }
        Suggestions suggestions = this.popup.suggestions();
        if (this.popup.isOpen()) {
            if (this.config().ghostText && this.applied == null && this.cursor == this.text.length() && last == this.text.length()) {
                String whole = this.popup.selected().text, typed = this.text.substring(Math.min(suggestions.start, this.text.length()));
                if (whole.length() > typed.length() && Suggestions.startsWith(whole, typed)) {
                    on.text(whole.substring(typed.length()), this.x(on, first, last), this.field.y(), this.config().ghostColor);
                }
            }
            this.popup.draw(on, this.config(), this.x(on, first, Math.min(Math.max(suggestions.start, first), last)), this.field.y() - 3, mouseX, mouseY);
        } else if (this.config().errors && this.isCommand() && this.applied == null && this.mod.command.suggest(this.before()) == null) {
            this.drawHelp(on, this.x(on, first, Math.min(Math.max(this.before().lastIndexOf(' ') + 1, first), last)));
        }
    }

    private int x(Surface on, int first, int position) {
        return this.field.x() + on.textWidth(this.text.substring(first, position));
    }

    /** Why the command is wrong, or what comes next. Only servers that sent their commands make this possible. */
    private List<String> help() {
        if (this.details != null && this.before().equals(this.detailsFor) && !this.details.error.isEmpty()) {
            return Collections.singletonList(this.details.error);
        }
        CommandTree tree = this.mod.session.tree();
        if (tree == null) {
            return Collections.emptyList();
        }
        ParsedCommand parsed = ParsedCommand.parse(tree, this.before());
        return parsed.error >= 0 ? Collections.<String>emptyList() : tree.usage(parsed.parent);
    }

    private void drawHelp(Surface on, int x) {
        List<String> lines = new ArrayList<String>();
        for (String line : this.help()) {
            lines.addAll(Popup.wrap(on, line, on.width() - 4));
        }
        boolean wrong = this.details != null && this.before().equals(this.detailsFor) && !this.details.error.isEmpty();
        int width = 0;
        for (String line : lines) {
            width = Math.max(width, on.textWidth(line) + 2);
        }
        x = Math.max(0, Math.min(x - 1, on.width() - width));
        int count = Math.min(lines.size(), this.config().lines), top = this.field.y() - 3 - count * Popup.LINE;
        if (count > 0) {
            on.box(x, top, x + width, top + count * Popup.LINE, this.config().backgroundColor);
        }
        for (int line = 0; line < count; line++) {
            on.text(lines.get(line), x + 1, top + 2 + line * Popup.LINE, wrong ? this.config().errorColor : this.config().textColor);
        }
    }

    /** The whole text in pieces, with their colors in the place of their kinds. */
    private List<Span> colored() {
        List<Span> spans;
        if (this.details != null && this.text.equals(this.detailsFor)) {
            spans = new ArrayList<Span>(this.details.spans);
            if (this.details.errorAt >= 0) {
                spans.add(new Span(this.details.errorAt, this.text.length(), Span.ERROR));
            }
        } else if (this.mod.session.tree() != null) {
            spans = ParsedCommand.parse(this.mod.session.tree(), this.text).spans;
        } else {
            spans = words(this.text);
        }
        List<Span> colored = new ArrayList<Span>();
        int at = 0, argument = 0;
        for (Span span : spans) {
            int start = Math.max(at, span.start), end = Math.min(this.text.length(), span.end);
            if (start >= end) {
                continue;
            }
            if (start > at) {
                colored.add(new Span(at, start, this.config().literalColor));
            }
            int[] colors = this.config().argumentColors;
            colored.add(new Span(start, end, span.kind == Span.ERROR ? this.config().errorColor : span.kind == Span.LITERAL ? this.config().literalColor : colors[argument++ % colors.length]));
            at = end;
        }
        if (at < this.text.length()) {
            colored.add(new Span(at, this.text.length(), this.config().literalColor));
        }
        return colored;
    }

    /** Where nobody tells what the words mean, every one after the first is an argument. */
    static List<Span> words(String text) {
        List<Span> words = new ArrayList<Span>();
        for (int at = 0; at < text.length(); ) {
            int end = text.indexOf(' ', at);
            end = end < 0 ? text.length() : end;
            if (end > at) {
                words.add(new Span(at, end, at == 0 ? Span.LITERAL : Span.ARGUMENT));
            }
            at = end + 1;
        }
        return words;
    }

    /** The server's commands are other ones now. */
    void treeChanged() {
        this.details = null;
        this.asked = null;
        this.fromServer = false;
        this.applied = null;
        this.tabbed = false;
        this.popup.set(Suggestions.NONE, false);
        if (this.text != null && this.config().enabled) {
            this.refresh();
        }
    }

    /** For the tests with the real game, which read this from a file. */
    String describe() {
        StringBuilder out = new StringBuilder("text=").append(this.field.text()).append("\ncursor=").append(this.field.cursor()).append("\nopen=").append(this.popup.isOpen())
            .append("\nstart=").append(this.popup.suggestions().start).append("\nselected=").append(this.popup.selectedIndex()).append("\nserver=").append(this.fromServer).append("\nplace=").append(this.popup.place());
        if (this.details != null && this.detailsFor.equals(this.text)) {
            out.append("\nerrorAt=").append(this.details.errorAt).append("\nerror=").append(this.details.error);
        }
        if (this.text != null && this.isCommand()) {
            for (String help : this.help()) {
                out.append("\nhelp=").append(help);
            }
        }
        int left = 200;
        for (Suggestion suggestion : this.popup.suggestions().list) {
            out.append("\n- ").append(suggestion);
            if (--left == 0) {
                break;
            }
        }
        return out.append('\n').toString();
    }
}
