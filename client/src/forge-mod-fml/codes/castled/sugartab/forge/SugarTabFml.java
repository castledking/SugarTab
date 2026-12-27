package codes.castled.sugartab.forge;

import codes.castled.sugartab.SugarTab;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;

/** The mod for Forge 1.3.2 to 1.7.10, where FML had other packages. Later versions see no mod in this class. */
@Mod(modid = "sugartab", name = "SugarTab", version = SugarTab.VERSION + "+forge", acceptableRemoteVersions = "*", acceptedMinecraftVersions = "[1.3.2,1.7.10]", guiFactory = "codes.castled.sugartab.forge.FmlConfigButton")
public final class SugarTabFml {
    private boolean started;

    @Mod.Init
    @Mod.EventHandler
    public void start(FMLInitializationEvent event) throws ReflectiveOperationException {
        FMLCommonHandler handler = FMLCommonHandler.instance();
        // FML can't leave out a mod on servers yet, and the type of this has another package before 1.4.6
        String side = handler.getClass().getMethod("getSide").invoke(handler).toString();
        if (!this.started && side.equals("CLIENT")) {
            this.started = true; // 1.6 calls it for both annotations
            ForgeVersions.start(Loader.instance().getMCVersionString());
        }
    }
}
