package lab;

import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.java.JavaPlugin;

/** Bukkit since 1.3.2. */
final class OldTab implements TabCompleter {
    static void start(JavaPlugin plugin) {
        for (String name : new String[] {"labwarp", "labprivate"}) plugin.getCommand(name).setTabCompleter(new OldTab());
    }

    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equals("labprivate")) System.out.println("[lab] asked for private arguments");
        return OldCommands.complete(command, args);
    }
}
