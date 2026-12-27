package codes.castled.sugartab.client;

import codes.castled.sugartab.protocol.Protocol;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.Consumer;

/**
 * The messages of the SugarTab protocol between a modern game and a server before 1.13. The game would need its own way
 * for them in every version, so they go in and out where ViaVersion turns 1.12.2 into 1.13. Its names changed once.
 */
final class ViaMessages {
    private static final String API = "com.viaversion.viaversion.api.", PROTOCOLS = "com.viaversion.viaversion.protocols.";
    /** The protocol, the packets of the 1.12.2 server, those of the 1.13 client, and what both call this packet. */
    private static final String[][] NAMES = {
        {"v1_12_2to1_13.Protocol1_12_2To1_13", "v1_12to1_12_1.packet.ClientboundPackets1_12_1", "v1_12_2to1_13.packet.ServerboundPackets1_13", "CUSTOM_PAYLOAD"},
        {"protocol1_13to1_12_2.Protocol1_13To1_12_2", "protocol1_12_1to1_12.ClientboundPackets1_12_1", "protocol1_13to1_12_2.ServerboundPackets1_13", "PLUGIN_MESSAGE"},
    };

    private static ViaMessages instance;
    private static boolean tried;

    private final Class<?> packetType = type("protocol.packet.PacketType"), handler = type("protocol.remapper.PacketHandler"),
        packet = type("protocol.packet.PacketWrapper"), user = type("connection.UserConnection"), value = type("type.Type");
    private final Class<?> protocol;
    private final Object manager, out, text, rest;
    private final Consumer<byte[]> receiver;

    private ViaMessages(String[] names, Consumer<byte[]> receiver) throws ReflectiveOperationException {
        this.receiver = receiver;
        this.protocol = Class.forName(PROTOCOLS + names[0]);
        this.manager = type("Via").getMethod("getManager").invoke(null);
        this.out = constant(PROTOCOLS + names[2], names[3]);
        this.text = this.constantType("STRING");
        this.rest = this.constantType("REMAINING_BYTES");
        this.listen(constant(PROTOCOLS + names[1], names[3]));
    }

    /** Once for the whole game. Only that lets anything through. */
    static void start(Consumer<byte[]> receiver) {
        if (tried) {
            return;
        }
        tried = true;
        for (String[] names : NAMES) {
            try {
                Class.forName(PROTOCOLS + names[0], false, ViaMessages.class.getClassLoader());
                Class.forName(PROTOCOLS + names[1], false, ViaMessages.class.getClassLoader());
            } catch (ClassNotFoundException e) {
                continue;
            }
            try {
                instance = new ViaMessages(names, receiver);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                System.err.println("[SugarTab] Cannot listen for messages from old servers: " + e);
            }
            return;
        }
    }

    /** @return false when it did not go out */
    static boolean send(byte[] message) {
        try {
            return instance != null && instance.write(message);
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.err.println("[SugarTab] Cannot send messages to old servers: " + cause(e));
            instance = null;
            return false;
        }
    }

