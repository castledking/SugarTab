package codes.castled.sugartab.bukkit;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import org.bukkit.Server;
import org.bukkit.entity.Player;

/** Before 1.13, use the same CraftServer entry point as a Tab packet. */
final class LegacyCommands implements Completer.Source {
    private final Server server;
    private final Method method;

    LegacyCommands(Server server) {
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

    @Override
    public List<String> ask(Player player, String text) {
        try {
            Class<?>[] types = this.method.getParameterTypes();
            Object[] values = new Object[types.length];
            values[0] = types[0].isInstance(player) ? player : player.getClass().getMethod("getHandle").invoke(player);
            values[1] = text;
            for (int i = 2; i < types.length; i++) {
                if (types[i] == boolean.class) values[i] = false;
            }
            return Completer.words((List<?>) this.method.invoke(this.server, values));
        } catch (InvocationTargetException e) {
            return Collections.emptyList(); // a plugin failed, and the server has written that down
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
