package codes.castled.sugartab.client;

import codes.castled.sugartab.SettingsView;
import net.minecraft.client.gui.screens.Screen;

/** The settings of SugarTab. */
public final class SettingsScreen extends DrawnScreen {
    private final Screen parent;
    private SettingsView view;

    /** @param parent the screen to go back to, or null for the game */
    public SettingsScreen(Screen parent) {
        this.parent = parent;
    }

    @Override
    public void init() {
        super.init();
        Version.type(this.minecraft, this, true);
        if (this.view == null) {
            this.view = SugarTabClient.mod().settings();
        }
    }

    @Override
    public void removed() {
        super.removed();
        Version.type(this.minecraft, this, false);
        SugarTabClient.mod().closed(this.view);
    }

    @Override
    public void onClose() {
        Version.open(this.minecraft, this.parent);
    }

    private void leaveWhenDone() {
        if (this.view.isDone()) {
            this.onClose();
        }
    }

    @Override
    boolean key(int key) {
        boolean used = this.view.key(key);
        this.leaveWhenDone();
        return used;
    }

    @Override
    void type(String letters) {
        for (char letter : letters.toCharArray()) {
            this.view.type(letter);
        }
    }

    @Override
    void click(int x, int y) {
        this.view.click(x, y);
        this.leaveWhenDone();
    }

    @Override
    void scroll(int lines) {
        this.view.scroll(lines);
    }

    @Override
    void draw(Pen pen, int mouseX, int mouseY) {
        pen.box(0, 0, this.width, this.height, 0xD0101010); // the background of the game may be nothing, or too bright
        this.view.draw(pen, mouseX, mouseY);
    }
}
