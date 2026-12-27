package codes.castled.sugartab.forge;

import java.util.Set;
import cpw.mods.fml.client.IModGuiFactory;
import cpw.mods.fml.common.Loader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

/** The button for the settings in Forge's list of mods, in 1.7. */
public final class FmlConfigButton implements IModGuiFactory {
    @Override
    public void initialize(Minecraft minecraft) {
    }

    @Override
    public Class<? extends GuiScreen> mainConfigGuiClass() {
        try {
            return ForgeVersions.settings(Loader.instance().getMCVersionString()).asSubclass(GuiScreen.class);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public boolean hasConfigGui() {
        return true;
    }

    @Override
    public GuiScreen createConfigGui(GuiScreen parent) {
        try {
            return this.mainConfigGuiClass().getConstructor(GuiScreen.class).newInstance(parent);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {
        return null;
    }

    @Override
    public RuntimeOptionGuiHandler getHandlerFor(RuntimeOptionCategoryElement element) {
        return null;
    }
}
