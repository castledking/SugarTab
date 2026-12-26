package codes.castled.sugartab.client;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.PlayerInfo;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.c2s.play.CommandSuggestionsC2SPacket;
import net.minecraft.network.packet.c2s.play.CustomPayloadC2SPacket;
import net.minecraft.network.packet.s2c.play.CustomPayloadS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.HitResult;

/** What is different between the versions of the game. */
final class Version {
    private Version() {
    }

    static Collection<String> players(ClientPlayNetworkHandler server) {
        List<String> names = new ArrayList<String>();
        // The first two 1.8 releases have no generic signatures.
        for (Object entry : server.getOnlinePlayers()) {
            names.add(((PlayerInfo) entry).getProfile().getName());
        }
        return names;
    }

    static CommandSuggestionsC2SPacket request(Minecraft minecraft, String text) {
        HitResult target = minecraft.crosshairTarget;
        // Feather exposes a top-level HitResult__Type in 1.8 and 1.8.1. The enum names are the same.
        Enum<?> kind = target == null ? null : target.type;
        BlockPos block = kind != null && "BLOCK".equals(kind.name()) ? target.getPos() : null;
        return new CommandSuggestionsC2SPacket(text, block);
    }

    static CustomPayloadC2SPacket payload(String channel, byte[] message) {
        return new CustomPayloadC2SPacket(channel, new PacketByteBuf(Unpooled.wrappedBuffer(message)));
    }

    static byte[] bytes(CustomPayloadS2CPacket packet) {
        byte[] bytes = new byte[packet.getData().readableBytes()];
        packet.getData().getBytes(packet.getData().readerIndex(), bytes);
        return bytes;
    }
}
