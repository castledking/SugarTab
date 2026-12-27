package codes.castled.sugartab.client;

import codes.castled.sugartab.protocol.Protocol;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.ITickHandler;
import cpw.mods.fml.common.TickType;
import cpw.mods.fml.common.network.IPacketHandler;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.Player;
import cpw.mods.fml.common.registry.TickRegistry;
import java.util.EnumSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.network.Connection;
import net.minecraft.network.packet.CustomPayloadPacket;

/** SugarTabFml finds it by its name. Before 1.7 FML has handlers for ticks and channels instead of events. */
public final class ForgeClient implements ITickHandler, IPacketHandler {
    public ForgeClient() {
        TickRegistry.registerTickHandler(this, FMLCommonHandler.instance().getSide()); // the type of this has another package before 1.4.6
        NetworkRegistry.instance().registerChannel(this, Protocol.CHANNEL);
    }

    @Override
    public void tickStart(EnumSet<TickType> types, Object... data) {
    }

    /** The key for the chat was handled in the same tick, and no other key yet. */
    @Override
    public void tickEnd(EnumSet<TickType> types, Object... data) {
        Minecraft game = Minecraft.getInstance();
        SugarTabClient.tick(game, "forge");
        Screen screen = SugarTabClient.replace(game.screen);
        if (screen != game.screen) {
            game.openScreen(screen);
        }
    }

    @Override
    public EnumSet<TickType> ticks() {
        return EnumSet.of(TickType.CLIENT);
    }

    @Override
    public String getLabel() {
        return "SugarTab";
    }

    @Override
    public void onPacketData(Connection connection, CustomPayloadPacket packet, Player player) {
        SugarTabClient.receive(Minecraft.getInstance().getNetworkHandler(), packet.data);
    }
}
