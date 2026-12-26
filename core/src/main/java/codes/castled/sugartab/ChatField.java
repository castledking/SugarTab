package codes.castled.sugartab;

/** Where the player types. */
public interface ChatField {
    String text();

    /** The position in the text. Always the end where the game has no cursor. */
    int cursor();

    /** Replaces a part of the text and puts the cursor behind it. */
    void replace(int start, int end, String text);

    /** Where the first visible character is drawn. */
    int x();

    int y();

    /** The first character that is not scrolled out on the left. */
    int firstVisible();

    /** How many pixels the text may be wide before it scrolls. */
    int visibleWidth();
}
