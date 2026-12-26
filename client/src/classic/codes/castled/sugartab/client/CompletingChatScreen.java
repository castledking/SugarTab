package codes.castled.sugartab.client;

import org.lwjgl.input.Keyboard;

final class CompletingChatScreen extends CompletingChat {
    CompletingChatScreen(String text) {
        super(text);
    }

    /** Vanilla splits the server's null-separated list before calling this method. */
    @Override
    public void setMessageHistory(String[] answer) {
        if (!SugarTabClient.mod().nativeAnswer(answer)) super.setMessageHistory(answer);
    }

    @Override
    public void keyPressed(char letter, int key) {
        if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) {
            String text = this.text().trim();
            if (!text.isEmpty() && SugarTabClient.mod().sent(text, SugarTabClient.now())) {
                this.minecraft.gui.getChat().addRecentMessage(text);
                this.minecraft.openScreen(null);
                return;
            }
        }
        super.keyPressed(letter, key);
    }
}
