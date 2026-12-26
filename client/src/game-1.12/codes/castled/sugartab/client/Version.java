package codes.castled.sugartab.client;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.PlayerInfo;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.CommandSuggestionsC2SPacket;
import net.minecraft.network.packet.c2s.play.CustomPayloadC2SPacket;
import net.minecraft.network.packet.s2c.play.CustomPayloadS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.HitResult;

/** What is different between the versions of the game. */
final class Version {
    static final String GAME = "1.12.2";

    private Version() {
    }

    static Collection<String> players(ClientPlayNetworkHandler server) {
        List<String> names = new ArrayList<String>();
        for (PlayerInfo player : server.getOnlinePlayers()) {
            names.add(player.getProfile().getName());
        }
        return names;
    }

    static Packet<?> request(Minecraft minecraft, String text) {
        HitResult target = minecraft.crosshairTarget;
        BlockPos block = target != null && target.type == HitResult.Type.BLOCK ? target.getPos() : null;
        return new CommandSuggestionsC2SPacket(text, block, false);
    }

    static Packet<?> payload(String channel, byte[] message) {
        return new CustomPayloadC2SPacket(channel, new PacketByteBuf(Unpooled.wrappedBuffer(message)));
    }

    static byte[] bytes(CustomPayloadS2CPacket packet) {
        byte[] bytes = new byte[packet.getData().readableBytes()];
        packet.getData().getBytes(packet.getData().readerIndex(), bytes);
        return bytes;
    }
}
