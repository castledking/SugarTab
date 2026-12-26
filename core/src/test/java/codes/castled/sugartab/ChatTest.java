package codes.castled.sugartab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import codes.castled.sugartab.command.ParsedCommandTest;
import codes.castled.sugartab.protocol.Protocol;
import codes.castled.sugartab.protocol.ServerSide;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

class ChatTest {
    private final FakeGame game = new FakeGame();

    private FakeGame commands() {
        return this.game.type("/").ticks(5).answer("/gamemode", "/give", "/help");
    }

    @Test
    void anAnswerToTabOpensAListWhileTyping() {
        this.commands();
        assertEquals(Arrays.asList("/"), this.game.asked);
        assertEquals("[gamemode] give help minimap sugartab", this.game.list());
        this.game.type("g");
        assertEquals("[gamemode] give", this.game.list(), "what is known is narrowed right away");
        this.game.type("i");
        assertEquals("[give]", this.game.list());
    }

    @Test
    void tabCompletesAndGoesAround() {
        this.commands().type("g");
        assertTrue(this.game.key(Chat.TAB));
        assertEquals("/gamemode", this.game.field.text);
        assertTrue(this.game.key(Chat.TAB));
        assertEquals("/give", this.game.field.text);
        assertTrue(this.game.key(Chat.TAB));
        assertEquals("/gamemode", this.game.field.text);
        assertTrue(this.game.chat.key(Chat.TAB, true, this.game.now));
        assertEquals("/give", this.game.field.text);
        this.game.ticks(10);
        assertEquals("gamemode [give]", this.game.list(), "the list stays while the player goes through it");
        this.game.type(" ");
        assertEquals("", this.game.list());
        this.game.ticks(5);
        assertEquals("/give ", this.game.asked.get(this.game.asked.size() - 1));
        this.game.answer("Alice", "Bob");
        assertEquals("[Alice] Bob", this.game.list());
        this.game.key(Chat.DOWN);
        this.game.key(Chat.TAB);
        assertEquals("/give Bob", this.game.field.text);
    }

    @Test
    void arrowsSelectOnlyWhileTheListIsOpen() {
        this.commands();
        assertTrue(this.game.key(Chat.UP));
        assertEquals("gamemode give help minimap [sugartab]", this.game.list());
        assertTrue(this.game.key(Chat.ESCAPE));
        assertFalse(this.game.key(Chat.ESCAPE), "the second one closes the chat");
        assertFalse(this.game.key(Chat.UP), "goes to the history");
        this.game.ticks(20);
        assertEquals("", this.game.list(), "stays closed until something is typed");
        this.game.type("g");
        assertEquals("[gamemode] give", this.game.list());
    }

    @Test
    void messagesFromTheHistoryDoNotOpenTheList() {
        assertFalse(this.game.key(Chat.UP));
        this.game.field.set("/give");
        this.game.ticks(20);
        assertEquals("", this.game.list());
        assertTrue(this.game.asked.isEmpty());
        assertFalse(this.game.key(Chat.UP));
        this.game.field.set("/g");
        this.game.ticks(20);
        assertTrue(this.game.asked.isEmpty());
        this.game.type("i").ticks(5);
        assertEquals(Collections.singletonList("/gi"), this.game.asked);
    }

    @Test
    void aLateAnswerDoesNotReplaceANewerText() {
        this.game.type("/give ").ticks(5);
        int before = this.game.asked.size();
        this.game.field.set("/tp ");
        this.game.ticks(1).answer("Alice", "Bob");
        assertEquals("", this.game.list(), "that was for another command");
        this.game.ticks(5);
        assertEquals("/tp ", this.game.asked.get(before));
        this.game.answer("Zoe");
        assertEquals("[Zoe]", this.game.list());
    }

    @Test
    void onlyOneRequestIsOnTheWay() {
        this.game.type("/").ticks(5).type("g").ticks(20);
        assertEquals(1, this.game.asked.size());
        this.game.answer("/gamemode").ticks(12);
        assertEquals(Arrays.asList("/", "/g"), this.game.asked);
    }

    @Test
    void aServerThatNeverAnswersDoesNotStopAnything() {
        this.game.type("/msg ").ticks(3);
        this.game.type("a");
        this.game.key(Chat.TAB);
        assertEquals("/msg a", this.game.field.text);
        this.game.ticks(100);
        assertEquals("/msg alex", this.game.field.text, "names help when the server does not");
        assertEquals("[alex] Alice", this.game.list());
    }

    @Test
    void tabWaitsForTheServer() {
        this.game.mod.config.whileTyping = false;
        this.game.type("/gam").ticks(20);
        assertTrue(this.game.asked.isEmpty(), "asks for nothing before Tab");
        this.game.key(Chat.TAB);
        assertEquals(Arrays.asList("/gam"), this.game.asked);
        this.game.answer("/gamemode", "/gamerule");
        assertEquals("/gamemode", this.game.field.text);
        this.game.key(Chat.TAB);
        assertEquals("/gamerule", this.game.field.text);
    }

