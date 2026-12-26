package codes.castled.sugartab.command;

import codes.castled.sugartab.Span;
import codes.castled.sugartab.command.CommandTree.Node;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What a command means, as far as the tree tells. Only says that something is wrong when that is certain, which is when no
 * literal fits, or a number is not one. The server has the last word on everything else.
 */
public final class ParsedCommand {
    public final List<Span> spans;
    /** Where the word at the end of the text starts. */
    public final int lastWord;
    /** What this word belongs to, so its children can be suggested. */
    public final Node parent;
    /** The first position that cannot be right, or -1. */
    public final int error;

    private ParsedCommand(List<Span> spans, int lastWord, Node parent, int error) {
        this.spans = spans;
        this.lastWord = lastWord;
        this.parent = parent;
        this.error = error;
    }

    /** @param text the whole text up to the cursor, with the slash */
    public static ParsedCommand parse(CommandTree tree, String text) {
        return new Parser(text).walk(tree.root, 1, Collections.<Span>emptyList());
    }

    private static final class Parser {
        private final String text;
        /** Commands like execute can go around in circles, and every argument can have several meanings. */
        private int steps = 2_000;

        private Parser(String text) {
            this.text = text;
        }

        /** The meaning that gets furthest, as in Brigadier. */
        private ParsedCommand walk(Node parent, int from, List<Span> before) {
            ParsedCommand best = null;
            String word = this.text.substring(from, this.wordEnd(from));
            for (int pass = 0; pass < 2; pass++) { // a literal goes before an argument
                for (Node child : parent.children()) {
                    if (child.literal != null != (pass == 0) || --this.steps < 0) {
                        continue;
                    }
                    int end;
                    if (child.literal != null) {
                        if (!child.literal.equals(word)) {
                            continue;
                        }
                        end = from + word.length();
                    } else {
                        end = this.argumentEnd(child, from);
                        if (end < 0) {
                            continue;
                        }
                    }
                    List<Span> spans = new ArrayList<Span>(before);
                    if (end > from) {
                        spans.add(new Span(from, end, child.literal != null ? Span.LITERAL : Span.ARGUMENT));
                    }
                    ParsedCommand found;
                    if (end >= this.text.length()) {
                        found = new ParsedCommand(spans, from, parent, -1);
                    } else if (child.children().isEmpty()) {
                        spans.add(new Span(end, this.text.length(), Span.ERROR));
                        found = new ParsedCommand(spans, end, child, end);
                    } else {
                        found = this.walk(child, end + 1, spans);
                    }
                    if (found.error < 0) {
                        return found;
                    }
                    if (best == null || found.error > best.error) {
                        best = found;
                    }
                }
                if (pass == 0 && best != null) {
                    return best;
                }
            }
            if (best != null) {
                return best;
            }
            List<Span> spans = new ArrayList<Span>(before);
            // While the last word is still being typed, it may become something
            boolean unfinished = from + word.length() >= this.text.length() && this.canBecome(parent, word);
            if (word.length() > 0 || !unfinished) {
                spans.add(new Span(from, this.text.length(), unfinished ? Span.LITERAL : Span.ERROR));
            }
            return new ParsedCommand(spans, unfinished ? from : Math.max(from, this.text.lastIndexOf(' ') + 1), parent, unfinished ? -1 : from);
        }

        private boolean canBecome(Node parent, String word) {
            if (word.isEmpty()) {
                return true;
            }
            for (Node child : parent.children()) {
                if (child.literal != null ? child.literal.regionMatches(true, 0, word, 0, word.length()) : word.equals("-") || word.equals("+") || word.equals(".")) {
                    return true;
                }
            }
            return false;
        }

        private int wordEnd(int from) {
            int space = this.text.indexOf(' ', from);
            return space < 0 ? this.text.length() : space;
        }

        /** Where the argument ends, or -1 when this is certainly not one. */
        private int argumentEnd(Node node, int from) {
            int length = this.text.length();
            if (from >= length || node.shape == CommandTree.REST) {
                return length;
            }
            if (node.shape == CommandTree.QUOTABLE && (this.text.charAt(from) == '"' || this.text.charAt(from) == '\'')) {
                return this.quoteEnd(from);
            }
            if (node.shape == CommandTree.NESTED) {
                return this.nestedEnd(from);
            }
            int end = this.wordEnd(from);
            for (int more = node.shape - CommandTree.WORDS; more > 1 && end < length; more--) {
                end = this.wordEnd(end + 1);
            }
            return this.fits(node, this.text.substring(from, end), end == length) ? end : -1;
        }

        private boolean fits(Node node, String word, boolean unfinished) {
            String type = node.type.substring(node.type.indexOf(':') + 1); // brigadier: until 26.4, minecraft: since then
            if (type.equals("bool")) {
                return word.equals("true") || word.equals("false") || unfinished && ("true".startsWith(word) || "false".startsWith(word));
            }
            boolean whole = type.equals("integer") || type.equals("long");
            if (!whole && !type.equals("float") && !type.equals("double")) {
                return true;
            }
            if (unfinished && (word.equals("-") || word.equals("."))) {
                return true;
            }
            for (int i = 0; i < word.length(); i++) {
                char c = word.charAt(i);
                if (c != '-' && c != '.' && (c < '0' || c > '9') || whole && c == '.') {
                    return false;
                }
            }
            try {
                double number = whole ? Long.parseLong(word) : Double.parseDouble(word);
                return number >= node.least && number <= node.most;
            } catch (NumberFormatException e) {
                return false;
            }
        }

        private int quoteEnd(int from) {
            char quote = this.text.charAt(from);
            for (int i = from + 1; i < this.text.length(); i++) {
                if (this.text.charAt(i) == '\\') {
                    i++;
                } else if (this.text.charAt(i) == quote) {
                    return i + 1;
                }
            }
            return this.text.length();
        }

        /** Selectors, items and NBT end at the first space that is not inside of brackets or quotes. */
        private int nestedEnd(int from) {
            int depth = 0;
            for (int i = from; i < this.text.length(); i++) {
                char c = this.text.charAt(i);
                if (c == '"' || c == '\'' && depth > 0) {
                    i = this.quoteEnd(i) - 1;
                } else if (c == '[' || c == '{') {
                    depth++;
                } else if (c == ']' || c == '}') {
                    depth--;
                } else if (c == ' ' && depth <= 0) {
                    return i;
                }
            }
            return this.text.length();
        }
    }
}
