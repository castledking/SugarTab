package codes.castled.sugartab.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Keys and the mouse for a screen of SugarTab. */
abstract class InputScreen extends Screen {
    InputScreen() {
        super(Component.literal("SugarTab"));
    }

    abstract boolean key(int key);

    abstract void type(String letters);

    abstract void click(int x, int y);

    abstract void scroll(int lines);

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return this.key(Keys.old(key)) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char letter, int modifiers) {
        this.type(String.valueOf(letter));
        return true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == Keys.LEFT_BUTTON) {
            this.click((int) x, (int) y);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double right, double up) {
        if (up != 0) {
            this.scroll(up > 0 ? -1 : 1);
        }
        return true;
    }
}
