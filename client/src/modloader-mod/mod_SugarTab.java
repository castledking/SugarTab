import codes.castled.sugartab.SugarTab;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;

/** The mod for Forge 1.1 to 1.2.5 and for ModLoader, which look for this kind of name. */
public final class mod_SugarTab extends old_SugarTab {
    private Object client;
    private Method frame;

    @Override
    public String getVersion() {
        return SugarTab.VERSION + "+forge";
    }

    @Override
    public void load() {
        try {
            Class<?> type = Class.forName("codes.castled.sugartab.client.v" + game().replace('.', '_') + ".ForgeClient");
            this.client = type.getConstructor().newInstance();
            this.frame = type.getMethod("frame", Minecraft.class);
            for (Method method : ModLoader.class.getMethods()) {
                if (method.getName().equalsIgnoreCase("setInGameHook")) { // 1.1 still wrote it with a big S
                    method.invoke(null, this, true, false);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("SugarTab has nothing for Minecraft " + game(), e);
        }
    }

    @Override
    public boolean onTickInGame(float part, Minecraft game) {
        try {
            this.frame.invoke(this.client, game);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return true;
    }

    /** The name in 1.1. */
    public boolean OnTickInGame(float part, Minecraft game) {
        return this.onTickInGame(part, game);
    }

    /** ModLoader has its version for this, like ModLoader 1.2.3. The one in Forge 1.2.5 has none. */
    private static String game() {
        try {
            return ((String) ModLoader.class.getField("VERSION").get(null)).split(" ")[1];
        } catch (ReflectiveOperationException e) {
            return "1.2.5";
        }
    }
}
