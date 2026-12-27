package codes.castled.sugartab.client;

import net.minecraft.client.gui.screens.ChatScreen;

/** Keys and the mouse. What these methods return is true when the game must not do anything with it. */
abstract class InputChat extends ChatScreen {
    InputChat(ChatScreen original) {
        super(original.initial);
    }

    abstract boolean key(int key, boolean shift);

    abstract boolean click(int x, int y);

    abstract boolean scroll(int x, int y, int lines);

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return this.key(Keys.old(key), hasShiftDown()) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return button == Keys.LEFT_BUTTON && this.click((int) x, (int) y) || super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double right, double up) {
        return up != 0 && this.scroll((int) x, (int) y, up > 0 ? -1 : 1) || super.mouseScrolled(x, y, right, up);
    }
}
