package codes.castled.sugartab.client.mixin;

import codes.castled.sugartab.client.SugarTabClient;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Gui.class)
abstract class ScreenMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen sugartab$setScreen(Screen screen) {
        return SugarTabClient.replace(screen);
    }
}
