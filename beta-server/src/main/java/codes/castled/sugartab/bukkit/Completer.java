package codes.castled.sugartab.bukkit;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Asks the server what it would answer to Tab, in the same way as the packet does. Bukkit has no method for that. */
class Completer {
    interface Answer {
        /** On the main thread. */
        void completed(List<String> words);
    }

    private final Server server;
    private final Method method;

    static Completer of(Plugin plugin) {
        return Old.exists("com.destroystokyo.paper.event.server.AsyncTabCompleteEvent") ? new PaperCompleter(plugin) : new Completer(plugin.getServer());
    }

    Completer(Server server) {
        this.server = server;
        Method best = null;
        for (Method method : server.getClass().getMethods()) {
            Class<?>[] types = method.getParameterTypes();
            // The newest one also calls the event for plugins. It has a position in the world and a switch for command blocks behind the text
            if (method.getName().equals("tabComplete") && List.class.isAssignableFrom(method.getReturnType()) && types.length >= 2 && types[1] == String.class
                && (best == null || types.length > best.getParameterTypes().length)) best = method;
        }
        if (best == null) throw new IllegalStateException("This server has no tab completion that SugarTab knows");
        this.method = best;
    }

    void complete(Player player, String text, Answer answer) {
        answer.completed(this.ask(player, text));
    }

    final List<String> ask(Player player, String text) {
        try {
            Class<?>[] types = this.method.getParameterTypes();
            Object[] values = new Object[types.length];
            values[0] = types[0].isInstance(player) ? player : player.getClass().getMethod("getHandle").invoke(player);
            values[1] = text;
            for (int i = 2; i < types.length; i++) {
                if (types[i] == boolean.class) values[i] = false;
            }
            return words((List<?>) this.method.invoke(this.server, values));
        } catch (InvocationTargetException e) {
            return Collections.emptyList(); // a plugin failed, and the server has written that down
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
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
