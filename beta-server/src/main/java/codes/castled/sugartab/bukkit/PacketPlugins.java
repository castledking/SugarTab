package codes.castled.sugartab.bukkit;

import java.lang.reflect.Method;
import java.util.Collection;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;

/**
 * Some plugins hide commands by changing the packet with the answer, through ProtocolLib. That is the only place where it
 * shows, so with one of them SugarTab leaves everything to that packet.
 */
final class PacketPlugins {
    private PacketPlugins() {
    }

    /** The name of such a plugin, or null. */
    static String changesTab(Server server) {
        Plugin library = server.getPluginManager().getPlugin("ProtocolLib");
        if (library == null || !library.isEnabled()) return null;
        try {
            ClassLoader loader = library.getClass().getClassLoader();
            Object manager = Class.forName("com.comphenix.protocol.ProtocolLibrary", true, loader).getMethod("getProtocolManager").invoke(null);
            Class<?> type = Class.forName("com.comphenix.protocol.events.PacketListener", true, loader);
            for (Object listener : (Iterable<?>) call(manager, Class.forName("com.comphenix.protocol.ProtocolManager", true, loader), "getPacketListeners")) {
                for (String whitelist : new String[] {"getSendingWhitelist", "getReceivingWhitelist"}) {
                    Object packets = call(listener, type, whitelist);
                    for (Object packet : (Collection<?>) packets.getClass().getMethod("getTypes").invoke(packets)) {
                        String name = String.valueOf(packet);
                        if (name.contains("TAB_COMPLETE") || name.contains("DECLARE_COMMANDS")) return ((Plugin) call(listener, type, "getPlugin")).getName();
                    }
                }
            }
            return null;
        } catch (ReflectiveOperationException e) {
            return "ProtocolLib"; // can't look, so better nothing than too much
        }
    }

    private static Object call(Object object, Class<?> type, String name) throws ReflectiveOperationException {
        Method method = type.getMethod(name);
        return method.invoke(object);
    }
}
