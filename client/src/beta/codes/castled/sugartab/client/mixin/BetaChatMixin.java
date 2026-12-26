package codes.castled.sugartab.client.mixin;

import codes.castled.sugartab.client.SugarTabClient;
import net.minecraft.client.gui.GameGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameGui.class)
abstract class BetaChatMixin {
    @Inject(method = "addChatMessage", at = @At("HEAD"), cancellable = true)
    private void sugartab$receive(String line, CallbackInfo info) {
        if (SugarTabClient.receive(line)) info.cancel();
    }
}
