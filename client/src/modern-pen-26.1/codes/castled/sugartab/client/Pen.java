package codes.castled.sugartab.client;

import codes.castled.sugartab.Surface;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Draws for SugarTab, during one picture. */
final class Pen implements Surface {
    private final GuiGraphicsExtractor on;
    private final Font font;
    private final int width, height;

    Pen(GuiGraphicsExtractor on, Font font, int width, int height) {
        this.on = on;
        this.font = font;
        this.width = width;
        this.height = height;
    }

    @Override
    public int width() {
        return this.width;
    }

    @Override
    public int height() {
        return this.height;
    }

    @Override
    public int textWidth(String text) {
        return this.font.width(text);
    }

    @Override
    public void box(int left, int top, int right, int bottom, int color) {
        this.on.fill(left, top, right, bottom, color);
    }

    @Override
    public void text(String text, int x, int y, int color) {
        this.on.text(this.font, text, x, y, color);
    }
}
