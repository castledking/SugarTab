package codes.castled.sugartab.client;

import codes.castled.sugartab.SettingsView;
import codes.castled.sugartab.Surface;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** The settings of SugarTab. The same in all versions up to 1.12.2. */
public final class SettingsScreen extends Screen implements Surface {
    private final Screen parent;
    private SettingsView view;

    /** @param parent the screen to go back to, or null for the game. FML calls this one too. */
    public SettingsScreen(Screen parent) {
        this.parent = parent;
    }

    @Override
    public void init() {
        super.init();
        Keyboard.enableRepeatEvents(true);
        if (this.view == null) {
            this.view = SugarTabClient.mod().settings();
        }
    }

    @Override
    public void removed() {
        super.removed();
        Keyboard.enableRepeatEvents(false);
        SugarTabClient.mod().closed(this.view);
    }

    private void leaveWhenDone() {
        if (this.view.isDone()) {
            this.minecraft.openScreen(this.parent);
        }
    }

    @Override
    public void keyPressed(char letter, int key) {
        if (!this.view.key(key == Keyboard.KEY_NUMPADENTER ? SettingsView.ENTER : key)) {
            this.view.type(letter);
        }
        this.leaveWhenDone();
    }

    @Override
    public void mouseClicked(int x, int y, int button) {
        if (button == 0) {
            this.view.click(x, y);
        }
        this.leaveWhenDone();
    }

    @Override
    public void handleMouse() {
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            this.view.scroll(wheel > 0 ? -1 : 1);
        }
        super.handleMouse();
    }

    @Override
    public void render(int mouseX, int mouseY, float delta) {
        this.renderBackground();
        this.view.draw(this, mouseX, mouseY);
        super.render(mouseX, mouseY, delta);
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
        this.fill(left, top, right, bottom, color); // it was not static before 1.2.4
    }

    @Override
    public void text(String text, int x, int y, int color) {
        this.textRenderer.drawWithShadow(text, x, y, color);
    }
}
