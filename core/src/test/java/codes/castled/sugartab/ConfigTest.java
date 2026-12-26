package codes.castled.sugartab;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigTest {
    @TempDir
    Path folder;

    @Test
    void keepsWhatWasChanged() throws Exception {
        Path file = this.folder.resolve("config/sugartab.properties");
        Config config = Config.load(file);
        assertTrue(Files.exists(file));
        for (String name : Config.names()) {
            assertTrue(config.set(name, config.get(name)), name);
        }
        assertTrue(config.set("lines", "5"));
        assertTrue(config.set("ghostText", "false"));
        assertTrue(config.set("selectedColor", "#112233"));
        assertTrue(config.set("argumentColors", "#80FF0000,#00FF00"));
        assertFalse(config.set("lines", "0"));
        assertFalse(config.set("lines", "many"));
        assertFalse(config.set("ghostText", "maybe"));
        assertFalse(config.set("selectedColor", "red"));
        assertFalse(config.set("file", "x"));
        Config again = Config.load(file);
        assertEquals(5, again.lines);
        assertFalse(again.ghostText);
        assertEquals(0xFF112233, again.selectedColor);
        assertArrayEquals(new int[] {0x80FF0000, 0xFF00FF00}, again.argumentColors);
    }

    @Test
    void somethingWrongInTheFileOnlyLosesThatLine() throws Exception {
        Path file = this.folder.resolve("sugartab.properties");
        Files.write(file, Arrays.asList("lines=ten", "delay=300", "unknown=1"));
        Config config = Config.load(file);
        assertEquals(10, config.lines);
        assertEquals(300, config.delay);
        List<String> lines = Files.readAllLines(file);
        assertTrue(lines.contains("lines=10") && lines.contains("delay=300"), lines.toString());
    }
}
