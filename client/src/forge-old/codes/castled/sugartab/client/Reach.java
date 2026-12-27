package codes.castled.sugartab.client;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/** Reads private fields of the game. A mod can't make them public before Forge 1.7, so the build puts calls to this where the code reads one. */
final class Reach {
    private static final Map<String, Field> FIELDS = new HashMap<String, Field>();

    private Reach() {
    }

    static int number(Object from, String owner, String name) {
        try {
            return field(owner, name).getInt(from);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    static Object object(Object from, String owner, String name) {
        try {
            return field(owner, name).get(from);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Field field(String owner, String name) {
        Field field = FIELDS.get(owner + ' ' + name);
        if (field == null) {
            try {
                field = Class.forName(owner).getDeclaredField(name);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            field.setAccessible(true);
            FIELDS.put(owner + ' ' + name, field);
        }
        return field;
    }
}
