package codes.castled.sugartab.client;

public final class CompletingChatScreen extends CompletingChat {
    public CompletingChatScreen(String text) {
        super(text);
    }

    /** The answer to a request for completions. */
    @Override
    public void setMessageHistory(String[] answer) {
        if (!SugarTabClient.mod().nativeAnswer(answer)) {
            super.setMessageHistory(answer);
        }
    }

    @Override
    public void sendChatMessage(String text, boolean remember) {
        if (SugarTabClient.mod().sent(text, SugarTabClient.now())) {
            this.minecraft.gui.getChat().addRecentMessage(text);
        } else {
            super.sendChatMessage(text, remember);
        }
    }
}
