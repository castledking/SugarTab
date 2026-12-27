package codes.castled.sugartab.command;

import codes.castled.sugartab.Suggestion;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The commands that a server has for this player, as the server described them. Knows which words belong together and
 * what can come next. Everything that needs the server's knowledge, like items or homes, is left to the server.
 */
public final class CommandTree {
    /** How much of the text an argument takes. */
    public static final int WORD = 0, REST = 1, QUOTABLE = 2, NESTED = 3, WORDS = 4;

    public static final class Node {
        /** Null for the root and for arguments. */
        public final String literal;
        /** The name of an argument, or null. */
        public final String argument;
        /** What kind of argument it is, like minecraft:integer. */
        public final String type;
        /** {@link #WORD} and so on. {@link #WORDS} + 2 are two words, as for coordinates. */
        public final int shape;
        public final double least, most;
        public final boolean executable;
        public final String description;
        final int[] childIndices;
        final int redirect;
        private List<Node> children = Collections.emptyList();

        public Node(String literal, String argument, String type, int shape, double least, double most, boolean executable, String description, int[] children, int redirect) {
            this.literal = literal;
            this.argument = argument;
            this.type = type;
            this.shape = shape;
            this.least = least;
            this.most = most;
            this.executable = executable;
            this.description = description;
            this.childIndices = children;
            this.redirect = redirect;
        }

        public List<Node> children() {
            return this.children;
        }

        public int[] childIndices() {
            return this.childIndices.clone();
        }

        /** -1 when it does not go on somewhere else. */
        public int redirect() {
            return this.redirect;
        }

        @Override
        public String toString() {
            return this.literal != null ? this.literal : "...".equals(this.argument) ? this.argument : "<" + this.argument + ">"; // dots: nobody knows
        }
    }

    public final Node root;

    /** @throws IllegalArgumentException when the nodes do not fit together */
    public CommandTree(List<Node> nodes, int root) {
        for (Node node : nodes) {
            List<Node> children = new ArrayList<Node>(node.childIndices.length);
            for (int child : node.childIndices) {
                children.add(at(nodes, child));
            }
            node.children = children;
        }
        for (Node node : nodes) {
            if (node.redirect >= 0) {
                node.children = at(nodes, node.redirect).children; // the target may have been filled later than this one
            }
        }
        this.root = at(nodes, root);
    }

    private static Node at(List<Node> nodes, int index) {
        if (index < 0 || index >= nodes.size()) {
            throw new IllegalArgumentException("There is no node " + index);
        }
        return nodes.get(index);
    }

    /** What can come after this node, except for literals, which are suggestions anyway. */
    public List<String> usage(Node parent) {
        List<String> lines = new ArrayList<String>();
        for (Node child : parent.children) {
            if (child.literal == null) {
                lines.add(this.usage(child, parent.executable, 4));
            }
        }
        return lines;
    }

    private String usage(Node node, boolean optional, int depth) {
        String own = optional ? "[" + node + "]" : node.toString();
        if (node.redirect >= 0 || depth == 0) {
            return node.children.isEmpty() ? own : own + " ...";
        }
        if (node.children.isEmpty()) {
            return own;
        }
        if (node.children.size() == 1) {
            return own + " " + this.usage(node.children.get(0), node.executable, depth - 1);
        }
        java.util.Set<String> next = new java.util.LinkedHashSet<String>();
        for (Node child : node.children) {
            next.add(child.toString());
        }
        StringBuilder all = new StringBuilder();
        for (String text : next) {
            all.append(all.length() == 0 ? "" : "|").append(text);
        }
        return own + " " + (node.executable ? "[" + all + "]" : next.size() == 1 ? all.toString() : "(" + all + ")");
    }

    /** The literals that can come after these nodes and start with what was typed. */
    public static List<Suggestion> literals(List<Node> parents, String typed) {
        List<Suggestion> matches = new ArrayList<Suggestion>();
        for (Node parent : parents) {
            for (Node child : parent.children) {
                if (child.literal != null && child.literal.regionMatches(true, 0, typed, 0, typed.length())) {
                    matches.add(new Suggestion(child.literal, child.description));
                }
            }
        }
        return matches;
    }
}
