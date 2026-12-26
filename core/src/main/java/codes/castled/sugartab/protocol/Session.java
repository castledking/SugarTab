package codes.castled.sugartab.protocol;

import codes.castled.sugartab.command.CommandTree;

/** The conversation with one server. Without a welcome, the client asks for nothing. */
public final class Session {
    private Protocol.TreeParts parts = new Protocol.TreeParts();
    private Protocol.Welcome welcome;
    private CommandTree tree;
    private long treeId;
    private int lastId;
    private boolean pending;

    /** Do not reuse a request id or command list after a proxy transfer. */
    public void reset() {
        this.welcome = null;
        this.tree = null;
        this.treeId = 0;
        this.pending = false;
        this.parts = new Protocol.TreeParts();
    }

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
        this.pending = true;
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
                    this.pending = false;
                    listener.treeChanged();
                }
            } else if (type == Protocol.ANSWER) {
                Protocol.Answer answer = Protocol.answer(in);
                if (this.pending && answer.id == this.lastId) {
                    this.pending = false;
                    listener.answered(answer);
                }
            }
        } catch (RuntimeException e) { // also indices that are out of range
            System.err.println("[SugarTab] The server sent something wrong: " + e);
        }
    }
}
