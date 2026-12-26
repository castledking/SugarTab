package codes.castled.sugartab.client;

import net.minecraft.client.gui.screen.game.ChatScreen;
import org.lwjgl.input.Keyboard;

/** 1.2.4 and 1.2.5 have the editable chat field but no server completion packets. */
final class CompletingChatScreen extends CompletingChat {
    CompletingChatScreen(ChatScreen original) {
        super(original.initialChatText);
    }

    @Override
    public void keyPressed(char letter, int key) {
        if (key == Keyboard.KEY_RETURN && SugarTabClient.sent(this.text().trim())) {
            this.minecraft.openScreen(null);
            return;
        }
        super.keyPressed(letter, key);
    }
}
