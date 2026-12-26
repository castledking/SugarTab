package codes.castled.sugartab.client;

import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class ScreenEvents {
    @SubscribeEvent
    public void open(GuiOpenEvent event) {
        event.setGui(SugarTabClient.replace(event.getGui()));
    }
}
