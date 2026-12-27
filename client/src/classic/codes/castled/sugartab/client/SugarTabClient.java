package codes.castled.sugartab.client;

import codes.castled.sugartab.Config;
import codes.castled.sugartab.Game;
import codes.castled.sugartab.SugarTab;
import codes.castled.sugartab.protocol.Protocol;
import java.util.Collection;
import java.util.Collections;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.game.ChatScreen;
import net.minecraft.client.network.handler.ClientNetworkHandler;
import net.minecraft.network.packet.CommandSuggestionsPacket;
import net.minecraft.network.packet.CustomPayloadPacket;

/** 1.3.1 through 1.6.4 use the same packet for the request and the server's answer. */
public final class SugarTabClient implements Game {
    private static volatile SugarTabClient instance;
    private final Minecraft game;
    private final SugarTab mod;
    private volatile ClientNetworkHandler server;
    private Object world;

    private SugarTabClient(Minecraft game, String loader) {
        this.game = game;
        this.mod = new SugarTab(Config.load(this.game.gameDir.toPath().resolve("config/sugartab.properties")),
                this, MinecraftVersion.GAME + " " + loader);
    }

    public static void tick(Minecraft game, String loader) {
        if (instance == null) instance = new SugarTabClient(game, loader);
        instance.tick();
    }

    private void tick() {
        ClientNetworkHandler current = this.game.world == null ? null : this.game.getNetworkHandler();
        if (this.server != current || this.world != this.game.world) {
            if (this.server != null) this.mod.left();
            this.server = current;
            this.world = this.game.world;
            if (current != null) this.mod.joined();
        }
        this.mod.tick(now());
    }

    static SugarTab mod() {
        return instance.mod;
    }

    static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    public static Screen replace(Screen screen) {
        if (instance != null && screen != null && screen.getClass() == ChatScreen.class) {
            return new CompletingChatScreen(((ChatScreen) screen).initialChatText);
        }
        return screen;
    }

    @Override public Collection<String> players() { return Players.names(this.game); }
    @Override public Collection<String> clientCommands() { return Collections.emptyList(); }
    @Override public boolean canAskNatively() { return this.server != null; }

    @Override
    public boolean askNatively(String text) {
        if (this.server == null || this.server != this.game.getNetworkHandler()) return false;
        this.server.sendPacket(new CommandSuggestionsPacket(text));
        return true;
    }

    @Override
    public boolean send(byte[] message) {
        ClientNetworkHandler current = this.server;
        if (current == null || current != this.game.getNetworkHandler() || message.length > 30_000) return false;
        current.sendPacket(new CustomPayloadPacket(Protocol.CHANNEL, message));
        return true;
    }

    public static void receive(Object source, byte[] data) {
        SugarTabClient client = instance;
        if (client != null && client.server == source && data != null) client.mod.received(data);
    }

    @Override public void openSettings() { this.game.openScreen(new SettingsScreen(null)); }
    @Override public void print(String line) { this.game.gui.getChat().addMessage(line); }
}
