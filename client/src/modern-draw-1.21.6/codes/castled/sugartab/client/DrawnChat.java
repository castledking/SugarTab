package codes.castled.sugartab.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;

/** The chat with something drawn above it. */
abstract class DrawnChat extends InputChat {
    DrawnChat(ChatScreen original) {
        super(original);
    }

    abstract void draw(Pen pen, int mouseX, int mouseY);

    @Override
    public void render(GuiGraphics on, int mouseX, int mouseY, float delta) {
        super.render(on, mouseX, mouseY, delta);
        on.nextStratum();
        this.draw(new Pen(on, this.font, this.width, this.height), mouseX, mouseY);
    }
}
