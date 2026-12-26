package codes.castled.sugartab.client;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.PlayerInfo;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.CommandSuggestionsC2SPacket;
import net.minecraft.network.packet.c2s.play.CustomPayloadC2SPacket;
import net.minecraft.network.packet.s2c.play.CustomPayloadS2CPacket;

/** 1.7 uses display names, a text-only completion request and byte-array payloads. */
final class Version {
    private Version() {
    }

    static Collection<String> players(ClientPlayNetworkHandler server) {
        List<String> names = new ArrayList<String>();
        for (Object entry : server.onlinePlayers) {
            names.add(((PlayerInfo) entry).name);
        }
        return names;
    }

    static Packet request(Minecraft minecraft, String text) {
        return new CommandSuggestionsC2SPacket(text);
    }

    static Packet payload(String channel, byte[] message) {
        return new CustomPayloadC2SPacket(channel, message);
    }

    static byte[] bytes(CustomPayloadS2CPacket packet) {
        return packet.getData();
    }
}
