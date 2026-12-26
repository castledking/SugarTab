package codes.castled.sugartab;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PaceTest {
    /** Counts like CraftBukkit does, on a server that only reaches 16 ticks per second. */
    @Test
    void aPlayerWhoNeverStopsTypingIsNeverKicked() {
        Pace pace = new Pace();
        double server = 0;
        int asked = 0;
        for (long now = 1_000_000; now < 1_600_000; now += 10) {
            server = Math.max(0, server - 0.16);
            if (pace.ask(now, now % 1000 < 500 ? 80 : 160)) {
                server += 10;
                asked++;
            }
            if (now % 15_000 == 0) {
                pace.sent(now);
                server += 20;
                assertTrue(server <= 200, "kicked at " + server);
            }
        }
        assertTrue(asked > 600, "only " + asked);
    }
}
