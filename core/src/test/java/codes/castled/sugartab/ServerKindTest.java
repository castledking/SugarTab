package codes.castled.sugartab;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ServerKindTest {
    @Test
    void namesOfVersions() {
        for (String version : new String[] {"1.12.2", "1.11.1-1.11.2", "1.10.x", "1.9", "1.8.x", "1.7.2-1.7.5", "1.5-1.5.1", "1.3.1-1.3.2"}) {
            assertEquals(ServerKind.ANSWERS_TAB, ServerKind.of(version), version);
        }
        for (String version : new String[] {"1.2.4-1.2.5", "1.1", "1.0.0-1.0.1", "b1.8-b1.8.1", "b1.7-b1.7.3", "a1.0.15", "c0.28-c0.30", "c0.30 CPE"}) {
            assertEquals(ServerKind.SILENT, ServerKind.of(version), version);
        }
        for (String version : new String[] {null, "1.13", "1.16.4-1.16.5", "1.20.5-1.20.6", "1.21.11", "26.1-26.1.2", "26.4.1", "Combat Test 8c", "20w14infinite", "3D Shareware", "Bedrock 1.21.90", ""}) {
            assertEquals(ServerKind.MODERN, ServerKind.of(version), String.valueOf(version));
        }
    }
}
