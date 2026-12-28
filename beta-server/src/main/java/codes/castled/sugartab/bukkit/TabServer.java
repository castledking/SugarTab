package codes.castled.sugartab.bukkit;

import codes.castled.sugartab.protocol.In;
import codes.castled.sugartab.protocol.Out;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.logging.Level;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

/**
 * SugarTab protocol for 1.3.2 and up. Before 1.13 the server answers Tab on "/". Newer servers send each player's
 * command list themselves, but older clients behind a translator still need the names over the SugarTab channel.
 */
final class TabServer implements PluginMessageListener, Runnable {
    private static final String CHANNEL = "sugartab:v1";
    private static final int VERSION = 1, HELLO = 1, REQUEST = 2, STOP = 3, WELCOME = 1, ANSWER = 3;
    /** Every request waits for the next look, so nobody gets more answers than this. */
    private static final int PER_SECOND = 10, LOOK = 20 / PER_SECOND;
    private static final int LONGEST_TEXT = 256, LONGEST_MESSAGE = 30_000;

    private final SugarTabPlugin plugin;
    private final Completer completer;
    private final ModernCommands modern;
    private final Map<Player, Peer> peers = new ConcurrentHashMap<Player, Peer>();
    private final Map<List<String>, CommandTreeData> trees = new LinkedHashMap<List<String>, CommandTreeData>(16, .75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<List<String>, CommandTreeData> eldest) {
            return this.size() > 16;
        }
    };
    private final Usages usages;
    private int looks, known;
    private String blockedBy;
    private boolean told;

    TabServer(SugarTabPlugin plugin) {
        this.plugin = plugin;
        this.modern = Old.exists("org.bukkit.event.player.PlayerCommandSendEvent") ? new ModernCommands(plugin, this) : null;
        this.completer = Completer.of(plugin, this.modern != null ? this.modern : new LegacyCommands(plugin.getServer()));
        this.usages = new Usages(plugin.getServer());
    }

    void start() {
        this.plugin.getCommand("stsync").setPermission("sugartab.status"); // nobody needs to type this here
        this.plugin.getServer().getMessenger().registerIncomingPluginChannel(this.plugin, CHANNEL, this);
        this.plugin.getServer().getMessenger().registerOutgoingPluginChannel(this.plugin, CHANNEL);
        this.plugin.getServer().getScheduler().scheduleSyncRepeatingTask(this.plugin, this, LOOK, LOOK);
    }

    String status() {
        this.blockedBy = PacketPlugins.changesTab(this.plugin.getServer());
        if (this.blockedBy != null) {
            return "SugarTab: off, because " + this.blockedBy + " changes the answers to Tab with ProtocolLib. Players get those answers, without descriptions.";
        }
        int greeted = 0;
        for (Peer peer : this.peers.values()) {
            if (peer.labels != null) greeted++;
        }
        return "SugarTab: " + greeted + " of " + Old.online(this.plugin.getServer()).size() + " players use it. It asks on its own on this version.";
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!CHANNEL.equals(channel)) return;
        try {
            In in = new In(message);
            int type = in.number();
            if (type == STOP) {
                this.peers.remove(player);
            } else if (type == HELLO) {
                int oldest = in.number(), newest = in.number();
                in.text();
                if (oldest > VERSION || newest < VERSION) return;
                long known = in.fixed();
                Peer peer = this.peers.computeIfAbsent(player, Peer::new);
                peer.known = known;
                peer.request = null;
                peer.hello = true;
            } else if (type == REQUEST) {
                int id = in.number();
                String text = in.text();
                Peer peer = this.peers.get(player);
                if (peer != null && text.startsWith("/") && text.length() <= LONGEST_TEXT) peer.request = new Request(id, text);
            }
        } catch (IllegalArgumentException e) {
            // not from SugarTab, or broken. The client keeps working without an answer
        }
    }

    /** Several times per second, on the main thread. */
    @Override
    public void run() {
        boolean compare = ++this.looks % PER_SECOND == 0;
        if (this.peers.isEmpty()) return;
        Map<String, Command> commands = null;
        if (compare) {
            this.blockedBy = PacketPlugins.changesTab(this.plugin.getServer());
            if (this.blockedBy != null && !this.told) {
                this.told = true;
                this.plugin.getServer().getLogger().info("[SugarTab] " + this.status().substring("SugarTab: ".length()));
            }
            commands = Old.allCommands(this.plugin.getServer());
            int size = commands.size();
            if (size != this.known) { // a plugin came or went
                this.known = size;
                this.trees.clear();
            }
        }
        for (Iterator<Peer> all = this.peers.values().iterator(); all.hasNext();) {
            Peer peer = all.next();
            if (!peer.player.isOnline()) {
                all.remove();
                continue;
            }
            try {
                this.look(peer, commands);
            } catch (RuntimeException e) {
                this.plugin.getServer().getLogger().log(Level.WARNING, "[SugarTab] Stopped helping " + peer.player.getName(), e);
                all.remove();
            }
        }
    }

    private void look(final Peer peer, Map<String, Command> commands) {
        long now = System.nanoTime();
        if (peer.hello) {
            if (peer.greeted != 0 && now - peer.greeted < 1_000_000_000L) return;
            peer.hello = false;
            peer.greeted = now;
            peer.labels = null;
            peer.paperFilter = null;
            if (commands == null) commands = Old.allCommands(this.plugin.getServer());
            peer.visible = visible(peer.player, commands);
            this.greet(peer);
            return;
        }
        if (peer.labels == null || this.blockedBy != null) return;
        // Refresh even when the player is typing fast enough to send a request every time.
        if (commands != null) {
            int visible = visible(peer.player, commands);
            if (visible != peer.visible) {
                peer.visible = visible;
                final int revision = ++peer.revision;
                if (this.modern != null) {
                    this.modern.refresh(peer.player);
                    return;
                }
                this.completer.complete(peer.player, "/", new Completer.Answer() {
                    @Override
                    public void completed(List<String> words) {
                        List<String> labels = labels(words);
                        if (!current(peer, revision) || peer.labels.equals(labels)) return;
                        peer.labels = labels;
                        sendTree(peer, 0);
                    }
                });
            }
        }
        Request request = peer.request;
        if (request != null) {
            peer.request = null;
            this.answer(peer, request);
        }
    }

    /** A Paper reply can arrive after STOP, a world change, or a newer permission check. */
    private boolean current(Peer peer, int revision) {
        return !peer.hello && peer.revision == revision && this.peers.get(peer.player) == peer && this.blockedBy == null;
    }

    /** A number that changes when the player's permissions for commands do. Asking for all the names every second costs more. */
    private static int visible(Player player, Map<String, Command> commands) {
        int hash = 1;
        Map<Command, Boolean> seen = new IdentityHashMap<Command, Boolean>();
        for (Map.Entry<String, Command> entry : commands.entrySet()) {
            Command command = entry.getValue();
            Boolean may = seen.get(command);
            if (may == null) seen.put(command, may = command.testPermissionSilent(player));
            hash += (may ? 1 : 0) * entry.getKey().hashCode() * 31; // the order of the map must not matter
        }
        return hash;
    }

    private void greet(final Peer peer) {
        if (this.blockedBy == null) this.blockedBy = PacketPlugins.changesTab(this.plugin.getServer());
        if (this.blockedBy != null) return; // it hides something that only the old answer leaves out
        final int revision = ++peer.revision;
        if (this.modern != null) {
            this.modern.refresh(peer.player);
            return;
        }
        this.completer.complete(peer.player, "/", new Completer.Answer() {
            @Override
            public void completed(List<String> words) {
                if (current(peer, revision)) update(peer, labels(words));
            }
        });
    }

    boolean listening(Player player) {
        Peer peer = this.peers.get(player);
        return peer != null && peer.greeted != 0 && !peer.hello && this.blockedBy == null;
    }

    void paperFilter(Player player, Predicate<String> filter) {
        Peer peer = this.peers.get(player);
        if (peer != null) peer.paperFilter = filter;
    }

    void commandsSent(Player player, Collection<String> commands) {
        Peer peer = this.peers.get(player);
        if (peer == null || !listening(player)) return;
        Predicate<String> filter = peer.paperFilter;
        peer.paperFilter = null;
        update(peer, labels(commands, filter));
    }

    List<String> commandsFor(Player player) {
        Peer peer = this.peers.get(player);
        return peer == null || peer.hello || this.blockedBy != null ? null : peer.labels;
    }

    private void update(Peer peer, List<String> labels) {
        boolean first = peer.labels == null;
        if (first ? labels.isEmpty() : labels.equals(peer.labels)) return;
        peer.revision++;
        peer.labels = labels;
        if (first) send(peer.player, new Out().number(WELCOME).number(VERSION).number(PER_SECOND).number(LONGEST_TEXT).bytes());
        sendTree(peer, first ? peer.known : 0);
    }

    static List<String> labels(Collection<String> words) {
        return labels(words, null);
    }

    static List<String> labels(Collection<String> words, Predicate<String> filter) {
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String word : words) {
            String label = word.startsWith("/") ? word.substring(1) : word;
            if (!label.isEmpty() && label.indexOf(' ') < 0 && (filter == null || filter.test(label))) unique.add(label);
        }
        List<String> labels = new ArrayList<>(unique);
        Collections.sort(labels, String.CASE_INSENSITIVE_ORDER);
        return labels;
    }

    private void sendTree(Peer peer, long known) {
        CommandTreeData tree = this.trees.get(peer.labels);
        if (tree == null) {
            Map<String, Command> commands = this.modern == null ? Old.allCommands(this.plugin.getServer()) : null;
            CommandTreeData.Builder builder = new CommandTreeData.Builder();
            for (String label : peer.labels) {
                Command command = this.modern == null ? commands.get(label) : this.modern.command(label);
                if (command == null && commands != null) command = commands.get(label.toLowerCase(java.util.Locale.ROOT));
                builder.add(label, command == null ? Usages.UNKNOWN : this.usages.of(command));
            }
            this.trees.put(peer.labels, tree = builder.build());
        }
        if (tree.id == known) return;
        for (byte[] part : tree.messages(LONGEST_MESSAGE)) send(peer.player, part);
    }

    private void answer(final Peer peer, final Request request) {
        final int revision = peer.revision;
        int space = request.text.indexOf(' ');
        if (space > 0 && !listed(peer.labels, request.text.substring(1, space))) {
            send(peer.player, unknown(request.id));
            return;
        }
        this.completer.complete(peer.player, request.text, new Completer.Answer() {
            @Override
            public void completed(List<String> words) {
                if (!current(peer, revision)) return;
                send(peer.player, encode(request.id, request.text, space < 0 ? roots(peer.labels, words) : words));
            }
        });
    }

    // A plugin may hide a command from "/" but still answer a narrower prefix.
    static List<String> roots(List<String> labels, List<String> words) {
        List<String> visible = new ArrayList<String>();
        for (String word : words) {
            if (listed(labels, word.startsWith("/") ? word.substring(1) : word)) visible.add(word);
        }
        return visible;
    }

    static boolean listed(List<String> labels, String label) {
        return Collections.binarySearch(labels, label, String.CASE_INSENSITIVE_ORDER) >= 0;
    }

    /** Treat commands hidden from this player exactly like an unknown name. The first character after "/" is at 1. */
    static byte[] unknown(int id) {
        return new Out().number(ANSWER).number(id).number(0).number(0).number(0).number(0).number(2).text("Unknown command").bytes();
    }

    /** The old answer means the last word. The first one comes with its slash. */
    static byte[] encode(int id, String text, List<String> words) {
        int start = text.lastIndexOf(' ') + 1;
        if (start == 0) start = 1;
        Out list = new Out();
        int count = 0;
        for (String word : words) {
            if (start == 1 && word.startsWith("/")) word = word.substring(1);
            if (word.isEmpty()) continue;
            byte[] entry = new Out().text(word).text("").bytes(); // the client knows the descriptions from the tree
            if (list.size() + entry.length > LONGEST_MESSAGE - 64) break;
            list.raw(entry);
            count++;
        }
        Out out = new Out().number(ANSWER).number(id);
        if (count == 0) out.number(0).number(0);
        else out.number(start).number(text.length());
        return out.number(count).raw(list.bytes()).number(0).number(0).text("").bytes();
    }

    /** Bukkit only sends to who has registered the channel, which SugarTab's HELLO says as clearly. */
    private void send(Player player, byte[] message) {
        if (!player.isOnline()) return;
        if (!player.getListeningPluginChannels().contains(CHANNEL)) {
            try {
                Method add = player.getClass().getMethod("addChannel", String.class);
                add.invoke(player, CHANNEL);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Unable to open the channel", e);
            }
        }
        player.sendPluginMessage(this.plugin, CHANNEL, message);
    }

    private static final class Peer {
        private final Player player;
        private volatile boolean hello;
        private volatile Request request;
        private volatile long known;
        private long greeted;
        private int visible, revision;
        private Predicate<String> paperFilter;
        /** The commands that the client has, or null before the welcome. */
        private List<String> labels;

        private Peer(Player player) {
            this.player = player;
        }
    }

    private static final class Request {
        private final int id;
        private final String text;

        private Request(int id, String text) {
            this.id = id;
            this.text = text;
        }
    }
}
