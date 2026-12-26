package codes.castled.sugartab;

/** One line in the list. */
public final class Suggestion {
    /** What replaces the word at the cursor. */
    public final String text;
    /** More about it, or an empty text. */
    public final String tooltip;

    public Suggestion(String text, String tooltip) {
        this.text = text;
        this.tooltip = tooltip;
    }

    public Suggestion(String text) {
        this(text, "");
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Suggestion && ((Suggestion) other).text.equals(this.text) && ((Suggestion) other).tooltip.equals(this.tooltip);
    }

    @Override
    public int hashCode() {
        return this.text.hashCode();
    }

    @Override
    public String toString() {
        return this.tooltip.isEmpty() ? this.text : this.text + " (" + this.tooltip + ")";
    }
}
