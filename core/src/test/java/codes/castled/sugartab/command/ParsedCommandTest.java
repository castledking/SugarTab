package codes.castled.sugartab.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codes.castled.sugartab.command.CommandTree.Node;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

public class ParsedCommandTest {
    private static final double NONE = Double.NEGATIVE_INFINITY, ANY = Double.POSITIVE_INFINITY;

    private static Node literal(String name, int redirect, int... children) {
        return new Node(name, null, "", 0, NONE, ANY, true, "", children, redirect);
    }

    private static Node argument(String name, String type, int shape, double least, double most, int... children) {
        return new Node(null, name, type, shape, least, most, true, "", children, -1);
    }

    /** Commands of the real game, with the same shapes. */
    public static CommandTree tree() {
        List<Node> nodes = new ArrayList<Node>();
        nodes.add(new Node(null, null, "", 0, NONE, ANY, false, "", new int[] {1, 4, 8, 10, 16, 19}, -1));
        nodes.add(literal("gamemode", -1, 2, 3)); // 1
        nodes.add(literal("creative", -1)); // 2
        nodes.add(literal("survival", -1)); // 3
        nodes.add(literal("give", -1, 5)); // 4
        nodes.add(argument("targets", "minecraft:entity", CommandTree.NESTED, NONE, ANY, 6)); // 5
        nodes.add(argument("item", "minecraft:item_stack", CommandTree.NESTED, NONE, ANY, 7)); // 6
        nodes.add(argument("count", "brigadier:integer", CommandTree.WORD, 1, 99)); // 7
        nodes.add(literal("say", -1, 9)); // 8
        nodes.add(argument("message", "minecraft:message", CommandTree.REST, NONE, ANY)); // 9
        nodes.add(literal("execute", -1, 11, 13)); // 10
        nodes.add(literal("as", -1, 12)); // 11
        nodes.add(new Node(null, "targets", "minecraft:entity", CommandTree.NESTED, NONE, ANY, false, "", new int[0], 10)); // 12
        nodes.add(literal("run", 0)); // 13
        nodes.add(argument("location", "minecraft:vec3", CommandTree.WORDS + 3, NONE, ANY)); // 14
        nodes.add(argument("destination", "minecraft:entity", CommandTree.NESTED, NONE, ANY, 14)); // 15
        nodes.add(literal("tp", -1, 14, 15)); // 16
        nodes.add(argument("flag", "brigadier:bool", CommandTree.WORD, NONE, ANY)); // 17
        nodes.add(argument("name", "brigadier:string", CommandTree.QUOTABLE, NONE, ANY, 17)); // 18
        nodes.add(literal("team", -1, 18)); // 19
        return new CommandTree(nodes, 0);
    }

    private static String parse(String text) {
        ParsedCommand parsed = ParsedCommand.parse(tree(), text);
        return parsed.spans + " " + parsed.parent + "@" + parsed.lastWord + (parsed.error < 0 ? "" : " wrong at " + parsed.error);
    }

    @Test
    void findsWhereEveryWordBelongs() {
        assertEquals("[] <null>@1", parse("/"));
        assertEquals("[L1-3] <null>@1", parse("/ga"));
        assertEquals("[L1-9] <null>@1", parse("/gamemode"));
        assertEquals("[L1-9] gamemode@10", parse("/gamemode "));
        assertEquals("[L1-9, L10-14] gamemode@10", parse("/gamemode crea"));
        assertEquals("[L1-5, A6-20, A21-47, A48-50] <item>@48", parse("/give @a[name=\"x y\"] diamond_sword[damage=1, a] 64"));
    }

    @Test
    void onlySaysThatSomethingIsWrongWhenItIs() {
        assertEquals("[E1-4] <null>@1 wrong at 1", parse("/xyz"));
        assertEquals("[E1-3] <null>@3 wrong at 1", parse("/g "));
        assertEquals("[L1-9, E10-15] gamemode@10 wrong at 10", parse("/gamemode crazy"));
        assertEquals("[L1-9, L10-18, E18-20] creative@18 wrong at 18", parse("/gamemode creative x"));
        assertEquals("[L1-5, A6-8, A9-14, E15-18] <item>@15 wrong at 15", parse("/give @a stone 100"));
        assertEquals("[L1-5, A6-8, A9-14, E15-17] <item>@15 wrong at 15", parse("/give @a stone 1x"));
        assertEquals("[L1-5, A6-11, A12-15] <name>@12", parse("/team \"a b\" fal"));
        assertEquals("[L1-5, A6-7, E8-11] <name>@8 wrong at 8", parse("/team a yes"));
    }

    @Test
    void goesAroundInExecute() {
        assertEquals("[L1-8, L9-11, A12-14, L15-17, A18-20, L21-24, L25-29] run@25", parse("/execute as @a as @s run give"));
        assertEquals("[L1-8, L9-12, L13-16, A17-22] say@17", parse("/execute run say hi yo"));
        StringBuilder deep = new StringBuilder("/execute");
        for (int i = 0; i < 40; i++) {
            deep.append(" as @a");
        }
        long before = System.nanoTime();
        assertEquals(-1, ParsedCommand.parse(tree(), deep.toString()).error);
        assertTrue(System.nanoTime() - before < 500_000_000L);
    }

    @Test
    void triesAllMeanings() {
        assertEquals("[L1-3, A4-11] tp@4", parse("/tp ~ ~1 ~-"));
        assertEquals("[L1-3, A4-12] tp@4", parse("/tp ~ ~1 ~-2"));
        assertEquals("[L1-3, A4-9, A10-15] <destination>@10", parse("/tp Alice 1 2 3"));
    }

    @Test
    void tellsWhatComesNext() {
        CommandTree tree = tree();
        assertEquals("[[<targets>] [<item>] [<count>]]", usage(tree, "/give "));
        assertEquals("[[<count>]]", usage(tree, "/give @a stone "));
        assertEquals("[[<location>], [<destination>] [<location>]]", usage(tree, "/tp "));
        assertEquals("[]", usage(tree, "/gamemode "));
        assertEquals("[[<targets>] ...]", usage(tree, "/execute as "));
    }

    private static String usage(CommandTree tree, String text) {
        return tree.usage(ParsedCommand.parse(tree, text).parent).toString();
    }

    @Test
    void suggestsLiterals() {
        ParsedCommand parsed = ParsedCommand.parse(tree(), "/g");
        assertEquals("[gamemode, give]", CommandTree.literals(Arrays.asList(parsed.parent), "g").toString());
        parsed = ParsedCommand.parse(tree(), "/execute as @a run ");
        assertEquals("[gamemode, give, say, execute, tp, team]", CommandTree.literals(Arrays.asList(parsed.parent), "").toString());
    }
}
