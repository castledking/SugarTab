package codes.castled.sugartab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SyncedCommandsTest {
    private final FakeGame game = new FakeGame();
    private final SyncedCommands synced = new SyncedCommands(this.game.mod);

    @Test
    void onlyListensAfterTheCommand() {
        assertFalse(this.synced.receive("SugarTab1: home warp", 100));
        this.synced.sent("/stsync 1", 200);
        assertTrue(this.synced.receive("SugarTab1: home warp", 300));
        assertFalse(this.synced.receive("SugarTab1: not/a/name", 300));
        assertFalse(this.synced.receive("<Bob> hello", 300));
        assertTrue(this.synced.names().isEmpty(), "until the last line");
        assertTrue(this.synced.receive("\u00a7fSugarTab1: spawn", 300));
        assertTrue(this.synced.receive("SugarTab1: .", 300));
        assertEquals("[home, warp, spawn]", this.synced.names().toString());
        assertFalse(this.synced.receive("SugarTab1: more", 400));
        this.synced.tick(60_299);
        assertEquals(3, this.synced.names().size());
        this.synced.tick(60_300);
        assertTrue(this.synced.names().isEmpty());
    }

    @Test
    void aSubscriptionReplacesTheNames() {
        this.synced.sent("/stsync 2", 0);
        this.synced.receive("SugarTab2: home", 10);
        this.synced.receive("SugarTab2: .", 10);
        this.synced.receive("SugarTab2: warp", 2_000);
        this.synced.receive("SugarTab2: .", 2_000);
        assertEquals("[warp]", this.synced.names().toString());
        this.synced.clear();
        assertTrue(this.synced.names().isEmpty());
        assertFalse(this.synced.receive("SugarTab2: home", 2_100));
    }

    @Test
    void nothingWhileItIsOff() {
        this.game.mod.config.enhanced = false;
        this.synced.sent("/stsync 1", 0);
        assertFalse(this.synced.receive("SugarTab1: home", 10));
    }
}
