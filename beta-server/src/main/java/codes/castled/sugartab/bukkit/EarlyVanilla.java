package codes.castled.sugartab.bukkit;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** Early CraftBukkit prepends a slash when asking Brigadier for vanilla arguments. Its parser expects no slash. */
final class EarlyVanilla {
    private EarlyVanilla() {
    }

    static boolean needsFix(Command command) {
        String name = command.getClass().getName();
        return name.endsWith(".command.VanillaCommandWrapper")
            && (name.startsWith("org.bukkit.craftbukkit.v1_13_") || name.startsWith("org.bukkit.craftbukkit.v1_14_"));
    }

    @SuppressWarnings("unchecked")
    static List<String> complete(Command command, Player player, String arguments) {
        List<String> words = new ArrayList<>();
        try {
            Class<?> wrapper = command.getClass();
            Field field = wrapper.getDeclaredField("dispatcher");
            field.setAccessible(true);
            Object manager = field.get(command);
            CommandDispatcher<Object> dispatcher = (CommandDispatcher<Object>) manager.getClass().getMethod("a").invoke(manager);
            Method listener = wrapper.getDeclaredMethod("getListener", CommandSender.class);
            listener.setAccessible(true);
            Object source = listener.invoke(command, player);
            // As in CraftBukkit, only take suggestions available on this tick. Never block the server thread.
            Suggestions suggestions = dispatcher.getCompletionSuggestions(dispatcher.parse(command.getName() + arguments, source)).getNow(null);
            if (suggestions != null) {
                for (Suggestion suggestion : suggestions.getList()) words.add(suggestion.getText());
            }
        } catch (ReflectiveOperationException e) {
            // A fork with different internals can still answer through Bukkit.
            return Completer.words(command.tabComplete(player, command.getName(), arguments.substring(1).split(" ", -1)));
        }
        return words;
    }
}
