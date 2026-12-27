package codes.castled.sugartab;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.regex.Pattern;

/**
 * The names of commands that a Beta server with the companion plugin sends as lines in the chat, after {@code /stsync}.
 * These versions have nothing better, neither for requests nor for messages of mods.
 */
public final class SyncedCommands {
    private static final Pattern LINE = Pattern.compile("[a-z0-9_-]{1,32}( [a-z0-9_-]{1,32})*");
    private static final String PREFIX = "SugarTab1: ";

    private final SugarTab mod;
    private final Collection<String> names = new LinkedHashSet<String>(), pending = new LinkedHashSet<String>();
    private long until, expires;
    private boolean subscribed;

    public SyncedCommands(SugarTab mod) {
        this.mod = mod;
    }

    public Collection<String> names() {
        return new ArrayList<String>(this.names);
    }

    private boolean allowed() {
        return this.mod.config.enabled && this.mod.config.enhanced;
    }

    /** The player sends this. Only that makes the client listen for a while. */
    public void sent(String command, long now) {
        if (this.allowed() && (command.equals("/stsync 1") || command.equals("/stsync 2"))) {
            this.names.clear();
            this.pending.clear();
            this.subscribed = command.equals("/stsync 2");
            this.until = now + (this.subscribed ? 60_000 : 5_000);
        }
    }

    /** @return true when nobody needs to see this line of the chat */
    public boolean receive(String line, long now) {
        if (line.startsWith("\u00a7fSugarTab")) {
            line = line.substring(2); // RetroCommands prefixes plain feedback with the default white formatting code
        }
        if (this.until == 0 || now > this.until || !this.allowed() || !line.startsWith(this.subscribed ? "SugarTab2: " : PREFIX)) {
            return false;
        }
        String body = line.substring(PREFIX.length());
        if (body.equals(".")) {
            if (!this.subscribed) {
                this.until = 0;
            }
            this.names.clear();
            this.names.addAll(this.pending);
            this.pending.clear();
            this.expires = this.subscribed ? this.until : now + 60_000;
            this.mod.labelsChanged(this.subscribed);
            this.mod.game.print("SugarTab received " + this.names.size() + " commands.");
            return true;
        }
        if (line.length() > 90 || !LINE.matcher(body).matches()) {
            return false;
        }
        for (String name : body.split(" ")) {
            if (this.pending.size() < 256) {
                this.pending.add(name);
            }
        }
        return true;
    }

    /** Once per game tick. */
    public void tick(long now) {
        if (!this.allowed() || now > this.until) {
            this.until = 0;
            this.pending.clear();
        }
        if (this.expires != 0 && (now >= this.expires || !this.allowed())) {
            this.expires = 0;
            this.names.clear();
            this.mod.labelsChanged(false);
        }
    }

    /** In another world, or none. */
    public void clear() {
        this.until = 0;
        this.expires = 0;
        this.pending.clear();
        this.names.clear();
    }
}
