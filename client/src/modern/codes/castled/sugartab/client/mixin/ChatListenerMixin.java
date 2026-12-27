package codes.castled.sugartab.client.mixin;

import codes.castled.sugartab.client.SugarTabClient;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatListener.class)
abstract class ChatListenerMixin {
    @Inject(method = "handleSystemMessage", at = @At("HEAD"), cancellable = true)
    private void sugartab$receive(Component message, boolean other, CallbackInfo info) {
        if (SugarTabClient.receive(message.getString())) {
            info.cancel();
        }
    }
}
