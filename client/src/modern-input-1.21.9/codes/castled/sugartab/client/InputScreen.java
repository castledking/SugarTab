package codes.castled.sugartab.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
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
    public boolean keyPressed(KeyEvent event) {
        return this.key(Keys.old(event.key())) || super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        this.type(event.codepointAsString());
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() == Keys.LEFT_BUTTON) {
            this.click((int) event.x(), (int) event.y());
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
