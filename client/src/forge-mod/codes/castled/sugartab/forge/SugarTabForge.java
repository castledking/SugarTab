package codes.castled.sugartab.forge;

import codes.castled.sugartab.SugarTab;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;

/** The mod for Forge since 1.8. Uses nothing of the game, so the same class works everywhere. */
@Mod(modid = "sugartab", name = "SugarTab", version = SugarTab.VERSION + "+forge", clientSideOnly = true, acceptableRemoteVersions = "*", acceptedMinecraftVersions = "[1.8,1.12.2]", guiFactory = "codes.castled.sugartab.forge.ConfigButton")
public final class SugarTabForge {
    @Mod.EventHandler
    public void start(FMLInitializationEvent event) throws ReflectiveOperationException {
        ForgeVersions.start(Loader.instance().getMCVersionString());
    }
}
