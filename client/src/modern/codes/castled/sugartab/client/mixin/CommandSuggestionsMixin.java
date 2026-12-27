package codes.castled.sugartab.client.mixin;

import codes.castled.sugartab.client.SugarTabClient;
import net.minecraft.client.gui.components.CommandSuggestions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** ViaVersion only knows the last request, so the game must not send its own between those of SugarTab. */
@Mixin(CommandSuggestions.class)
abstract class CommandSuggestionsMixin {
    @Inject(method = "updateCommandInfo", at = @At("HEAD"), cancellable = true)
    private void sugartab$update(CallbackInfo info) {
        CommandSuggestions own = (CommandSuggestions) (Object) this;
        if (SugarTabClient.completes(own.screen, own.input.getValue())) {
            info.cancel();
        }
    }
}
