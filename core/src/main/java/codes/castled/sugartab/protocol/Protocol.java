package codes.castled.sugartab.protocol;

import codes.castled.sugartab.Span;
import codes.castled.sugartab.Suggestion;
import codes.castled.sugartab.Suggestions;
import codes.castled.sugartab.command.CommandTree;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * What SugarTab and a server that knows it say to each other. docs/protocol.md describes every byte. The client always
 * speaks first, so nobody else ever gets one of these messages from a server.
 */
public final class Protocol {
    /** Old versions allow 20 letters, and versions since 1.13 need a namespace. */
    public static final String CHANNEL = "sugartab:v1";
    public static final int VERSION = 1;

    public static final int HELLO = 1, REQUEST = 2, STOP = 3;
    public static final int WELCOME = 1, TREE = 2, ANSWER = 3;

    /** No server needs more, and nobody can make the client unpack more. */
    private static final int MOST_PARTS = 256, MOST_TREE = 16 << 20;

    private Protocol() {
    }

    /** @param tree the one that the client still has from before, or 0 */
    public static byte[] hello(String client, long tree) {
        return new Out().number(HELLO).number(VERSION).number(VERSION).text(client).fixed(tree).bytes();
    }

    /** @param text the text up to the cursor */
    public static byte[] request(int id, String text) {
        return new Out().number(REQUEST).number(id).text(text).bytes();
    }

    public static byte[] stop() {
        return new Out().number(STOP).bytes();
    }

    /** What a server allows. */
    public static final class Welcome {
        public final int version, requestsPerSecond, longestText;

        Welcome(int version, int requestsPerSecond, int longestText) {
            this.version = version;
            this.requestsPerSecond = requestsPerSecond;
            this.longestText = longestText;
        }
    }

    static Welcome welcome(In in) {
        return new Welcome(in.number(), in.number(), in.number());
    }

    /** What a server says about a command. */
    public static final class Answer {
        public final int id;
        public final Suggestions suggestions;
        public final List<Span> spans;
        /** Where the command cannot be understood, or -1. */
        public final int errorAt;
        /** Why, or an empty text. */
        public final String error;

        Answer(int id, Suggestions suggestions, List<Span> spans, int errorAt, String error) {
            this.id = id;
            this.suggestions = suggestions;
            this.spans = spans;
            this.errorAt = errorAt;
            this.error = error;
        }
    }

    static Answer answer(In in) {
        int id = in.number(), start = in.number(), end = in.number();
        List<Suggestion> list = new ArrayList<Suggestion>();
        for (int left = in.count(2); left > 0; left--) {
            list.add(new Suggestion(in.text(), in.text()));
        }
        List<Span> spans = new ArrayList<Span>();
        for (int left = in.count(3); left > 0; left--) {
            int from = in.number();
            spans.add(new Span(from, from + in.number(), in.number()));
        }
        int errorAt = in.number() - 1;
        String error = in.text();
        if (start < 0 || end < start) {
            throw new IllegalArgumentException("Bad range");
        }
        return new Answer(id, new Suggestions(start, end, list), Collections.unmodifiableList(spans), errorAt, error);
    }

    /** Puts the parts of a tree together. They come in order. */
    static final class TreeParts {
        private long id;
        private int next;
        private Out packed = new Out();

        /** The whole packed tree, or null when there are more parts. */
        byte[] add(In in) {
            long id = in.fixed();
            int part = in.number(), parts = in.number();
            if (parts < 1 || parts > MOST_PARTS || part < 0 || part >= parts) {
                throw new IllegalArgumentException("Part " + part + " of " + parts);
            }
            if (part == 0) {
                this.id = id;
                this.next = 0;
                this.packed = new Out();
            } else if (id != this.id || part != this.next) {
                return null; // a rest of one that a newer one replaced
            }
            this.packed.raw(in.rest());
            this.next++;
            if (this.next < parts) {
                return null;
            }
            byte[] whole = this.packed.bytes();
            this.packed = new Out();
            return whole;
        }

        long id() {
            return this.id;
        }
    }

    public static CommandTree tree(byte[] packed) {
        In in = new In(unpack(packed));
        String[] texts = new String[in.count(1)];
        for (int i = 0; i < texts.length; i++) {
            texts[i] = in.text();
        }
        int count = in.count(3);
        List<CommandTree.Node> nodes = new ArrayList<CommandTree.Node>(count);
        for (int i = 0; i < count; i++) {
            int flags = in.number(), kind = flags & 3;
            String literal = kind == 1 ? texts[in.number()] : null, argument = null, type = "";
            int shape = 0;
            double least = Double.NEGATIVE_INFINITY, most = Double.POSITIVE_INFINITY;
            if (kind == 2) {
                argument = texts[in.number()];
                type = texts[in.number()];
                shape = in.number();
            }
            if ((flags & 32) != 0) {
                least = Double.longBitsToDouble(in.fixed());
                most = Double.longBitsToDouble(in.fixed());
            }
            String description = (flags & 16) != 0 ? texts[in.number()] : "";
            int[] children = new int[in.count(1)];
            for (int child = 0; child < children.length; child++) {
                children[child] = in.number();
            }
            nodes.add(new CommandTree.Node(literal, argument, type, shape, least, most, (flags & 4) != 0, description, children, (flags & 8) != 0 ? in.number() : -1));
        }
        return new CommandTree(nodes, 0);
    }

    private static byte[] unpack(byte[] packed) {
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(packed);
            Out out = new Out();
            byte[] buffer = new byte[8192];
            while (!inflater.finished()) {
                int read = inflater.inflate(buffer);
                if (read == 0 && (inflater.needsInput() || inflater.needsDictionary()) || out.size() + read > MOST_TREE) {
                    throw new IllegalArgumentException("Cannot unpack the commands");
                }
                out.raw(buffer, read);
            }
            return out.bytes();
        } catch (DataFormatException e) {
            throw new IllegalArgumentException(e);
        } finally {
            inflater.end();
        }
    }
}
