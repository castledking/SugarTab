package codes.castled.sugartab.protocol;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codes.castled.sugartab.command.CommandTree;
import codes.castled.sugartab.command.ParsedCommand;
import codes.castled.sugartab.command.ParsedCommandTest;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ProtocolTest {
    private final List<Protocol.Answer> answers = new ArrayList<Protocol.Answer>();
    private int trees;
    private final Session.Listener listener = new Session.Listener() {
        @Override
        public void answered(Protocol.Answer answer) {
            ProtocolTest.this.answers.add(answer);
        }

        @Override
        public void treeChanged() {
            ProtocolTest.this.trees++;
        }
    };
    private final Session session = new Session();

    private static String hex(byte[] bytes) {
        StringBuilder hex = new StringBuilder();
        for (byte b : bytes) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }

    /** The same file is a test for servers, so both sides mean the same bytes. */
    @Test
    void theExamplesInTheDocumentationAreRight() throws Exception {
        List<String> lines = Arrays.asList(
            "hello=" + hex(Protocol.hello("0.1.0 1.8.9 forge", 0x1122334455667788L)),
            "request=" + hex(Protocol.request(300, "/give Zo\u00eb ")),
            "stop=" + hex(Protocol.stop()),
            "welcome=" + hex(ServerSide.welcome(1, 20, 256)),
            "answer=" + hex(ServerSide.answer(300, 6, 8, new int[] {1, 4, 0, 6, 2, 1}, -1, "", "Zo\u00eb", "", "Zorro", "A fox")),
            "error=" + hex(ServerSide.answer(301, 0, 0, new int[0], 6, "No player was found")),
            "tree=" + hex(ServerSide.parts(7, new byte[] {1, 2, 3}, 2).get(1)));
        assertEquals(lines, Files.readAllLines(Paths.get("../docs/protocol-examples.txt")));
    }

    @Test
    void aTreeArrivesInParts() {
        this.session.receive(ServerSide.welcome(1, 20, 256), this.listener);
        byte[] packed = ServerSide.pack(ParsedCommandTest.tree());
        List<byte[]> parts = ServerSide.parts(5, packed, 100);
        assertTrue(parts.size() > 2, "" + parts.size());
        for (byte[] part : parts) {
            assertNull(this.session.tree());
            this.session.receive(part, this.listener);
        }
        CommandTree tree = this.session.tree();
        assertNotNull(tree);
        assertEquals(1, this.trees);
        String deep = "/execute as @a as @s run give @p stone 5";
        assertEquals(ParsedCommand.parse(ParsedCommandTest.tree(), deep).spans, ParsedCommand.parse(tree, deep).spans);
        assertEquals("[E15-18]", ParsedCommand.parse(tree, "/give @a stone 100").spans.subList(3, 4).toString());
        assertArrayEquals(Protocol.hello("x", 5), this.session.hello("x"), "tells which tree it has");

        // Half of one, and then a newer one
        this.session.receive(ServerSide.parts(6, packed, 100).get(0), this.listener);
        this.session.receive(ServerSide.parts(8, packed, 100).get(1), this.listener);
        assertSame(tree, this.session.tree());
        for (byte[] part : ServerSide.parts(9, packed, 100)) {
            this.session.receive(part, this.listener);
        }
        assertEquals(2, this.trees);
    }

    @Test
    void onlyTheLastRequestCounts() {
        this.session.receive(ServerSide.welcome(1, 20, 256), this.listener);
        this.session.request("/a");
        this.session.request("/ab");
        this.session.receive(ServerSide.answer(1, 1, 2, new int[0], -1, "", "abc", ""), this.listener);
        assertTrue(this.answers.isEmpty());
        this.session.receive(ServerSide.answer(2, 1, 3, new int[0], -1, "", "abc", "tip"), this.listener);
        assertEquals("[abc (tip)]", this.answers.get(0).suggestions.list.toString());
    }

    @Test
    void nothingIsBelievedBeforeTheWelcomeOrFromAnotherVersion() {
        this.session.request("/a");
        this.session.receive(ServerSide.answer(1, 1, 2, new int[0], -1, "", "abc", ""), this.listener);
        assertTrue(this.answers.isEmpty());
        this.session.receive(ServerSide.welcome(2, 20, 256), this.listener);
        assertFalse(this.session.welcomed());
    }

    @Test
    void brokenBytesNeverBreakAnything() {
        Random random = new Random(1);
        this.session.receive(ServerSide.welcome(1, 20, 256), this.listener);
        List<byte[]> good = new ArrayList<byte[]>(ServerSide.parts(5, ServerSide.pack(ParsedCommandTest.tree()), 30_000));
        good.add(ServerSide.answer(1, 1, 2, new int[] {1, 1, 0}, 3, "x", "abc", "d"));
        java.io.PrintStream err = System.err;
        System.setErr(new java.io.PrintStream(new java.io.ByteArrayOutputStream()));
        try {
            for (int i = 0; i < 20_000; i++) {
                byte[] bad = good.get(i % good.size()).clone();
                for (int change = random.nextInt(4); change >= 0; change--) {
                    bad[1 + random.nextInt(bad.length - 1)] = (byte) random.nextInt(256);
                }
                this.session.receive(Arrays.copyOf(bad, random.nextInt(bad.length) + 1), this.listener);
            }
            byte[] bomb = ServerSide.deflate(new byte[40 << 20]);
            for (byte[] part : ServerSide.parts(6, bomb, 30_000)) {
                this.session.receive(part, this.listener);
            }
        } finally {
            System.setErr(err);
        }
        assertTrue(this.session.welcomed());
    }
}
