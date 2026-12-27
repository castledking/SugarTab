package net.minecraftforge.fml.client;

import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

/** Only for the compiler, with what any version of it has. */
public interface IModGuiFactory {
    void initialize(Minecraft minecraft);

    /** Until 1.11.2. */
    Class<? extends GuiScreen> mainConfigGuiClass();

    Set<RuntimeOptionCategoryElement> runtimeGuiCategories();

    /** Until 1.11.2. */
    RuntimeOptionGuiHandler getHandlerFor(RuntimeOptionCategoryElement element);

    /** Since 1.11.2. */
    boolean hasConfigGui();

    /** Since 1.11.2. */
    GuiScreen createConfigGui(GuiScreen parent);

    class RuntimeOptionCategoryElement {
    }

    interface RuntimeOptionGuiHandler {
    }
}
