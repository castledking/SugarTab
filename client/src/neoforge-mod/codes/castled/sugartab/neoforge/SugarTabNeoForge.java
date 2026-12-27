package codes.castled.sugartab.neoforge;

import java.lang.reflect.Constructor;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** The mod for NeoForge. Everything that happens in the game starts in the mixins, this only has the button for the settings. */
@Mod(value = "sugartab", dist = Dist.CLIENT)
public final class SugarTabNeoForge {
    public SugarTabNeoForge(ModContainer mod) throws ReflectiveOperationException {
        Constructor<?> settings = Class.forName("codes.castled.sugartab.client." + Versions.folder() + ".SettingsScreen").getConstructor(Screen.class);
        mod.registerExtensionPoint(IConfigScreenFactory.class, (IConfigScreenFactory) (container, parent) -> {
            try {
                return (Screen) settings.newInstance(parent);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }
}
