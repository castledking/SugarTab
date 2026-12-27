package codes.castled.sugartab.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A screen that SugarTab draws. */
abstract class DrawnScreen extends InputScreen {
    abstract void draw(Pen pen, int mouseX, int mouseY);

    @Override
    public void extractRenderState(GuiGraphicsExtractor on) {
        super.extractRenderState(on);
        this.draw(new Pen(on, this.font, this.width, this.height), on.mouseX(), on.mouseY());
    }
}
