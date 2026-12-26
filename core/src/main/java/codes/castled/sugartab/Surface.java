package codes.castled.sugartab;

/** Draws on the screen of one version of the game. Coordinates are those of its menus. */
public interface Surface {
    int width();

    int height();

    int textWidth(String text);

    /** @param color with alpha, like all colors here */
    void box(int left, int top, int right, int bottom, int color);

    void text(String text, int x, int y, int color);
}
