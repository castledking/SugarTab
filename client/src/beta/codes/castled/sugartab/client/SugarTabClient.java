package codes.castled.sugartab.client;

import codes.castled.sugartab.Config;
import codes.castled.sugartab.Game;
import codes.castled.sugartab.SugarTab;
import codes.castled.sugartab.SyncedCommands;
import java.util.Collection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.game.ChatScreen;

/** Before 1.3 the client can suggest names and its own history, but cannot request completions. */
public final class SugarTabClient implements Game {
    private static SugarTabClient instance;
    private final Minecraft game;
    private final SugarTab mod;
    private final SyncedCommands synced;
    private Object world;

    static SugarTab mod() {
        return instance.mod;
    }

    static boolean sent(String command) {
        instance.synced.sent(command, now());
        return mod().sent(command, now());
    }

    public static boolean receive(String line) {
        return instance != null && instance.synced.receive(line, now());
    }

    private SugarTabClient(Minecraft game, String loader) {
        this.game = game;
        this.mod = new SugarTab(Config.load(game.gameDir.toPath().resolve("config/sugartab.properties")), this, MinecraftVersion.GAME + " " + loader);
        this.synced = new SyncedCommands(this.mod);
    }

    public static void tick(Minecraft game, String loader) {
        if (instance == null) instance = new SugarTabClient(game, loader);
        if (instance.world != instance.game.world) {
            if (instance.world != null) instance.mod.left();
            instance.synced.clear();
            instance.world = instance.game.world;
            if (instance.world != null) instance.mod.joined();
        }
        instance.synced.tick(now());
        instance.mod.tick(now());
    }

    static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    public static Screen replace(Screen screen) {
        if (instance != null && screen != null && screen.getClass() == ChatScreen.class) {
            return new CompletingChatScreen((ChatScreen) screen);
        }
        return screen;
    }

    @Override public Collection<String> players() { return Players.names(this.game); }
    @Override public Collection<String> clientCommands() { return this.synced.names(); }
    @Override public boolean canAskNatively() { return false; }
    @Override public boolean askNatively(String text) { return false; }
    @Override public boolean send(byte[] message) { return false; }
    @Override public void openSettings() { this.game.openScreen(new SettingsScreen(null)); }
    @Override public void print(String line) { this.game.gui.addChatMessage(line); }
}
