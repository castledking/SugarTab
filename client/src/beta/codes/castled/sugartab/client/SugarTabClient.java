package codes.castled.sugartab.client;

import codes.castled.sugartab.Config;
import codes.castled.sugartab.Game;
import codes.castled.sugartab.SugarTab;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.game.ChatScreen;
import net.minecraft.entity.mob.player.PlayerEntity;

/** The original Beta protocol has no completion, custom payload or global player list. */
public final class SugarTabClient implements Game {
    private static SugarTabClient instance;
    private final Minecraft game;
    private final SugarTab mod;
    private Object world;
    private final Collection<String> discovered = new LinkedHashSet<String>();
    private final Collection<String> pending = new LinkedHashSet<String>();
    private long receiveUntil, expires;

    private boolean subscribed;

    static void syncing(boolean subscribe) {
        if (instance.mod.config.enabled && instance.mod.config.enhanced) {
            instance.discovered.clear();
            instance.pending.clear();
            instance.subscribed = subscribe;
            instance.receiveUntil = now() + (subscribe ? 60000 : 5000);
        }
    }

    public static boolean receive(String line) {
        // RetroCommands prefixes plain feedback with the default white formatting code.
        if (line.startsWith("\u00a7fSugarTab")) line = line.substring(2);
        if (instance == null || instance.receiveUntil == 0 || now() > instance.receiveUntil
                || !line.startsWith(instance.subscribed ? "SugarTab2: " : "SugarTab1: ") || !instance.mod.config.enabled || !instance.mod.config.enhanced) return false;
        String body = line.substring("SugarTab1: ".length());
        if (body.equals(".")) {
            if (!instance.subscribed) instance.receiveUntil = 0;
            instance.discovered.clear();
            instance.discovered.addAll(instance.pending);
            instance.pending.clear();
            instance.expires = instance.subscribed ? instance.receiveUntil : now() + 60000;
            instance.mod.labelsChanged(instance.subscribed);
            instance.print("SugarTab received " + instance.discovered.size() + " commands.");
        } else if (line.length() <= 90 && body.matches("[a-z0-9_-]{1,32}( [a-z0-9_-]{1,32})*")) {
            for (String label : body.split(" ")) {
                if (instance.pending.size() < 256) instance.pending.add(label);
            }
        } else return false;
        return true;
    }

    private SugarTabClient(Minecraft game, String loader) {
        this.game = game;
        this.mod = new SugarTab(Config.load(game.gameDir.toPath().resolve("config/sugartab.properties")), this, "beta " + loader);
    }

    public static void tick(String loader) {
        if (instance == null) instance = new SugarTabClient(Minecraft.INSTANCE, loader);
        if (instance.world != instance.game.world) {
            if (instance.world != null) instance.mod.left();
            instance.receiveUntil = 0;
            instance.pending.clear();
            instance.discovered.clear();
            instance.world = instance.game.world;
            if (instance.world != null) instance.mod.joined();
        }
        if (!instance.mod.config.enabled || !instance.mod.config.enhanced || now() > instance.receiveUntil) {
            instance.receiveUntil = 0;
            instance.pending.clear();
        }
        if (now() >= instance.expires || !instance.mod.config.enabled || !instance.mod.config.enhanced) {
            if (instance.expires != 0) {
                instance.expires = 0;
                instance.discovered.clear();
                instance.mod.labelsChanged(false);
            }
        }
        instance.mod.tick(now());
    }

    static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    public static Screen replace(Screen screen) {
        if (instance != null && screen != null && screen.getClass() == ChatScreen.class) {
            return new CompletingChatScreen(instance.mod);
        }
        return screen;
    }

    @Override
    public Collection<String> players() {
        Collection<String> names = new ArrayList<String>();
        if (this.game.world != null) {
            for (Object player : this.game.world.players) {
                if (player instanceof PlayerEntity) names.add(((PlayerEntity) player).name);
            }
        }
        return names;
    }

    @Override public Collection<String> clientCommands() { return this.discovered; }
    @Override public boolean canAskNatively() { return false; }
    @Override public boolean askNatively(String text) { return false; }
    @Override public boolean send(byte[] message) { return false; }
    @Override public void print(String line) { this.game.gui.addChatMessage(line); }
}
