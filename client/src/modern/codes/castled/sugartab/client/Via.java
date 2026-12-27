package codes.castled.sugartab.client;

import java.lang.reflect.Method;

/** The version of the server, when ViaFabricPlus or ViaNeoForgePlus translates for it. */
final class Via {
    /** Where they had it, newest first: a class, a static method of it, and more methods to get from there to the version. */
    private static final String[][] PLACES = {
        {"com.viaversion.viafabricplus.ViaFabricPlus", "api", "targetVersion"},
        {"com.viaversion.viafabricplus.ViaFabricPlus", "getImpl", "getTargetVersion"},
        {"de.florianmichael.viafabricplus.protocoltranslator.ProtocolTranslator", "getTargetVersion"},
        {"de.florianmichael.viafabricplus.protocolhack.ProtocolHack", "getTargetVersion"},
        {"de.florianmichael.vialoadingbase.ViaLoadingBase", "getClassWrapper", "getTargetVersion"},
    };
    private static Method[] path;

    private Via() {
    }

    /** Null when there is no such mod. */
    static String version() {
        try {
            if (path == null) {
                path = find();
            }
            Object at = null;
            for (Method method : path) {
                at = method.invoke(at);
            }
            return at == null || path.length == 0 ? null : (String) at;
        } catch (ReflectiveOperationException | LinkageError e) {
            System.err.println("[SugarTab] Cannot find out the version of the server: " + e);
            path = new Method[0];
            return null;
        }
    }

    private static Method[] find() throws ReflectiveOperationException {
        for (String[] place : PLACES) {
            try {
                Class<?> type = Class.forName(place[0]);
                Method[] path = new Method[place.length];
                for (int i = 1; i < place.length; i++) {
                    path[i - 1] = type.getMethod(place[i]);
                    type = path[i - 1].getReturnType();
                }
                path[place.length - 1] = type.getMethod("getName");
                return path;
            } catch (ClassNotFoundException | NoSuchMethodException e) {
                // another version of it, or none
            }
        }
        return new Method[0];
    }
}
