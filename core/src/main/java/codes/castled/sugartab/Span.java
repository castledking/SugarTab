package codes.castled.sugartab;

/** A part of the text with its own color. */
public final class Span {
    public static final int LITERAL = 0, ARGUMENT = 1, ERROR = 2;

    public final int start, end, kind;

    public Span(int start, int end, int kind) {
        this.start = start;
        this.end = end;
        this.kind = kind;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Span && ((Span) other).start == this.start && ((Span) other).end == this.end && ((Span) other).kind == this.kind;
    }

    @Override
    public int hashCode() {
        return this.start * 31 + this.end * 7 + this.kind;
    }

    @Override
    public String toString() {
        return "LAE".charAt(this.kind) + "" + this.start + "-" + this.end;
    }
}
