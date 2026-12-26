package codes.castled.sugartab.client;

import codes.castled.sugartab.SugarTab;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import java.util.Collection;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.common.MinecraftForge;

@Mod(modid = "sugartab", name = "SugarTab", version = SugarTab.VERSION, acceptableRemoteVersions = "*", acceptedMinecraftVersions = "*")
public final class SugarTabForge {
    @Mod.EventHandler
    public void start(FMLInitializationEvent event) {
        if (event.getSide() == Side.CLIENT) {
            new Client();
        }
    }

    // FML 1.7 has no clientSideOnly annotation property and uses a separate tick event bus.
    public static final class Client extends SugarTabClient {
        Client() {
            super("forge");
            FMLCommonHandler.instance().bus().register(this);
            MinecraftForge.EVENT_BUS.register(this);
        }

        @Override
        public Collection<String> clientCommands() {
            return ClientCommandHandler.instance.getCommands().keySet();
        }

        @SubscribeEvent
        public void open(GuiOpenEvent event) {
            event.gui = SugarTabClient.replace(event.gui);
        }

        @SubscribeEvent
        public void tick(TickEvent.ClientTickEvent event) {
            if (event.phase == TickEvent.Phase.END) {
                SugarTabClient.tick("forge");
            }
        }
    }
}
