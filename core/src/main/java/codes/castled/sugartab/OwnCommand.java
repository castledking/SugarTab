package codes.castled.sugartab;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** {@code /sugartab}, which never leaves the client. */
final class OwnCommand {
    static final String NAME = "sugartab";

    private final SugarTab mod;

    OwnCommand(SugarTab mod) {
        this.mod = mod;
    }

    private static boolean is(String text) {
        return text.equals("/" + NAME) || text.startsWith("/" + NAME + " ");
    }

    /** Null when it is about something else. */
    Suggestions suggest(String before) {
        if (!before.startsWith("/" + NAME + " ")) {
            return null;
        }
        String[] words = before.split(" ", -1);
        List<Suggestion> list = new ArrayList<Suggestion>();
        if (words.length == 2) {
            list.add(new Suggestion("list", "Writes all settings into the chat"));
            list.add(new Suggestion("reload", "Reads the settings from the file again"));
            for (String name : Config.names()) {
                list.add(new Suggestion(name, Config.info(name)));
            }
        } else if (words.length == 3 && Config.names().contains(words[1])) {
            String now = this.mod.config.get(words[1]);
            for (String value : now.equals("true") || now.equals("false") ? Arrays.asList("true", "false") : Arrays.asList(now, new Config().get(words[1]))) {
                Suggestion suggestion = new Suggestion(value, value.equals(now) ? "Now" : "");
                if (list.isEmpty() || !list.get(0).text.equals(value)) {
                    list.add(suggestion);
                }
            }
        }
        String typed = words[words.length - 1];
        List<Suggestion> fitting = new ArrayList<Suggestion>();
        for (Suggestion suggestion : list) {
            if (Suggestions.startsWith(suggestion.text, typed)) {
                fitting.add(suggestion);
            }
        }
        return new Suggestions(before.length() - typed.length(), before.length(), fitting);
    }

    /** False when it is another command. */
    boolean run(String text) {
        text = text.trim();
        if (!is(text)) {
            return false;
        }
        String[] words = text.split(" +");
        Game game = this.mod.game;
        Config config = this.mod.config;
        if (words.length == 1) {
            this.mod.openSettings();
        } else if (words.length == 2 && words[1].equals("list")) {
            game.print("SugarTab " + SugarTab.VERSION + ", " + this.mod.level());
            for (String name : Config.names()) {
                game.print("  " + name + " = " + config.get(name));
            }
        } else if (words.length == 2 && words[1].equals("reload")) {
            config.reload();
            this.mod.configured();
            game.print("SugarTab read its settings again");
        } else if (words.length == 2 && Config.names().contains(words[1])) {
            game.print(words[1] + " = " + config.get(words[1]));
            if (!Config.info(words[1]).isEmpty()) {
                game.print(Config.info(words[1]));
            }
        } else if (words.length == 3 && config.set(words[1], words[2])) {
            this.mod.configured();
            game.print(words[1] + " = " + config.get(words[1]) + (config.enabled ? "" : ". To turn everything on again: /sugartab enabled true"));
        } else {
            game.print("Usage: /sugartab [list | reload | <setting> [value]]");
        }
        return true;
    }
}
