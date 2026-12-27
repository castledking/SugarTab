package codes.castled.sugartab.client;

import java.util.Collection;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** SugarTabForge finds it by its name. */
public final class ForgeClient {
    public ForgeClient() {
        new SugarTabClient(Minecraft.getInstance(), "forge") {
            @Override
            public Collection<String> clientCommands() {
                return ClientCommandHandler.instance.getCommands().keySet();
            }
        };
        // 1.8 fires ticks on a separate FML bus. Later versions return the shared Forge bus here.
        FMLCommonHandler.instance().bus().register(this);
        MinecraftForge.EVENT_BUS.register(new ScreenEvents());
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            SugarTabClient.tick(Minecraft.getInstance(), "forge");
        }
    }
}
