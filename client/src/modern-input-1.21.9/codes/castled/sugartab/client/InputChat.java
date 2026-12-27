package codes.castled.sugartab.client;

import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/** Keys and the mouse. What these methods return is true when the game must not do anything with it. */
abstract class InputChat extends ChatScreen {
    InputChat(ChatScreen original) {
        super(original.initial, original.isDraft);
    }

    abstract boolean key(int key, boolean shift);

    abstract boolean click(int x, int y);

    abstract boolean scroll(int x, int y, int lines);

    @Override
    public boolean keyPressed(KeyEvent event) {
        return this.key(Keys.old(event.key()), event.hasShiftDown()) || super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        return event.button() == Keys.LEFT_BUTTON && this.click((int) event.x(), (int) event.y()) || super.mouseClicked(event, twice);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double right, double up) {
        return up != 0 && this.scroll((int) x, (int) y, up > 0 ? -1 : 1) || super.mouseScrolled(x, y, right, up);
    }
}
