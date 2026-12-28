package codes.castled.sugartab.bukkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codes.castled.sugartab.command.CommandTree;
import codes.castled.sugartab.command.ParsedCommand;
import codes.castled.sugartab.protocol.Out;
import codes.castled.sugartab.protocol.Protocol;
import codes.castled.sugartab.protocol.Session;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** What the plugin writes, read by what the mod has for it. */
class TreeTest {
    private final Session session = new Session();
    private final List<Protocol.Answer> answers = new ArrayList<Protocol.Answer>();

    private void receive(byte[] message) {
        assertTrue(message.length <= 30_000, "Too long: " + message.length);
        this.session.receive(message, new Session.Listener() {
            @Override
            public void answered(Protocol.Answer answer) {
                TreeTest.this.answers.add(answer);
            }

            @Override
            public void treeChanged() {
            }
        });
    }

    private CommandTree tree(CommandTreeData data) {
        this.receive(new Out().number(1).number(1).number(10).number(256).bytes());
        for (byte[] part : data.messages(30_000)) this.receive(part);
        return this.session.tree();
    }

    private static CommandTree.Node child(CommandTree.Node node, int index) {
        return node.children().get(index);
    }

    @Test
    void commandsWithUsages() {
        CommandTreeData.Builder builder = new CommandTreeData.Builder();
        builder.add("warp", Usages.parse("Go to a warp", "/<command> <warp> [player]"));
        builder.add("spawn", Usages.parse("", "/spawn"));
        builder.add("minecraft:tp", Usages.UNKNOWN);
        CommandTree tree = this.tree(builder.build());
        assertEquals(3, tree.root.children().size());

        CommandTree.Node warp = child(tree.root, 0);
        assertEquals("Go to a warp", warp.description);
        assertFalse(warp.executable);
        assertEquals(Collections.singletonList("<warp> [<player>]"), tree.usage(warp));
        assertEquals(-1, ParsedCommand.parse(tree, "/warp home Bob and more").error, "Usages are only a hint");

        CommandTree.Node spawn = child(tree.root, 1);
        assertEquals("/spawn", spawn.description);
        assertTrue(spawn.executable);
        assertEquals(-1, ParsedCommand.parse(tree, "/spawn other").error, "It may still take arguments");
        assertEquals(1, ParsedCommand.parse(tree, "/unknown").error);
        assertEquals(-1, ParsedCommand.parse(tree, "/minecraft:tp 1 2 3").error);
    }

    @Test
    void manyCommandsComeInParts() {
        CommandTreeData.Builder builder = new CommandTreeData.Builder();
        java.util.Random random = new java.util.Random(1);
        for (int i = 0; i < 4_000; i++) builder.add("c" + i, new Usages.Usage(Long.toHexString(random.nextLong()) + Long.toHexString(random.nextLong()), Collections.singletonList(Usages.MORE)));
        CommandTreeData data = builder.build();
        assertTrue(data.messages(30_000).size() > 1);
        assertEquals(4_000, this.tree(data).root.children().size());
    }

    @Test
    void sameCommandsHaveTheSameId() {
        assertEquals(one("a").id, one("a").id);
        assertFalse(one("a").id == one("b").id);
    }

    private static CommandTreeData one(String label) {
        CommandTreeData.Builder builder = new CommandTreeData.Builder();
        builder.add(label, Usages.UNKNOWN);
        return builder.build();
    }

    @Test
    void usages() {
        assertEquals("<player> <item> [amount]", names("/give <player> <item> [amount]"));
        assertEquals("<player> [reason]", names("Usage: /ban <player> [<reason>]"));
        assertEquals("<on|off>", names("/<command> <on|off>"));
        assertEquals("[...]", names("/home"));
        assertEquals("[...]", names("/time set <value>"));
        assertEquals("<name> [...]", names("/region <name> (add|remove) <player>"));
        assertEquals("[...]", names(""));
        assertEquals("[...]", names(null));
        assertEquals("[...]", names("commands.give.usage"));
        assertEquals("[a] [b]", names("\u00a7c/x [a] <b>"));
        assertEquals("/time set <value>", Usages.parse(null, "/time set <value>").description);
        assertEquals("", Usages.parse("A Mojang provided command.", "commands.give.usage").description);
    }

    private static String names(String usage) {
        StringBuilder text = new StringBuilder();
        for (Usages.Argument argument : Usages.parse("d", usage).arguments) {
            text.append(text.length() == 0 ? "" : " ").append(argument.optional ? "[" + argument.name + "]" : "<" + argument.name + ">");
        }
        return text.toString();
    }

    @Test
    void prefixRepliesCannotRestoreHiddenCommands() {
        assertEquals(Arrays.asList("/Help", "warp"), TabServer.roots(
            Arrays.asList("help", "warp"), Arrays.asList("/Help", "/private", "warp", "secret")));
    }

    @Test
    void modernPlayersSeeOnlyNamesInBothFilteredLists() {
        List<String> bukkit = Arrays.asList("warp", "help", "/warp", "warphome", "a b", "", "lab:warp");
        List<String> visible = TabServer.labels(bukkit, name -> !name.equals("warphome"));
        assertEquals(Arrays.asList("help", "lab:warp", "warp"), visible);
        assertEquals(Collections.singletonList("/warp"), ModernCommands.matching(visible, "Wa"));
        assertEquals(Collections.singletonList("/lab:warp"), ModernCommands.matching(visible, "lab:"));
        assertTrue(TabServer.listed(visible, "HELP"));
        assertFalse(TabServer.listed(visible, "warphome"));
        assertTrue(TabServer.labels(bukkit, name -> false).isEmpty());
        assertTrue(TabServer.labels(bukkit).contains("warphome"));
    }

    @Test
    void unlistedArgumentsHaveNoCompletionsAndMarkTheFirstLetter() {
        this.receive(new Out().number(1).number(1).number(10).number(256).bytes());
        this.session.request("/unlisted ");
        this.receive(TabServer.unknown(1));
        assertEquals("[] 0 0", text(0));
        assertEquals(1, this.answers.get(0).errorAt);
        assertEquals("Unknown command", this.answers.get(0).error);
    }

    @Test
    void answers() {
        this.receive(new Out().number(1).number(1).number(10).number(256).bytes());
        this.session.request("/wa");
        this.receive(TabServer.encode(1, "/wa", Arrays.asList("/warp", "/warps")));
        this.session.request("/warp h");
        this.receive(TabServer.encode(2, "/warp h", Arrays.asList("harbor", "hill")));
        this.session.request("/warp x");
        this.receive(TabServer.encode(3, "/warp x", Collections.<String>emptyList()));
        assertEquals(3, this.answers.size());
        assertEquals("[warp, warps] 1 3", text(0));
        assertEquals("[harbor, hill] 6 7", text(1));
        assertEquals("[] 0 0", text(2));

        this.session.request("/a ");
        List<String> words = new ArrayList<String>();
        for (int i = 0; i < 20_000; i++) words.add("word" + i);
        this.receive(TabServer.encode(4, "/a ", words));
        assertTrue(this.answers.get(3).suggestions.list.size() > 1_000);
    }

    private String text(int index) {
        Protocol.Answer answer = this.answers.get(index);
        List<String> texts = new ArrayList<String>();
        for (codes.castled.sugartab.Suggestion one : answer.suggestions.list) texts.add(one.text);
        return texts + " " + answer.suggestions.start + " " + answer.suggestions.end;
    }
}
