package codes.castled.sugartab.client;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.util.Collection;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.common.MinecraftForge;

/** SugarTabForge finds it by its name. FML 1.7 uses a separate tick event bus. */
public final class ForgeClient extends SugarTabClient {
    public ForgeClient() {
        super(Minecraft.getInstance(), "forge");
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
            SugarTabClient.tick(Minecraft.getInstance(), "forge");
        }
    }
}
