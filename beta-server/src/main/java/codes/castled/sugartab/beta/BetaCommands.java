package codes.castled.sugartab.beta;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** No server internals or new packets. Owners explicitly opt each plugin command into discovery. */
public final class BetaCommands extends JavaPlugin {
    private final Map<Player, Long> last = new WeakHashMap<Player, Long>();
    private List<String> entries = Collections.emptyList();

    @Override
    public void onEnable() {
        File file = new File(getDataFolder(), "commands.txt");
        try {
            Files.createDirectories(getDataFolder().toPath());
            if (!file.exists()) {
                Files.write(file.toPath(), Arrays.asList("# label plugin permission (use * for a public command)",
                    "stsync SugarTabBeta *", "tabcommands SugarTabBeta *"), StandardCharsets.UTF_8);
            }
            this.entries = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to read " + file, e);
        }
    }

    @Override
    public void onDisable() {
        this.last.clear();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player) || args.length != 1 || !"1".equals(args[0])) return false;
        Player player = (Player) sender;
        long now = System.nanoTime();
        Long previous = this.last.get(player);
        if (previous != null && now - previous < 2_000_000_000L) return true;
        this.last.put(player, now);
        String prefix = "SugarTab1: ";
        StringBuilder line = new StringBuilder(prefix);
        int lines = 0;
        for (String raw : this.entries) {
            String[] fields = raw.trim().split("\\s+");
            if (fields.length != 3 || !fields[0].matches("[a-z0-9_-]{1,32}")) continue;
            PluginCommand target = getServer().getPluginCommand(fields[0]);
            if (target == null || !target.isRegistered() || !target.getPlugin().isEnabled()
                || !target.getPlugin().getDescription().getName().equals(fields[1])) continue;
            if (!"*".equals(fields[2]) && !player.hasPermission(fields[2])) continue;
            String permission = target.getPermission();
            if (permission != null && !permission.isEmpty() && !player.hasPermission(permission)) continue;
            if (line.length() + fields[0].length() + 1 > 90) {
                player.sendMessage(line.toString());
                line = new StringBuilder(prefix);
                if (++lines >= 8) break;
            }
            if (line.length() > prefix.length()) line.append(' ');
            line.append(fields[0]);
        }
        if (line.length() > prefix.length()) player.sendMessage(line.toString());
        player.sendMessage(prefix + ".");
        return true;
    }
}
