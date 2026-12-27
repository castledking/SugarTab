package codes.castled.sugartab;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** What could replace a part of the text in the chat. */
public final class Suggestions {
    public static final Suggestions NONE = new Suggestions(0, 0, Collections.<Suggestion>emptyList());

    public final int start, end;
    public final List<Suggestion> list;

    public Suggestions(int start, int end, List<Suggestion> list) {
        this.start = start;
        this.end = end;
        this.list = Collections.unmodifiableList(list);
    }

    public boolean isEmpty() {
        return this.list.isEmpty();
    }

    /** Those of these names that start with the word at the end of the text. */
    public static Suggestions ofNames(String text, Collection<String> names) {
        int start = text.lastIndexOf(' ') + 1;
        List<String> sorted = new ArrayList<String>(new java.util.LinkedHashSet<String>(names));
        sort(sorted);
        List<Suggestion> list = new ArrayList<Suggestion>();
        for (String name : sorted) {
            if (startsWith(name, text.substring(start))) {
                list.add(new Suggestion(name));
            }
        }
        return new Suggestions(start, text.length(), list);
    }

    /**
     * The answer that servers always gave to Tab. Every line replaces the last word, and the slash is a part of the first
     * word.
     */
    public static Suggestions ofNativeAnswer(String text, String[] answer) {
        int start = text.lastIndexOf(' ') + 1;
        boolean name = start == 0 && text.startsWith("/");
        List<Suggestion> list = new ArrayList<Suggestion>(answer.length);
        for (String line : answer) {
            if (line == null) {
                continue;
            }
            if (name && line.startsWith("/")) {
                line = line.substring(1);
            }
            Suggestion suggestion = new Suggestion(line);
            if (!line.isEmpty() && !list.contains(suggestion)) {
                list.add(suggestion);
            }
        }
        return new Suggestions(name ? 1 : start, text.length(), list);
    }

    /**
     * The ones that still fit after the player typed on, until there is a better answer.
     *
     * @param before the text up to the cursor that this belongs to
     * @param now the text up to the cursor
     */
    public Suggestions narrowed(String before, String now) {
        if (now.equals(before)) {
            return this;
        }
        if (now.length() < this.end || !now.startsWith(before)) {
            return NONE; // fewer letters can have more answers
        }
        String typed = now.substring(this.start);
        if (typed.indexOf(' ') >= 0) {
            return NONE;
        }
        List<Suggestion> matches = new ArrayList<Suggestion>();
        for (Suggestion suggestion : this.list) {
            if (startsWith(suggestion.text, typed) || startsWith(suggestion.text.substring(suggestion.text.indexOf(':') + 1), typed)) {
                matches.add(suggestion); // servers find minecraft:stone when somebody types stone
            }
        }
        return new Suggestions(this.start, now.length(), matches);
    }

    /** The same for a text that has more letters in front. */
    Suggestions moved(int by) {
        return new Suggestions(this.start + by, this.end + by, this.list);
    }

    static boolean startsWith(String text, String start) {
        return text.regionMatches(true, 0, start, 0, start.length());
    }

    /** In the order in which the game shows names. */
    static void sort(List<String> names) {
        Collections.sort(names, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                int order = a.toLowerCase(Locale.ROOT).compareTo(b.toLowerCase(Locale.ROOT));
                return order != 0 ? order : a.compareTo(b);
            }
        });
    }
}