    @Test
    void typingFastAsksOnlyInTheEnd() {
        this.game.type("/gamemode").ticks(1);
        assertTrue(this.game.asked.isEmpty());
        this.game.ticks(3);
        assertEquals(Arrays.asList("/gamemode"), this.game.asked);
    }

    @Test
    void namesInNormalChat() {
        this.game.type("hi al").ticks(20);
        assertEquals("", this.game.list());
        this.game.key(Chat.TAB);
        assertEquals("hi alex", this.game.field.text);
        this.game.key(Chat.TAB);
        assertEquals("hi Alice", this.game.field.text);
        assertTrue(this.game.asked.isEmpty(), "the server is not needed for that");
        this.game.field.set("");
        this.game.mod.config.namesWhileTyping = true;
        this.game.type("b");
        assertEquals("[Bob]", this.game.list());
        this.game.type("ye ");
        this.game.key(Chat.TAB);
        assertEquals("bye ", this.game.field.text, "Tab without a letter only shows who is there");
        assertEquals("[alex] Alice Bob Zoe", this.game.list());
    }

    @Test
    void withoutAnyWayToAskThereAreNamesAndUsedCommands() {
        this.game.nativeTab = false;
        assertFalse(this.game.mod.sent("/home base", this.game.now));
        assertFalse(this.game.mod.sent("/hat", this.game.now));
        this.game.type("/h");
        assertEquals("[hat] home", this.game.list());
        this.game.type("ome ").ticks(1);
        assertEquals("[alex] Alice Bob Zoe", this.game.list());
        assertTrue(this.game.asked.isEmpty());
    }

    @Test
    void theModsOwnCommandNeverLeavesTheClient() {
        this.game.type("/sugartab gho").ticks(20);
        assertEquals("[ghostText] ghostColor", this.game.list());
        this.game.key(Chat.TAB);
        this.game.type(" f");
        assertEquals("[false]", this.game.list());
        this.game.key(Chat.TAB);
        assertEquals("/sugartab ghostText false", this.game.field.text);
        assertTrue(this.game.mod.sent(this.game.field.text, this.game.now));
        assertFalse(this.game.mod.config.ghostText);
        assertTrue(this.game.asked.isEmpty());
        assertFalse(this.game.mod.sent("/sugartabs", this.game.now));
    }

    @Test
    void whenItIsOffNothingHappens() {
        this.game.mod.config.enabled = false;
        this.game.type("/g").ticks(20);
        assertFalse(this.game.key(Chat.TAB));
        assertFalse(this.game.key(Chat.UP));
        assertFalse(this.game.key(Chat.ESCAPE));
        assertTrue(this.game.asked.isEmpty());
        assertTrue(this.game.draw().isEmpty());
        assertFalse(this.game.mod.nativeAnswer(new String[] {"/give"}), "the game shows it as always");
        assertTrue(this.game.mod.sent("/sugartab enabled true", this.game.now), "or nobody could turn it on again");
        assertTrue(this.game.mod.config.enabled);
    }

    @Test
    void onlyNamesOfPlayersAreNames() {
        this.game.players = Arrays.asList("\u00a7aRanks", "Bob", ".Bedrock_1", "slot 1", "", null, "abcdefghijklmnopqrstuvw");
        this.game.type("hi ");
        this.game.key(Chat.TAB);
        assertEquals("[.Bedrock_1] Bob", this.game.list());
    }

    @Test
    void answersThatNobodyAskedForBelongToTheGame() {
        assertFalse(this.game.mod.nativeAnswer(new String[] {"Alice"}));
    }

    @Test
    void theMouseSelectsAndScrolls() {
        String[] names = new String[30];
        for (int i = 0; i < names.length; i++) {
            names[i] = "item" + (char) ('a' + i / 26) + (char) ('a' + i % 26);
        }
        this.game.type("/give ").ticks(5).answer(names);
        this.game.draw(); // 10 lines from 225 - 120 on, below the word
        assertFalse(this.game.chat.click(2, 110, this.game.now));
        assertTrue(this.game.chat.scroll(45, 110, 3));
        assertTrue(this.game.chat.click(45, 106, this.game.now));
        assertEquals("/give itemad", this.game.field.text);
        assertFalse(this.game.chat.scroll(200, 110, 1), "the messages scroll there");
        for (int i = 0; i < 100; i++) {
            this.game.chat.scroll(45, 110, 3);
        }
        assertTrue(this.game.chat.click(45, 224, this.game.now));
        assertEquals("/give itembd", this.game.field.text);
    }

    @Test
    void drawsLikeTheModernGame() {
        this.commands().type("gi");
        assertEquals(Arrays.asList("/gi 4,228 ffaaaaaa", "ve 22,228 ff808080", "box 9,213 35,225", "give 10,215 ffffff00"), this.game.draw());
        this.game.field.set("/give  Bob stone 1");
        assertEquals(Arrays.asList("/give 4,228 ffaaaaaa", "   34,228 ffaaaaaa", "Bob 46,228 ff55ffff", "  64,228 ffaaaaaa", "stone 70,228 ffffff55", "  100,228 ffaaaaaa", "1 106,228 ff55ff55"), this.game.draw());
    }

