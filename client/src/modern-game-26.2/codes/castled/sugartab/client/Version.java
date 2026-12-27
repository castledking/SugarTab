package codes.castled.sugartab.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.RootCommandNode;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;

/** What is different between the versions of the game. */
final class Version {
    private Version() {
    }

    static void open(Minecraft minecraft, Screen screen) {
        minecraft.gui.setScreen(screen);
    }

    /** Whether this screen wants letters, which the game has to ask the system for. */
    static void type(Minecraft minecraft, Screen screen, boolean on) {
        minecraft.onTextInputFocusChange(screen, on);
    }

    static void print(Minecraft minecraft, String line) {
        minecraft.gui.hud.getChat().addClientSystemMessage(Component.literal(line));
    }

    static void remember(Minecraft minecraft, String text) {
        minecraft.gui.hud.getChat().addRecentChat(text);
    }

    static Collection<String> players(ClientPacketListener server) {
        return server.getSuggestionsProvider().getOnlinePlayerNames();
    }

    static CompletableFuture<Suggestions> ask(ClientPacketListener server, String text) {
        var source = server.getSuggestionsProvider();
        return source.customSuggestion(new CommandContextBuilder<Object>(new CommandDispatcher<>(), source, new RootCommandNode<>(), 0).build(text));
    }
}