    private static Class<?> type(String name) {
        try {
            return Class.forName(API + name);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Throwable cause(Throwable e) {
        return e instanceof InvocationTargetException && e.getCause() != null ? e.getCause() : e;
    }

    private static Object constant(String type, String name) throws ReflectiveOperationException {
        return Class.forName(type).getField(name).get(null);
    }

    /** They moved from Type to Types, next to each other. */
    private Object constantType(String name) throws ReflectiveOperationException {
        try {
            return this.value.getField(name).get(null);
        } catch (NoSuchFieldException e) {
            return constant(API + "type.Types", name);
        }
    }

    private Object call(Class<?> type, Object on, String name) throws ReflectiveOperationException {
        return type.getMethod(name).invoke(on);
    }

    private boolean write(byte[] message) throws ReflectiveOperationException {
        Object connections = this.call(type("connection.ConnectionManager"), this.call(type("ViaManager"), this.manager, "getConnectionManager"), "getConnections");
        for (Object connection : (Iterable<?>) connections) {
            Object info = this.call(this.user, connection, "getProtocolInfo"), pipeline = this.call(type("connection.ProtocolInfo"), info, "getPipeline");
            if (!(Boolean) type("protocol.ProtocolPipeline").getMethod("contains", Class.class).invoke(pipeline, this.protocol)) {
                continue;
            }
            Object packet = this.packet.getMethod("create", this.packetType, this.user).invoke(null, this.out, connection);
            Method write = this.packet.getMethod("write", this.value, Object.class);
            write.invoke(packet, this.text, Protocol.CHANNEL);
            write.invoke(packet, this.rest, message);
            this.packet.getMethod("scheduleSendToServer", Class.class, boolean.class).invoke(packet, this.protocol, false);
            return true;
        }
        return false;
    }

    /** After ViaVersion's own handler, so the channel has been read and what follows has not. */
    private void read(Object packet) throws ReflectiveOperationException {
        if ((Boolean) this.call(this.packet, packet, "isCancelled") || !Protocol.CHANNEL.equals(this.packet.getMethod("get", this.value, int.class).invoke(packet, this.text, 0))) {
            return;
        }
        byte[] message = (byte[]) this.packet.getMethod("read", this.value).invoke(packet, this.rest);
        this.call(this.packet, packet, "cancel"); // the game doesn't know this channel
        this.receiver.accept(message);
    }

    private void listen(Object in) throws ReflectiveOperationException {
        Object protocol = type("protocol.ProtocolManager").getMethod("getProtocol", Class.class).invoke(this.call(type("ViaManager"), this.manager, "getProtocolManager"), this.protocol);
        try {
            type("protocol.Protocol").getMethod("appendClientbound", type("protocol.packet.ClientboundPacketType"), this.handler).invoke(protocol, in, this.handler(null));
        } catch (NoSuchMethodException e) {
            this.listenBefore410(protocol, in);
        }
    }

    /** ViaVersion before 4.10, up to Minecraft 1.20.2, has nothing for a second handler. */
    private void listenBefore410(Object protocol, Object in) throws ReflectiveOperationException {
        Field field = type("protocol.AbstractProtocol").getDeclaredField("clientboundMappings");
        field.setAccessible(true);
        Object mappings = field.get(protocol), state = this.call(this.packetType, in, "state");
        Class<?> kind = type("protocol.packet.mapping.PacketMappings"), one = type("protocol.packet.mapping.PacketMapping");
        Object before = kind.getMethod("mappedPacket", state.getClass(), int.class).invoke(mappings, state, this.call(this.packetType, in, "getId"));
        Object handler = this.handler(this.call(one, before, "handler"));
        Object after = Proxy.newProxyInstance(one.getClassLoader(), new Class<?>[] {one}, (proxy, method, arguments) -> method.getName().equals("handler") ? handler : pass(method, before, arguments));
        kind.getMethod("addMapping", this.packetType, one).invoke(mappings, in, after);
    }

    private Object handler(Object before) {
        return Proxy.newProxyInstance(this.handler.getClassLoader(), new Class<?>[] {this.handler}, (proxy, method, arguments) -> {
            if (!method.getName().equals("handle")) {
                return pass(method, before == null ? this : before, arguments);
            }
            if (before != null) {
                pass(method, before, arguments);
            }
            try {
                this.read(arguments[0]);
            } catch (ReflectiveOperationException e) {
                System.err.println("[SugarTab] Cannot read a message from the server: " + cause(e));
            }
            return null;
        });
    }

    private static Object pass(Method method, Object to, Object[] arguments) throws Throwable {
        try {
            return method.invoke(to, arguments);
        } catch (InvocationTargetException e) {
            throw e.getCause(); // ViaVersion knows its own exceptions
        }
    }
}
