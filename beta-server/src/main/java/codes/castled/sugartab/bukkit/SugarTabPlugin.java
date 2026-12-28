package codes.castled.sugartab.bukkit;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * One jar for Beta 1.7.3 to 26.4.1. Up to 1.2.5 a server can't answer to Tab, so the names of commands go through the chat.
 * Later ones speak the SugarTab protocol. Nothing here may need a class that Beta doesn't have, or this won't load there.
 */
public final class SugarTabPlugin extends JavaPlugin {
    private ChatList list;
    private TabServer tab;

    @Override
    public void onEnable() {
        if (Old.exists("io.papermc.paper.sugarcane.sugartab.SugarTab")) {
            getServer().getLogger().info("[SugarTab] This server already speaks the SugarTab protocol. Using its built-in support.");
            getServer().getPluginManager().disablePlugin(this);
        } else if (Old.exists("org.bukkit.command.TabCompleter")) {
            this.tab = new TabServer(this);
            this.tab.start();
        } else if (Old.exists("net.minecraft.server.Packet203TabComplete")) { // the first builds for 1.3.1
            getServer().getLogger().warning("[SugarTab] This Bukkit only completes the commands of Minecraft itself. SugarTab needs one for 1.3.2, which the same players can join.");
            getServer().getPluginManager().disablePlugin(this);
        } else {
            this.list = new ChatList(this);
            this.list.start();
        }
    }

    @Override
    public void onDisable() {
        if (this.list != null) this.list.stop();
        this.list = null;
        this.tab = null;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (this.tab != null) {
            sender.sendMessage(this.tab.status());
            return true;
        }
        if (this.list == null || !(sender instanceof Player) || args.length != 1 || !args[0].matches("[12]")) return false;
        this.list.asked((Player) sender, "2".equals(args[0]));
        return true;
    }
}
