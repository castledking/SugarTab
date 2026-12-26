package codes.castled.sugartab;

/**
 * Keeps old servers from taking completions for spam. CraftBukkit counts 10 for every request and 20 for every message,
 * takes 1 away per tick, and kicks at 200 when somebody sends a message. This counts the same and stops long before that.
 */
final class Pace {
    private static final double PER_MILLISECOND = 0.015; // a bit less than 20 per second, as servers lag
    private double count;
    private long last;

    /** @param most while typing 80, and more when the player pressed Tab */
    boolean ask(long now, int most) {
        this.pass(now);
        if (this.count + 10 > most) {
            return false;
        }
        this.count += 10;
        return true;
    }

    void sent(long now) {
        this.pass(now);
        this.count += 20;
    }

    private void pass(long now) {
        this.count = Math.max(0, this.count - (now - this.last) * PER_MILLISECOND);
        this.last = now;
    }
}
