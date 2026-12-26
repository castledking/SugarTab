package codes.castled.sugartab.client;

import codes.castled.sugartab.Chat;
import codes.castled.sugartab.ChatField;
import codes.castled.sugartab.Surface;
import net.minecraft.client.gui.GuiElement;
import net.minecraft.client.gui.screen.game.ChatScreen;
import org.lwjgl.input.Mouse;

/** The chat of the game, which asks SugarTab first whenever something happens. */
abstract class CompletingChat extends ChatScreen implements ChatField, Surface {
    private Chat chat;

    CompletingChat(String text) {
        super(text);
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
    public void keyPressed(char letter, int key) {
        if (!this.chat.key(key, isShiftDown(), SugarTabClient.now())) {
            super.keyPressed(letter, key);
        }
    }

    @Override
    public void mouseClicked(int x, int y, int button) {
        if (button != 0 || !this.chat.click(x, y, SugarTabClient.now())) {
            super.mouseClicked(x, y, button);
        }
    }

    @Override
    public void handleMouse() {
        int wheel = Mouse.getEventDWheel();
        int x = Mouse.getEventX() * this.width / this.minecraft.width, y = this.height - Mouse.getEventY() * this.height / this.minecraft.height - 1;
        if (wheel == 0 || !this.chat.scroll(x, y, wheel > 0 ? -1 : 1)) {
            super.handleMouse();
        }
    }

    @Override
    public void render(int mouseX, int mouseY, float delta) {
        super.render(mouseX, mouseY, delta);
        this.chat.draw(this, mouseX, mouseY, SugarTabClient.now());
    }

    @Override
    public String text() {
        return this.chatField.getText();
    }

    @Override
    public int cursor() {
        return this.chatField.getCursor();
    }

    @Override
    public void replace(int start, int end, String text) {
        String old = this.chatField.getText();
        text = text.substring(0, Math.min(text.length(), this.chatField.getMaxLength() - old.length() + end - start));
        this.chatField.setText(old.substring(0, start) + text + old.substring(end));
        this.chatField.setCursor(start + text.length());
    }

    @Override
    public int x() {
        return this.chatField.x;
    }

    @Override
    public int y() {
        return this.chatField.y;
    }

    @Override
    public int firstVisible() {
        return this.chatField.firstCharacterIndex;
    }

    @Override
    public int visibleWidth() {
        return this.chatField.getInnerWidth();
    }

    @Override
    public int width() {
        return this.width;
    }

    @Override
    public int height() {
        return this.height;
    }

    @Override
    public int textWidth(String text) {
        return this.textRenderer.getWidth(text);
    }

    @Override
    public void box(int left, int top, int right, int bottom, int color) {
        GuiElement.fill(left, top, right, bottom, color);
    }

    @Override
    public void text(String text, int x, int y, int color) {
        this.textRenderer.drawWithShadow(text, x, y, color);
    }
}
