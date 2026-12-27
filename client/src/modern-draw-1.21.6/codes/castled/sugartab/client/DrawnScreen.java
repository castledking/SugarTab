package codes.castled.sugartab.client;

import net.minecraft.client.gui.GuiGraphics;

/** A screen that SugarTab draws. */
abstract class DrawnScreen extends InputScreen {
    abstract void draw(Pen pen, int mouseX, int mouseY);

    @Override
    public void render(GuiGraphics on, int mouseX, int mouseY, float delta) {
        super.render(on, mouseX, mouseY, delta);
        this.draw(new Pen(on, this.font, this.width, this.height), mouseX, mouseY);
    }
}
