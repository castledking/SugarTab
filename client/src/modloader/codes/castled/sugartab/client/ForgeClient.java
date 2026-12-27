package codes.castled.sugartab.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatMessage;
import net.minecraft.client.gui.screen.Screen;

/** Forge was an addition to ModLoader until 1.2.5. mod_SugarTab finds this by its name. */
public final class ForgeClient {
    private long next;

    /** For each picture of a world, as ModLoader has no hook for game ticks. It draws before the game reads the next keys. */
    public void frame(Minecraft game) {
        if (SugarTabClient.now() >= this.next) {
            this.next = SugarTabClient.now() + 50;
            SugarTabClient.tick(game, "forge");
        }
        this.read(game.gui.chatMessages);
        Screen screen = SugarTabClient.replace(game.screen);
        if (screen != game.screen) {
            game.openScreen(screen);
        }
    }

    /** Takes the lines of the companion plugin out of the chat before anyone sees them. Forge only had something for that from 1.2.4 on. */
    private void read(List<?> chat) {
        List<Object> lines = new ArrayList<Object>();
        for (Object line : chat) {
            if (((ChatMessage) line).age > 10) {
                break; // the newest is first
            }
            lines.add(line);
        }
        Collections.reverse(lines);
        for (Object line : lines) {
            if (SugarTabClient.receive(((ChatMessage) line).text)) {
                chat.remove(line);
            }
        }
    }
}
