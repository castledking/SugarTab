package codes.castled.sugartab.protocol;

import codes.castled.sugartab.command.CommandTree;

/** The conversation with one server. Without a welcome, the client asks for nothing. */
public final class Session {
    private final Protocol.TreeParts parts = new Protocol.TreeParts();
    private Protocol.Welcome welcome;
    private CommandTree tree;
    private long treeId;
    private int lastId;

    /** What to do after a message. */
    public interface Listener {
        void answered(Protocol.Answer answer);

        void treeChanged();
    }

    public boolean welcomed() {
        return this.welcome != null;
    }

    public Protocol.Welcome welcome() {
        return this.welcome;
    }

    /** Null until the server sent it. */
    public CommandTree tree() {
        return this.tree;
    }

    public byte[] hello(String client) {
        return Protocol.hello(client, this.treeId);
    }

    /** A new request. Answers to older ones do not count anymore. */
    public byte[] request(String text) {
        return Protocol.request(++this.lastId, text);
    }

    /** Whatever comes in, this never throws, and never believes anything that does not fit together. */
    public void receive(byte[] message, Listener listener) {
        try {
            In in = new In(message);
            int type = in.number();
            if (type == Protocol.WELCOME) {
                Protocol.Welcome welcome = Protocol.welcome(in);
                this.welcome = welcome.version == Protocol.VERSION && welcome.requestsPerSecond > 0 ? welcome : null;
            } else if (this.welcome == null) {
                return;
            } else if (type == Protocol.TREE) {
                byte[] whole = this.parts.add(in);
                if (whole != null) {
                    this.tree = Protocol.tree(whole);
                    this.treeId = this.parts.id();
                    listener.treeChanged();
                }
            } else if (type == Protocol.ANSWER) {
                Protocol.Answer answer = Protocol.answer(in);
                if (answer.id == this.lastId) {
                    listener.answered(answer);
                }
            }
        } catch (RuntimeException e) { // also indices that are out of range
            System.err.println("[SugarTab] The server sent something wrong: " + e);
        }
    }
}
