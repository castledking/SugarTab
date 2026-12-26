package codes.castled.sugartab.client;

import java.util.ArrayList;
import java.util.Collection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.PlayerInfo;
import net.minecraft.client.network.handler.ClientNetworkHandler;

/** Beta 1.8 introduced the tab list, including players outside the client's view distance. */
final class Players {
    static Collection<String> names(Minecraft game) {
        Collection<String> names = new ArrayList<String>();
        ClientNetworkHandler server = game.getNetworkHandler();
        if (server != null) {
            for (Object entry : server.onlinePlayers) {
                if (entry instanceof PlayerInfo) names.add(((PlayerInfo) entry).name);
            }
        } else if (game.world != null && game.session != null) {
            // Before the integrated server, a local world has no player list.
            names.add(game.session.username);
        }
        return names;
    }
}
