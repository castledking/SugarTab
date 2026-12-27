package codes.castled.sugartab.client;

import codes.castled.sugartab.Chat;
import codes.castled.sugartab.ChatField;
import codes.castled.sugartab.SettingsView;
import net.minecraft.client.gui.screens.ChatScreen;

/** The chat of the game, which asks SugarTab first whenever something happens. */
final class CompletingChatScreen extends DrawnChat implements ChatField {
    private Chat chat;

    CompletingChatScreen(ChatScreen original) {
        super(original);
    }

    @Override
    public void init() {
        super.init();
        if (this.chat == null) {
            this.chat = SugarTabClient.mod().open(this);
        }
    }

    @Override
    public void removed() {
        super.removed();
        if (this.chat != null) {
            SugarTabClient.mod().closed(this.chat);
        }
    }

    @Override
    boolean key(int key, boolean shift) {
        if (key == SettingsView.ENTER) {
            String text = this.text().trim();
            if (!text.isEmpty() && SugarTabClient.sent(text)) {
                Version.remember(this.minecraft, text);
                this.input.setValue(""); // or it stays as a draft
                Version.open(this.minecraft, null);
                return true;
            }
        }
        return this.chat.key(key, shift, SugarTabClient.now());
    }

    @Override
    boolean click(int x, int y) {
        return this.chat.click(x, y, SugarTabClient.now());
    }

    @Override
    boolean scroll(int x, int y, int lines) {
        return this.chat.scroll(x, y, lines);
    }

    @Override
    void draw(Pen pen, int mouseX, int mouseY) {
        this.chat.draw(pen, mouseX, mouseY, SugarTabClient.now());
    }

    @Override
    public String text() {
        return this.input.getValue();
    }

    @Override
    public int cursor() {
        return this.input.getCursorPosition();
    }

    @Override
    public void replace(int start, int end, String text) {
        String old = this.input.getValue();
        text = text.substring(0, Math.max(0, Math.min(text.length(), this.input.maxLength - old.length() + end - start)));
        this.input.setValue(old.substring(0, start) + text + old.substring(end));
        this.input.setCursorPosition(start + text.length());
        this.input.setHighlightPos(start + text.length());
    }

    @Override
    public int x() {
        return this.input.getX();
    }

    @Override
    public int y() {
        return this.input.getY();
    }

    @Override
    public int firstVisible() {
        return this.input.displayPos;
    }

    @Override
    public int visibleWidth() {
        return this.input.getInnerWidth();
    }
}
