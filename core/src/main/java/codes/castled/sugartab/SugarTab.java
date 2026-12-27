package codes.castled.sugartab;

import codes.castled.sugartab.protocol.Protocol;
import codes.castled.sugartab.protocol.Session;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.regex.Pattern;

/** Everything that is the same in all versions of the game. There is one for each running game. */
public final class SugarTab {
    /** The build reads this line too. */
    public static final String VERSION = "1.0.0";

    private static final Pattern NAME = Pattern.compile("[.*+!~-]?\\w{1,16}"); // proxies for Bedrock players put something in front

    public final Config config;
    final Game game;
    final OwnCommand command = new OwnCommand(this);
    private final String about;
    private final Queue<byte[]> incoming = new ArrayBlockingQueue<byte[]>(272);
    private final Set<String> used = new TreeSet<String>();
    private final Path debug = System.getProperty("sugartab.debug") == null ? null : Paths.get(System.getProperty("sugartab.debug"));
    private String debugged = "";

    Session session = new Session();
    private Pace pace = new Pace();
    private NativeTab nativeTab;
    private boolean connected, greeted;
    private long lastRequest;
    private Chat chat;
    private SettingsView settings;
    private boolean wantsSettings;

    /** @param target the version of the game and the loader, like 1.8.9 forge */
    public SugarTab(Config config, Game game, String target) {
        this.config = config;
        this.game = game;
        this.about = VERSION + " " + target;
        this.nativeTab = new NativeTab(game, this.pace);
    }

    /** The player is in a world of a server now. Also for every other world, as proxies change servers this way. */
    public void joined() {
        // A proxy can switch to an unrelated backend without replacing the connection.
        if (this.connected) this.left();
        this.connected = true;
        this.greeted = false;
    }

    public void left() {
        this.connected = false;
        this.greeted = false;
        this.incoming.clear();
        this.used.clear();
        this.liveLabels = false;
        this.session.reset();
        if (this.chat != null) this.chat.treeChanged();
        this.pace = new Pace();
        this.nativeTab = new NativeTab(this.game, this.pace);
    }

    /** A message on {@link Protocol#CHANNEL}. The only method that any thread may call. */
    public void received(byte[] message) {
        if (message.length <= 30_000) this.incoming.offer(message);
    }

    /** Once per game tick, on the thread that draws. */
    public void tick(long now) {
        if (this.connected && !this.greeted && this.config.enabled && this.config.enhanced) {
            this.greeted = true;
            this.game.send(this.session.hello(this.about));
        }
        for (byte[] message; (message = this.incoming.poll()) != null; ) {
            if (this.connected && this.config.enabled && this.config.enhanced) {
                this.session.receive(message, new Session.Listener() {
                    @Override
                    public void answered(Protocol.Answer answer) {
                        if (SugarTab.this.chat != null) {
                            SugarTab.this.chat.answered(answer);
                        }
                    }

                    @Override
                    public void treeChanged() {
                        if (SugarTab.this.chat != null) {
                            SugarTab.this.chat.treeChanged();
                        }
                    }
                });
            }
        }
        if (this.chat != null) {
            this.chat.tick(now);
        }
        if (this.wantsSettings) {
            this.wantsSettings = false;
            this.game.openSettings();
        }
        if (this.debug != null) {
            this.describe();
        }
    }

    public Chat open(ChatField field) {
        return this.chat = new Chat(this, field);
    }

    public void closed(Chat chat) {
        if (this.chat == chat) {
            this.chat = null;
        }
    }

    /** For the screen with the settings, which has to call {@link #closed(SettingsView)} later. */
    public SettingsView settings() {
        return this.settings = new SettingsView(this);
    }

    public void closed(SettingsView settings) {
        if (this.settings == settings) {
            this.settings = null;
        }
    }

    /** Not right now, as the game still closes its chat after a command. */
    void openSettings() {
        this.wantsSettings = true;
    }

    boolean isConnected() {
        return this.connected;
    }

    /**
     * The player sends a message.
     *
     * @return true when it was for this mod, and must not be sent
     */
    public boolean sent(String text, long now) {
        if (this.command.run(text)) { // also while it is off, or nobody could turn it on again
            return true;
        }
        this.pace.sent(now);
        if (text.startsWith("/") && text.length() > 1) {
            this.used.add(text.substring(1).split(" ", 2)[0]);
        }
        return false;
    }

    /**
     * The answer to {@link Game#askNatively}.
     *
     * @return false when this did not ask, so it is for the game or another mod
     */
    public boolean nativeAnswer(String[] answer) {
        String text = this.nativeTab.answered(answer);
        if (text == null) {
            return false;
        }
        if (this.chat != null && !this.session.welcomed() && this.config.enabled) {
            this.chat.answered(text, answer);
        }
        return true;
    }

    boolean canAsk() {
        return this.session.welcomed() || this.config.askServer && this.game.canAskNatively();
    }

    /** @param text the text up to the cursor */
    boolean ask(String text, long now, boolean pressed) {
        if (this.session.welcomed()) {
            if (!text.startsWith("/") || text.length() > this.session.welcome().longestText || now - this.lastRequest < 1_000 / this.session.welcome().requestsPerSecond + 1) {
                return false;
            }
            this.lastRequest = now;
            return this.game.send(this.session.request(text));
        }
        return this.canAsk() && !text.isEmpty() && this.nativeTab.ask(text, now, pressed);
    }

    /** Names in the list of players that can be names. Some servers put other things there. */
    List<String> players() {
        List<String> names = new ArrayList<String>();
        for (String name : this.game.players()) {
            if (name != null && NAME.matcher(name).matches()) {
                names.add(name);
            }
        }
        return names;
    }

    private boolean liveLabels;

    /** Called on the game thread after a Beta server replaces or expires its label list. */
    public void labelsChanged(boolean live) {
        this.liveLabels = live;
        if (this.chat != null) this.chat.treeChanged();
    }

    /** Commands that worked before, which is all that a client can know when the server says nothing. */
    Collection<String> usedCommands() {
        return this.liveLabels ? java.util.Collections.<String>emptyList() : this.used;
    }

    Collection<String> clientCommands() {
        Set<String> commands = new LinkedHashSet<String>(this.game.clientCommands());
        commands.add(OwnCommand.NAME);
        return commands;
    }

    /** After a setting changed. */
    void configured() {
        if (this.session.welcomed() && !(this.config.enabled && this.config.enhanced)) {
            this.game.send(Protocol.stop());
            this.session.reset();
            this.incoming.clear();
            if (this.chat != null) this.chat.treeChanged();
        }
        if (!this.session.welcomed()) {
            this.greeted = false;
        }
    }

    String level() {
        return this.session.welcomed() ? "with everything from this server" : this.canAsk() ? "with what this server answers to Tab" : "without help from this server";
    }

    private void describe() {
        String now = "level=" + this.level() + "\nconnected=" + this.connected + "\ntree=" + (this.session.tree() != null) + "\n" + (this.chat == null ? "chat=closed\n" : "chat=open\n" + this.chat.describe()) + (this.settings == null ? "" : this.settings.describe());
        if (now.equals(this.debugged)) {
            return;
        }
        this.debugged = now;
        try {
            Path next = this.debug.resolveSibling(this.debug.getFileName() + ".next");
            Files.write(next, now.getBytes(StandardCharsets.UTF_8));
            Files.move(next, this.debug, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
