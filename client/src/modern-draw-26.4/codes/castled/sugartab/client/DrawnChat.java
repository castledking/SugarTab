package codes.castled.sugartab.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;

/** The chat with something drawn above it. */
abstract class DrawnChat extends InputChat {
    DrawnChat(ChatScreen original) {
        super(original);
    }

    abstract void draw(Pen pen, int mouseX, int mouseY);

    @Override
    public void extractRenderState(GuiGraphicsExtractor on) {
        super.extractRenderState(on);
        on.nextStratum();
        this.draw(new Pen(on, this.font, this.width, this.height), on.mouseX(), on.mouseY());
    }
}