    @Test
    void theCursorCanBeInTheMiddle() {
        this.game.field.set("/give Al stone");
        this.game.field.cursor = 8;
        this.game.ticks(5).answer("Alice");
        assertEquals("/give Al", this.game.asked.get(0));
        this.game.key(Chat.TAB);
        assertEquals("/give Alice stone", this.game.field.text);
        assertEquals(11, this.game.field.cursor);
        this.game.key(Chat.TAB);
        assertEquals("/give Alice stone", this.game.field.text);
    }

    @Test
    void aFullFieldDoesNotLoseTheRest() {
        StringBuilder text = new StringBuilder("/say ");
        while (text.length() < 97) {
            text.append('x');
        }
        this.game.field.set(text + " a");
        this.game.ticks(5).answer("abcdef", "agh");
        this.game.key(Chat.TAB);
        assertEquals(text + " ab", this.game.field.text);
        this.game.key(Chat.TAB);
        assertEquals(text + " ag", this.game.field.text);
    }

    private void meetServer() {
        this.game.mod.joined();
        this.game.ticks(1);
        assertEquals(Protocol.HELLO, this.game.sent.get(0)[0]);
        this.game.mod.received(ServerSide.welcome(1, 20, 256));
        for (byte[] part : ServerSide.parts(5, ServerSide.pack(ParsedCommandTest.tree()), 30_000)) {
            this.game.mod.received(part);
        }
        this.game.ticks(1);
        this.game.sent.clear();
    }

    @Test
    void aServerThatKnowsThisGivesMore() {
        this.meetServer();
        this.game.type("/g");
        assertEquals("[gamemode] give", this.game.list(), "the names of commands need no request");
        this.game.type("ive ").ticks(3);
        assertEquals(1, this.game.sent.size());
        assertTrue(this.game.draw().contains("[<targets>] [<item>] [<count>] 40,215 ffaaaaaa"), "what comes next");
        this.game.mod.received(ServerSide.answer(1, 6, 6, new int[] {1, 4, 0}, -1, "", "@a", "All players", "Bob", ""));
        this.game.ticks(1);
        assertEquals("[@a] Bob", this.game.list());
        assertTrue(this.game.draw().contains("All players 62,203 ffaaaaaa"), this.game.drawn.toString());
        this.game.key(Chat.DOWN);
        this.game.key(Chat.TAB);
        this.game.type(" stone 100").ticks(3);
        assertTrue(this.game.draw().contains("100 100,228 ffff5555"), this.game.drawn.toString());
        assertTrue(this.game.asked.isEmpty(), "never in the old way");
        this.game.mod.received(ServerSide.answer(2, 16, 19, new int[] {1, 4, 0, 6, 3, 1, 10, 5, 1}, 16, "Integer must not be more than 99, found 100"));
        this.game.ticks(1);
        assertTrue(this.game.draw().contains("Integer must not be more than 99, found 100 100,215 ffff5555"), this.game.drawn.toString());
    }

    @Test
    void newCommandsArriveWhileTyping() {
        this.meetServer();
        this.game.type("/t").ticks(3);
        assertEquals("[tp] team", this.game.list());
        this.game.mod.received(ServerSide.answer(1, 1, 2, new int[0], -1, "", "tp", "", "team", ""));
        this.game.mod.joined(); // another world, or another server behind the same proxy
        this.game.ticks(1);
        byte[] hello = this.game.sent.get(this.game.sent.size() - 1);
        assertEquals(Protocol.HELLO, hello[0]);
        assertEquals(0, hello[hello.length - 1], "a different backend must send its own commands");
        assertEquals("", this.game.list());
        this.game.ticks(6);
        assertEquals("/t", this.game.asked.get(0), "an ordinary backend gets native requests");
    }

    @Test
    void refreshingCommandsDropsOldResultsAndOutstandingRequests() {
        this.meetServer();
        this.game.type("/g").ticks(4);
        this.game.mod.received(ServerSide.answer(1, 1, 2, new int[0], -1, "", "gone", ""));
        this.game.ticks(1);
        assertEquals("[gone]", this.game.list());
        this.game.type("o").ticks(4);
        for (byte[] part : ServerSide.parts(6, ServerSide.pack(ParsedCommandTest.tree()), 30000)) {
            this.game.mod.received(part);
        }
        this.game.mod.received(ServerSide.answer(2, 1, 3, new int[0], -1, "", "gone", ""));
        this.game.ticks(1);
        assertEquals("", this.game.list());
    }

    @Test
    void turningItOffTellsTheServer() {
        this.meetServer();
        this.game.mod.sent("/sugartab enhanced false", this.game.now);
        assertEquals(Protocol.STOP, this.game.sent.get(0)[0]);
        this.game.type("/g").ticks(3);
        assertEquals(Arrays.asList("/g"), this.game.asked, "back to the old way");
        this.game.mod.sent("/sugartab enhanced true", this.game.now);
        this.game.ticks(1);
        assertEquals(Protocol.HELLO, this.game.sent.get(1)[0]);
    }
}
