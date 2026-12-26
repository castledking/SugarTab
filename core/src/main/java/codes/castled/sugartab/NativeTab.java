package codes.castled.sugartab;

/**
 * The request that old versions send when somebody presses Tab. It has no number, and some servers do not answer every
 * one, so there is never more than one on the way.
 */
final class NativeTab {
    /** Nobody waits longer than this for a server. */
    static final int LOST = 3_000;

    private final Game game;
    private final Pace pace;
    private String asked;
    private long at;
    private boolean late;

    NativeTab(Game game, Pace pace) {
        this.game = game;
        this.pace = pace;
    }

    /** @param pressed whether the player pressed Tab, and does not only type */
    boolean ask(String text, long now, boolean pressed) {
        if (this.asked != null) {
            if (now - this.at < LOST) {
                return false;
            }
            this.late = true; // its answer can still come, and look like the one to this request
        }
        if (!this.pace.ask(now, pressed ? 160 : 80) || !this.game.askNatively(text)) {
            return false;
        }
        this.asked = text;
        this.at = now;
        return true;
    }

    /** The text that this answers, or null when nobody asked, or it answers something older. */
    String answered(String[] answer) {
        String text = this.asked;
        if (text == null) {
            return null;
        }
        if (this.late && answer.length > 0) {
            String word = text.substring(text.lastIndexOf(' ') + 1);
            boolean fits = false;
            for (String line : answer) {
                fits |= line != null && (Suggestions.startsWith(line, word) || Suggestions.startsWith(line.substring(line.indexOf(':') + 1), word));
            }
            if (!fits) {
                return null;
            }
        }
        this.late = false;
        this.asked = null;
        return text;
    }
}
