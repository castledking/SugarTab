package codes.castled.sugartab.client;

import codes.castled.sugartab.SugarTab;
import java.util.Collection;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod(modid = "sugartab", name = "SugarTab", version = SugarTab.VERSION, clientSideOnly = true, acceptableRemoteVersions = "*", acceptedMinecraftVersions = "*")
public final class SugarTabForge {
    @Mod.EventHandler
    public void start(FMLInitializationEvent event) {
        new SugarTabClient("forge") {
            @Override
            public Collection<String> clientCommands() {
                return ClientCommandHandler.instance.getCommands().keySet();
            }
        };
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new ScreenEvents());
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            SugarTabClient.tick("forge");
        }
    }
}
