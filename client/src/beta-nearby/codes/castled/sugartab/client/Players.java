package codes.castled.sugartab.client;

import java.util.ArrayList;
import java.util.Collection;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.mob.player.PlayerEntity;

/** Before Beta 1.8 only players in the loaded world are known to the client. */
final class Players {
    static Collection<String> names(Minecraft game) {
        Collection<String> names = new ArrayList<String>();
        if (game.world != null) {
            for (Object player : game.world.players) {
                if (player instanceof PlayerEntity) names.add(((PlayerEntity) player).name);
            }
        }
        return names;
    }
}
