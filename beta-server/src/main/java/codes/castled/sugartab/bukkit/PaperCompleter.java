package codes.castled.sugartab.bukkit;

import com.destroystokyo.paper.event.server.AsyncTabCompleteEvent;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Paper asks plugins on another thread first, and they can answer or hide everything there. */
final class PaperCompleter extends Completer {
    private final Plugin plugin;

    PaperCompleter(Plugin plugin, Source source) {
        super(source);
        this.plugin = plugin;
    }

    @Override
    void complete(final Player player, final String text, final Answer answer) {
        if (AsyncTabCompleteEvent.getHandlerList().getRegisteredListeners().length == 0) {
            super.complete(player, text, answer);
            return;
        }
        this.plugin.getServer().getScheduler().runTaskAsynchronously(this.plugin, new Runnable() {
            @Override
            public void run() {
                final AsyncTabCompleteEvent event = new AsyncTabCompleteEvent(player, new ArrayList<String>(), text, true, null);
                PaperCompleter.this.plugin.getServer().getPluginManager().callEvent(event);
                PaperCompleter.this.plugin.getServer().getScheduler().runTask(PaperCompleter.this.plugin, new Runnable() {
                    @Override
                    public void run() {
                        List<String> none = new ArrayList<String>();
                        if (player.isOnline()) answer.completed(event.isCancelled() ? none : event.isHandled() ? words(event.getCompletions()) : source.ask(player, text));
                    }
                });
            }
        });
    }
}
