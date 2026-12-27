package lab;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

/** A small plugin for the companion's test on Bukkit from Beta 1.7.3 to 1.12.2. Compiled against the server that it runs on. */
public final class OldCommands extends JavaPlugin {
    public void onEnable() {
        if (exists("org.bukkit.command.TabCompleter")) OldTab.start(this);
        if (exists("com.destroystokyo.paper.event.server.AsyncTabCompleteEvent")) OldAsyncTab.start(this);
    }

    public void onDisable() {
    }

    private static boolean exists(String type) {
        try {
            Class.forName(type);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        sender.sendMessage("went to " + Arrays.asList(args));
        System.out.println("[lab] " + label + " " + Arrays.asList(args));
        return true;
    }

    static List<String> complete(Command command, String[] args) {
        List<String> found = new ArrayList<String>();
        if (command.getName().equals("labprivate")) found.add("secret");
        else if (args.length == 1) {
            for (String name : new String[] {"harbor", "hill"}) {
                if (name.startsWith(args[0])) found.add(name);
            }
        }
        return found;
    }
}
