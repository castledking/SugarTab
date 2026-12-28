package codes.castled.sugartab.bukkit;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Runs the matching server completion provider, including Paper’s asynchronous event where available. */
class Completer {
    interface Answer {
        /** On the main thread. */
        void completed(List<String> words);
    }

    interface Source {
        List<String> ask(Player player, String text);
    }

    final Source source;

    static Completer of(Plugin plugin, Source source) {
        return Old.exists("com.destroystokyo.paper.event.server.AsyncTabCompleteEvent") ? new PaperCompleter(plugin, source) : new Completer(source);
    }

    Completer(Source source) {
        this.source = source;
    }

    void complete(Player player, String text, Answer answer) {
        answer.completed(this.source.ask(player, text));
    }

    static List<String> words(List<?> answer) {
        List<String> words = new ArrayList<String>();
        if (answer != null) {
            for (Object word : answer) {
                if (word != null) words.add(word.toString());
            }
        }
        return words;
    }
}
