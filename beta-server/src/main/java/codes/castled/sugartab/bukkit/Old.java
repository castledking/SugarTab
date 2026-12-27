package codes.castled.sugartab.bukkit;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Server;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** What Bukkit changed between Beta 1.7.3 and 1.12.2, or never offered. */
final class Old {
    private Old() {
    }

    static boolean exists(String type) {
        try {
            Class.forName(type, false, Old.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /** An array until 1.7.9, a collection since then. */
    static List<Player> online(Server server) {
        try {
            Object players = Server.class.getMethod("getOnlinePlayers").invoke(server);
            Collection<?> all = players instanceof Collection ? (Collection<?>) players : Arrays.asList((Object[]) players);
            List<Player> online = new ArrayList<Player>();
            for (Object player : all) online.add((Player) player);
            return online;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The names in the plugin's plugin.yml. This was an Object at first. */
    static Collection<String> commands(Plugin plugin) {
        Collection<String> names = new ArrayList<String>();
        try {
            Object description = plugin.getDescription(), commands = description.getClass().getMethod("getCommands").invoke(description);
            if (commands instanceof Map) {
                for (Object name : ((Map<?, ?>) commands).keySet()) names.add(String.valueOf(name));
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return names;
    }

    /** Every command of the server by its name, also those of the game. Empty when this server keeps them somewhere else. */
    static Map<String, Command> allCommands(Server server) {
        Map<String, Command> all = new HashMap<String, Command>();
        try {
            Object map = field(server.getPluginManager(), "commandMap");
            Object known = map == null ? null : field(map, "knownCommands"), game = map == null ? null : field(map, "fallbackCommands"); // 1.0 to 1.6
            if (game instanceof Collection) {
                for (Object command : (Collection<?>) game) {
                    if (command instanceof Command) all.put(((Command) command).getName(), (Command) command);
                }
            }
            if (known instanceof Map) {
                for (Map.Entry<?, ?> entry : ((Map<?, ?>) known).entrySet()) {
                    if (entry.getValue() instanceof Command) all.put(String.valueOf(entry.getKey()), (Command) entry.getValue());
                }
            }
        } catch (IllegalAccessException e) {
            // then nothing about them
        }
        return all;
    }

    private static Object field(Object object, String name) throws IllegalAccessException {
        for (Class<?> type = object.getClass(); type != null; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (field.getName().equals(name)) {
                    field.setAccessible(true);
                    return field.get(object);
                }
            }
        }
        return null;
    }

    /** Whether the command has a permission and the player has it. One of several is enough. */
    static boolean permits(Player player, Command command) {
        String permission = command.getPermission();
        if (permission == null || permission.isEmpty()) return false;
        for (String one : permission.split(";")) {
            if (player.hasPermission(one)) return true;
        }
        return false;
    }
}
