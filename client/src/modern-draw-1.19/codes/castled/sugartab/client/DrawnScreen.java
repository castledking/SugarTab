package codes.castled.sugartab.client;

import com.mojang.blaze3d.vertex.PoseStack;

/** A screen that SugarTab draws. */
abstract class DrawnScreen extends InputScreen {
    abstract void draw(Pen pen, int mouseX, int mouseY);

    @Override
    public void render(PoseStack on, int mouseX, int mouseY, float delta) {
        super.render(on, mouseX, mouseY, delta);
        this.draw(new Pen(on, this.font, this.width, this.height), mouseX, mouseY);
    }
}
