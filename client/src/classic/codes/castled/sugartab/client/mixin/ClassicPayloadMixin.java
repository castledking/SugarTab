package codes.castled.sugartab.client.mixin;

import codes.castled.sugartab.client.SugarTabClient;
import codes.castled.sugartab.protocol.Protocol;
import net.minecraft.client.network.handler.ClientNetworkHandler;
import net.minecraft.network.packet.CustomPayloadPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientNetworkHandler.class)
abstract class ClassicPayloadMixin {
    @Inject(method = "handleCustomPayload", at = @At("HEAD"), cancellable = true)
    private void sugartab$payload(CustomPayloadPacket packet, CallbackInfo info) {
        if (Protocol.CHANNEL.equals(packet.channel)) {
            SugarTabClient.receive(this, packet.data);
            info.cancel();
        }
    }
}
