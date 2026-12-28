package lab;

import com.destroystokyo.paper.event.brigadier.AsyncPlayerSendCommandsEvent;
import com.destroystokyo.paper.event.server.AsyncTabCompleteEvent;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** A tiny Bukkit command provider for the enhanced client lab. */
public final class Commands extends JavaPlugin implements Listener {
    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);
    }

    @EventHandler
    public void commands(PlayerCommandSendEvent event) {
        event.getCommands().removeIf(name -> name.endsWith("labprivate"));
    }

    @EventHandler
    public void tree(AsyncPlayerSendCommandsEvent<?> event) {
        event.getCommandNode().getChildren().removeIf(node -> node.getName().endsWith("labmasked"));
    }

    @EventHandler
    public void async(AsyncTabCompleteEvent event) {
        if (event.getBuffer().equals("/labpr")) {
            event.setCompletions(List.of("labprivate"));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player) || !Bukkit.isOwnedByCurrentRegion(player)) return List.of();
        if (command.getName().equals("labprivate")) return List.of("private");
        return List.of("harbor", "hill").stream().filter(name -> name.startsWith(args[0])).toList();
    }
}
