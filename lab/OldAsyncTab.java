package lab;

import com.destroystokyo.paper.event.server.AsyncTabCompleteEvent;
import java.util.Arrays;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

/** Paper 1.12.2: answers one command on its own thread, and hides another one from everyone. */
public final class OldAsyncTab implements Listener {
    static void start(JavaPlugin plugin) {
        plugin.getServer().getPluginManager().registerEvents(new OldAsyncTab(), plugin);
    }

    @EventHandler
    public void tab(AsyncTabCompleteEvent event) {
        if (event.getBuffer().equals("/labasync ")) {
            event.setCompletions(Arrays.asList("quick", event.isAsynchronous() ? "async" : "sync"));
            event.setHandled(true);
        } else if (event.getBuffer().startsWith("/labsecret ")) {
            event.setCancelled(true);
        }
    }
}
