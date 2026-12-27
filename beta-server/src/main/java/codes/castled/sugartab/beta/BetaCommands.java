package codes.castled.sugartab.beta;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.logging.Level;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** No server internals or new packets. Only shows what a permission allows or the owner has listed. */
public final class BetaCommands extends JavaPlugin {
    // Bukkit breaks chat at 320 pixels, and no character of a label is wider than 6. A broken line can't be read back.
    private static final int LINE = 53;
    // SugarTab doesn't take more
    private static final int MOST = 256;
    private static final String LABEL = "[a-z0-9_-]{1,32}";
    // The client listens for a minute. Stop a bit earlier, or late lines would show up in its chat.
    private static final int LIVE_SECONDS = 57;

    private final Map<String, Request> requests = new HashMap<String, Request>();
    private List<String> entries = Collections.emptyList();

    @Override
    public void onEnable() {
        final File file = new File(getDataFolder(), "commands.txt");
        if (file.exists()) read(file);
        else getServer().getScheduler().scheduleSyncDelayedTask(this, new Runnable() { // the other plugins are ready by then
            @Override
            public void run() {
                write(file);
                read(file);
            }
        });
        getServer().getScheduler().scheduleSyncRepeatingTask(this, new Runnable() {
            @Override
            public void run() {
                refresh();
            }
        }, 20, 20);
    }

    private void read(File file) {
        try {
            this.entries = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to read " + file, e);
        }
    }

    /** Few plugins of that time gave their commands a permission. The others are prepared, but only the owner can say who may see them. */
    private void write(File file) {
        List<String> lines = new ArrayList<String>(Arrays.asList(
            "# Which commands SugarTab may suggest. Restart the server after a change.",
            "",
            "# Every command with a permission of its own, to the players who have it",
            "auto",
            "",
            "# Other commands: name, plugin, and the permission a player needs to see it. * is for everyone",
            "stsync SugarTabBeta *",
            "tabcommands SugarTabBeta *"));
        Collection<String> others = new TreeSet<String>();
        for (Plugin plugin : getServer().getPluginManager().getPlugins()) {
            if (plugin == this) continue;
            for (String name : names(plugin)) {
                PluginCommand target = getServer().getPluginCommand(name);
                if (target != null && target.getPlugin() == plugin && isEmpty(target.getPermission()) && name.matches(LABEL)) {
                    others.add("# " + name + " " + plugin.getDescription().getName() + " *");
                }
            }
        }
        if (!others.isEmpty()) {
            lines.add("");
            lines.add("# These have no permission of their own. Remove the # in front of those that players may see.");
            lines.addAll(others);
        }
        try {
            Files.createDirectories(getDataFolder().toPath());
            Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to write " + file, e);
        }
    }

    @Override
    public void onDisable() {
        this.requests.clear();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player) || args.length != 1 || !args[0].matches("[12]")) return false;
        Player player = (Player) sender;
        long now = System.nanoTime();
        Request previous = this.requests.get(player.getName());
        if (previous != null && now - previous.start < 2_000_000_000L) return true;
        Request request = new Request(player, now, "2".equals(args[0]));
        this.requests.put(player.getName(), request);
        request.answer(labels(player));
        return true;
    }

    private void refresh() {
        if (this.requests.isEmpty()) return;
        List<Player> online = Arrays.asList(getServer().getOnlinePlayers());
        long now = System.nanoTime();
        for (Iterator<Request> all = this.requests.values().iterator(); all.hasNext();) {
            Request request = all.next();
            // The client forgets its list in another world, and players compare by name only.
            if (now - request.start >= (request.live ? LIVE_SECONDS : 2) * 1_000_000_000L
                || !has(online, request.player) || request.player.getWorld() != request.world) {
                all.remove();
            } else if (request.live) {
                try {
                    request.answer(labels(request.player));
                } catch (RuntimeException e) {
                    getServer().getLogger().log(Level.WARNING, "[SugarTabBeta] Stopped updating " + request.player.getName(), e);
                    all.remove();
                }
            }
        }
    }

    private static boolean has(List<Player> online, Player player) {
        for (Player other : online) {
            if (other == player) return true;
        }
        return false;
    }

    private Collection<String> labels(Player player) {
        Collection<String> labels = new TreeSet<String>();
        for (String raw : this.entries) {
            String[] fields = raw.trim().split("\\s+");
            if (fields.length == 1 && "auto".equals(fields[0])) {
                addPermitted(player, labels);
                continue;
            }
            if (fields.length != 3) continue;
            PluginCommand target = getServer().getPluginCommand(fields[0]);
            if (target == null || !target.getPlugin().getDescription().getName().equals(fields[1])) continue;
            if (!"*".equals(fields[2]) && !player.hasPermission(fields[2])) continue;
            add(player, labels, fields[0], target);
        }
        return labels;
    }

    /** Commands without a permission may have rules only their plugin knows, so those need a line of their own. */
    private void addPermitted(Player player, Collection<String> labels) {
        for (Plugin plugin : getServer().getPluginManager().getPlugins()) {
            for (String name : names(plugin)) {
                PluginCommand target = getServer().getPluginCommand(name);
                if (target == null || target.getPlugin() != plugin || isEmpty(target.getPermission())) continue;
                add(player, labels, name, target);
                for (String alias : target.getAliases()) {
                    if (getServer().getPluginCommand(alias) == target) add(player, labels, alias, target);
                }
            }
        }
    }

    private static Collection<String> names(Plugin plugin) {
        Collection<String> names = new ArrayList<String>();
        Object commands = plugin.getDescription().getCommands();
        if (commands instanceof Map) {
            for (Object name : ((Map<?, ?>) commands).keySet()) names.add(String.valueOf(name));
        }
        return names;
    }

    private static boolean isEmpty(String permission) {
        return permission == null || permission.isEmpty();
    }

    private static void add(Player player, Collection<String> labels, String label, PluginCommand target) {
        String permission = target.getPermission();
        if (label.matches(LABEL) && target.isRegistered() && target.getPlugin().isEnabled()
            && (isEmpty(permission) || player.hasPermission(permission))) labels.add(label);
    }

    private static final class Request {
        private final Player player;
        private final World world;
        private final long start;
        private final boolean live;
        private List<String> last;

        private Request(Player player, long start, boolean live) {
            this.player = player;
            this.world = player.getWorld();
            this.start = start;
            this.live = live;
        }

        private void answer(Collection<String> labels) {
            List<String> now = new ArrayList<String>(labels);
            if (now.equals(this.last)) return;
            this.last = now;
            String prefix = this.live ? "SugarTab2: " : "SugarTab1: ";
            StringBuilder line = new StringBuilder(prefix);
            for (String label : now.subList(0, Math.min(now.size(), MOST))) {
                if (line.length() + label.length() + 1 > LINE) {
                    this.player.sendMessage(line.toString());
                    line = new StringBuilder(prefix);
                }
                if (line.length() > prefix.length()) line.append(' ');
                line.append(label);
            }
            if (line.length() > prefix.length()) this.player.sendMessage(line.toString());
            this.player.sendMessage(prefix + ".");
        }
    }
}
