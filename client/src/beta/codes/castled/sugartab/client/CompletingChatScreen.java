package codes.castled.sugartab.client;

import codes.castled.sugartab.Chat;
import codes.castled.sugartab.ChatField;
import codes.castled.sugartab.Surface;
import codes.castled.sugartab.SugarTab;
import org.lwjgl.input.Keyboard;
import net.minecraft.client.gui.screen.game.ChatScreen;
import org.lwjgl.input.Mouse;

/** The chat of the game, which asks SugarTab first whenever something happens. */
final class CompletingChatScreen extends ChatScreen implements ChatField, Surface {
    private Chat chat;

    private final SugarTab mod;

    CompletingChatScreen(SugarTab mod) {
        this.mod = mod;
    }

    @Override
    public void init() {
        super.init();
        if (this.chat == null) {
            this.chat = this.mod.open(this);
        }
    }

    @Override
    public void removed() {
        super.removed();
        if (this.chat != null) {
            this.mod.closed(this.chat);
        }
    }

    @Override
    public void keyPressed(char letter, int key) {
        if (key == Keyboard.KEY_RETURN) {
            String command = this.lastChatMessage.trim();
            if (command.equals("/stsync 1") || command.equals("/stsync 2")) {
                SugarTabClient.syncing(command.equals("/stsync 2"));
            }
        }
        if (key == Keyboard.KEY_RETURN && this.mod.sent(this.lastChatMessage.trim(), SugarTabClient.now())) {
            this.minecraft.openScreen(null);
            return;
        }
        boolean shift = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
        if (!this.chat.key(key, shift, SugarTabClient.now())) {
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
        return this.lastChatMessage;
    }

    @Override public int cursor() { return this.lastChatMessage.length(); }

    @Override
    public void replace(int start, int end, String text) {
        String old = this.lastChatMessage;
        int room = Math.max(0, 100 - old.length() + end - start);
        this.lastChatMessage = old.substring(0, start) + text.substring(0, Math.min(room, text.length())) + old.substring(end);
    }

    @Override public int x() { return 4 + this.textWidth("> "); }
    @Override public int y() { return this.height - 12; }
    @Override public int firstVisible() { return 0; }
    @Override public int visibleWidth() { return this.width - this.x() - 4; }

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
        this.fill(left, top, right, bottom, color);
    }

    @Override
    public void text(String text, int x, int y, int color) {
        this.textRenderer.drawWithShadow(text, x, y, color);
    }
}
