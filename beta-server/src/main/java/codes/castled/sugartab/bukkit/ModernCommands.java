package codes.castled.sugartab.bukkit;

import com.mojang.brigadier.tree.RootCommandNode;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.bukkit.Server;
import org.bukkit.command.Command;
import org.bukkit.command.CommandException;
import org.bukkit.command.CommandMap;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventException;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.event.server.TabCompleteEvent;
import org.bukkit.plugin.Plugin;

/** On 1.13+ the server sends its filtered command names to the client instead of answering a Tab on "/". */
final class ModernCommands implements Completer.Source, Listener {
    private final TabServer tab;
    private final Server server;
    private final CommandMap commands;

    ModernCommands(Plugin plugin, TabServer tab) {
        this.tab = tab;
        this.server = plugin.getServer();
        try {
            // This is on CraftServer even when the Bukkit Server interface has no such method.
            this.commands = (CommandMap) this.server.getClass().getMethod("getCommandMap").invoke(this.server);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unable to access the server command map", e);
        }
        this.server.getPluginManager().registerEvents(this, plugin);
        this.observePaperTree(plugin);
    }

    // Paper takes its copy of the Bukkit names before plugins can edit the Brigadier tree.
    // Observe the final synchronous pass just before PlayerCommandSendEvent. Spigot has no such event.
    private void observePaperTree(Plugin plugin) {
        try {
            Class<? extends PlayerEvent> type = Class.forName("com.destroystokyo.paper.event.brigadier.AsyncPlayerSendCommandsEvent").asSubclass(PlayerEvent.class);
            Method getRoot = type.getMethod("getCommandNode");
            this.server.getPluginManager().registerEvent(type, this, EventPriority.MONITOR, (listener, event) -> {
                if (event.isAsynchronous()) return;
                Player player = ((PlayerEvent) event).getPlayer();
                if (!this.tab.listening(player)) return;
                try {
                    RootCommandNode<?> root = (RootCommandNode<?>) getRoot.invoke(event);
                    this.tab.paperFilter(player, label -> root.getChild(label) != null);
                } catch (ReflectiveOperationException e) {
                    throw new EventException(e);
                }
            }, plugin);
        } catch (ClassNotFoundException e) {
            // Bukkit and early Paper only send PlayerCommandSendEvent.
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("Unable to read the Paper command tree", e);
        }
    }

    void refresh(Player player) {
        // Paper can build the command tree asynchronously. Wait for the event in either case.
        player.updateCommands();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void sent(PlayerCommandSendEvent event) {
        this.tab.commandsSent(event.getPlayer(), event.getCommands());
    }

    Command command(String label) {
        return this.commands.getCommand(label);
    }

    @Override
    public List<String> ask(Player player, String text) {
        List<String> labels = this.tab.commandsFor(player);
        if (labels == null) return Collections.emptyList();
        int space = text.indexOf(' ');
        List<String> words;
        if (space < 0) {
            words = matching(labels, text.substring(1));
        } else {
            String label = text.substring(1, space);
            if (!TabServer.listed(labels, label)) return Collections.emptyList();
            try {
                Command command = this.command(label);
                if (command == null || !command.testPermissionSilent(player)) return Collections.emptyList();
                if (EarlyVanilla.needsFix(command)) {
                    words = EarlyVanilla.complete(command, player, text.substring(space));
                } else {
                    words = Completer.words(this.commands.tabComplete(player, text.substring(1)));
                }
            } catch (CommandException e) {
                return Collections.emptyList();
            }
        }
        TabCompleteEvent event = new TabCompleteEvent(player, text, words);
        this.server.getPluginManager().callEvent(event);
        return event.isCancelled() ? Collections.emptyList() : Completer.words(event.getCompletions());
    }

    static List<String> matching(List<String> labels, String prefix) {
        List<String> matches = new ArrayList<>();
        for (String label : labels) {
            if (label.regionMatches(true, 0, prefix, 0, prefix.length())) matches.add("/" + label);
        }
        return matches;
    }
}
