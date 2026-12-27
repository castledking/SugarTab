package codes.castled.sugartab.bukkit;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Server;
import org.bukkit.command.Command;

/** What a command says about itself: a description, and a usage like /warp &lt;name&gt; [player] that people wrote for people. */
final class Usages {
    /** Shown where a command says nothing about its arguments, as it may still take some. */
    static final Argument MORE = new Argument("...", true);
    static final Usage UNKNOWN = new Usage("", Collections.singletonList(MORE));

    private static final int LONGEST = 120, MOST = 6;
    private static final Pattern ARGUMENT = Pattern.compile("<([^<>\\[\\]() ]{1,32})>|\\[<?([^<>\\[\\]() ]{1,32})>?\\]"), COLOR = Pattern.compile("(?i)\u00a7[0-9a-fk-orx]|&[0-9a-fk-or]");

    static final class Argument {
        final String name;
        final boolean optional;

        Argument(String name, boolean optional) {
            this.name = name;
            this.optional = optional;
        }
    }

    static final class Usage {
        final String description;
        final List<Argument> arguments;

        Usage(String description, List<Argument> arguments) {
            this.description = description;
            this.arguments = arguments;
        }
    }

    private final List<Method> translations;

    Usages(Server server) {
        this.translations = translations(server);
    }

    Usage of(Command command) {
        return parse(this.translate(command.getDescription()), this.translate(command.getUsage()));
    }

    static Usage parse(String description, String usage) {
        description = line(description);
        usage = line(usage);
        if (description.equals("A Mojang provided command.") || description.startsWith("commands.")) description = "";
        if (usage.startsWith("commands.")) usage = "";
        int slash = usage.indexOf('/');
        if (slash > 0 && usage.substring(0, slash).trim().endsWith(":")) usage = usage.substring(slash); // Usage: /warp
        if (description.isEmpty() && usage.startsWith("/") && !usage.contains("<command>")) description = usage;
        return new Usage(shorter(description), arguments(usage));
    }

    /** Only the simple ones. Whatever has several forms ends in dots, which is still right. */
    private static List<Argument> arguments(String usage) {
        List<Argument> found = new ArrayList<Argument>();
        int at = usage.startsWith("/") ? usage.indexOf(' ') : -1;
        boolean simple = at > 0, optional = false;
        Matcher matcher = ARGUMENT.matcher(usage);
        while (simple && at < usage.length()) {
            while (at < usage.length() && usage.charAt(at) == ' ') at++;
            if (at == usage.length()) break;
            matcher.region(at, usage.length());
            simple = matcher.lookingAt() && (matcher.end() == usage.length() || usage.charAt(matcher.end()) == ' ') && found.size() < MOST;
            if (!simple) break;
            optional |= matcher.group(1) == null; // nothing after an optional one can be required
            found.add(new Argument(matcher.group(1) != null ? matcher.group(1) : matcher.group(2), optional));
            at = matcher.end();
        }
        if (!simple) found.add(MORE);
        return found;
    }

    private static String line(String text) {
        if (text == null) return "";
        for (String line : COLOR.matcher(text).replaceAll("").split("\\R")) {
            if (!line.trim().isEmpty()) return line.trim();
        }
        return "";
    }

    private static String shorter(String text) {
        return text.length() <= LONGEST ? text : text.substring(0, LONGEST - 3).trim() + "...";
    }

    /** Since 1.8 the commands of the game itself only have a key like commands.give.usage. */
    private String translate(String text) {
        if (text == null || !text.startsWith("commands.")) return text;
        for (Method method : this.translations) {
            try {
                Object found = method.invoke(null, text);
                if (found instanceof String && !found.equals(text) && !((String) found).isEmpty()) return (String) found;
            } catch (ReflectiveOperationException e) {
                // the next one
            }
        }
        return text;
    }

    private static List<Method> translations(Server server) {
        List<Method> methods = new ArrayList<Method>();
        String here = server.getClass().getName(), version = here.replaceFirst("^org\\.bukkit\\.craftbukkit(\\.v\\w+)?\\..*$", "$1");
        try {
            for (Method method : Class.forName("net.minecraft.server" + version + ".LocaleI18n").getDeclaredMethods()) {
                Class<?>[] types = method.getParameterTypes();
                if (Modifier.isPublic(method.getModifiers()) && Modifier.isStatic(method.getModifiers()) && method.getReturnType() == String.class && types.length == 1 && types[0] == String.class) methods.add(method);
            }
        } catch (ClassNotFoundException e) {
            // its commands have a text there
        }
        return methods;
    }
}
