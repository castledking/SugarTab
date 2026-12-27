package codes.castled.sugartab;

import java.util.Collection;

/** What the shared code needs from one version of the game. Only used on the thread that draws. */
public interface Game {
    /** The names of all players that the game knows about. */
    Collection<String> players();

    /** Commands that other mods in this game handle themselves, without the slash. */
    Collection<String> clientCommands();

    /** Whether this version can ask a server for completions at all. Those before 1.3 cannot. */
    boolean canAskNatively();

    /**
     * Asks in the way that this version of the game always did when somebody pressed Tab. The answer goes to
     * {@link SugarTab#nativeAnswer}.
     *
     * @param text the text up to the cursor
     * @return false when it could not be sent
     */
    boolean askNatively(String text);

    /**
     * Sends a message of {@link codes.castled.sugartab.protocol.Protocol}.
     *
     * @return false when there is no way to do that which every server understands or ignores
     */
    boolean send(byte[] message);

    /** Shows a line in the chat that only this player sees. */
    void print(String line);

    /** Shows a screen with {@link SugarTab#settings()}. */
    void openSettings();
}
