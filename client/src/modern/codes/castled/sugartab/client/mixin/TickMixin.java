package codes.castled.sugartab.client.mixin;

import codes.castled.sugartab.client.SugarTabClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class TickMixin {
    @Inject(method = "tick", at = @At("RETURN"))
    private void sugartab$tick(CallbackInfo info) {
        SugarTabClient.tick((Minecraft) (Object) this);
    }
}
