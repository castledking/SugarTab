package codes.castled.sugartab.client;

import codes.castled.sugartab.Config;
import codes.castled.sugartab.Game;
import codes.castled.sugartab.ServerKind;
import codes.castled.sugartab.SugarTab;
import codes.castled.sugartab.SyncedCommands;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.AbstractClientPlayer;

/**
 * Modern versions complete commands themselves, except on servers before 1.13, which ViaFabricPlus and ViaNeoForgePlus let
 * them join. SugarTab only does something there. Everywhere else, the chat is the game's own.
 */
public final class SugarTabClient implements Game {
    private static SugarTabClient instance;

    private final Minecraft minecraft;
    private final SugarTab mod;
    private final SyncedCommands synced;
    private ClientPacketListener server;
    private Object world;
    private ServerKind kind = ServerKind.MODERN;

    private SugarTabClient(Minecraft minecraft) {
        this.minecraft = minecraft;
        this.mod = new SugarTab(Config.load(minecraft.gameDirectory.toPath().resolve("config").resolve("sugartab.properties")), this, MinecraftVersion.GAME);
        this.synced = new SyncedCommands(this.mod);
    }

    /** Once per tick on the main thread, also in menus. */
    public static void tick(Minecraft minecraft) {
        if (instance == null) {
            instance = new SugarTabClient(minecraft);
        }
        instance.tick();
    }

    static SugarTab mod() {
        return instance.mod;
    }

    static long now() {
        return System.nanoTime() / 1_000_000;
    }

    /** The normal chat becomes the one with completion. Chats of other mods stay what they are. */
    public static Screen replace(Screen screen) {
        return screen != null && screen.getClass() == ChatScreen.class && instance != null && instance.kind() != ServerKind.MODERN ? new CompletingChatScreen((ChatScreen) screen) : screen;
    }

    /** Whether the game's own list must stay away, as it would answer the same text a second time. */
    public static boolean completes(Screen screen, String text) {
        return screen instanceof CompletingChatScreen && text.startsWith("/") && instance.mod.config.enabled;
    }

    /** @return true when nobody needs to see this line of the chat */
    public static boolean receive(String line) {
        return instance != null && instance.kind == ServerKind.SILENT && instance.synced.receive(line, now());
    }

    static boolean sent(String text) {
        if (instance.mod.sent(text, now())) {
            return true;
        }
        if (instance.kind == ServerKind.SILENT) {
            instance.synced.sent(text, now());
        }
        return false;
    }

    /** The chat can open before the first tick in a world. */
    private ServerKind kind() {
        this.look();
        return this.kind;
    }

    private void look() {
        ClientPacketListener server = this.minecraft.level == null ? null : this.minecraft.getConnection();
        if (server == this.server && (server == null || this.minecraft.level == this.world)) {
            return;
        }
        if (this.server != null) {
            this.mod.left();
            this.synced.clear();
        }
        this.server = server;
        this.world = server == null ? null : this.minecraft.level;
        this.kind = server == null ? ServerKind.MODERN : ServerKind.of(Via.version());
        if (server != null) {
            if (this.kind == ServerKind.ANSWERS_TAB) {
                ViaMessages.start(this.mod::received);
            }
            this.mod.joined();
        }
    }

    private void tick() {
        this.look();
        if (this.kind == ServerKind.SILENT) {
            this.synced.tick(now());
        }
        this.mod.tick(now());
    }

    @Override
    public Collection<String> players() {
        Set<String> names = new LinkedHashSet<>();
        if (this.server != null) {
            names.addAll(Version.players(this.server));
            if (this.kind == ServerKind.SILENT) { // Beta has no list of players, only those nearby
                for (AbstractClientPlayer player : this.minecraft.level.players()) {
                    names.add(player.getScoreboardName());
                }
            }
        }
        return names;
    }

    @Override
    public Collection<String> clientCommands() {
        return this.synced.names();
    }

    @Override
    public boolean canAskNatively() {
        return this.server != null && this.kind == ServerKind.ANSWERS_TAB;
    }

    /**
     * ViaVersion makes the old request out of the new one. It always puts a slash in front, and takes away the one of the
     * answer when it is for the first word.
     */
    @Override
    public boolean askNatively(String text) {
        if (!this.canAskNatively() || !text.startsWith("/")) {
            return false;
        }
        ClientPacketListener server = this.server;
        Version.ask(server, text.substring(1)).thenAcceptAsync(answer -> {
            if (server == this.server) {
                this.mod.nativeAnswer(texts(answer, text.indexOf(' ') < 0));
            }
        }, this.minecraft);
        return true;
    }

    private static String[] texts(Suggestions answer, boolean first) {
        String[] texts = new String[answer.getList().size()];
        for (int i = 0; i < texts.length; i++) {
            Suggestion suggestion = answer.getList().get(i);
            texts[i] = first && !suggestion.getText().startsWith("/") ? "/" + suggestion.getText() : suggestion.getText();
        }
        return texts;
    }

    /** Servers before 1.3 have none. */
    @Override
    public boolean send(byte[] message) {
        return this.server != null && this.kind == ServerKind.ANSWERS_TAB && ViaMessages.send(message);
    }

    @Override
    public void openSettings() {
        Version.open(this.minecraft, new SettingsScreen(null));
    }

    @Override
    public void print(String line) {
        Version.print(this.minecraft, line);
    }
}
