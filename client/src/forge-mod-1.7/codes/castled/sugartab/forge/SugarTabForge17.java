package codes.castled.sugartab.forge;

import codes.castled.sugartab.SugarTab;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.relauncher.Side;

/** The mod for Forge 1.7, where FML had other packages. Later versions see no mod in this class. */
@Mod(modid = "sugartab", name = "SugarTab", version = SugarTab.VERSION + "+forge", acceptableRemoteVersions = "*", acceptedMinecraftVersions = "[1.7.10]")
public final class SugarTabForge17 {
    @Mod.EventHandler
    public void start(FMLInitializationEvent event) throws ReflectiveOperationException {
        if (event.getSide() == Side.CLIENT) { // FML 1.7 can't leave out a mod on servers
            ForgeVersions.start(Loader.instance().getMCVersionString());
        }
    }
}
