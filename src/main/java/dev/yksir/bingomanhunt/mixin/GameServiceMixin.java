package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.*;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(targets = "me.jfenn.bingo.common.game.GameService", remap = false)
public abstract class GameServiceMixin {
    @Inject(method = "start", at = @At("HEAD"), cancellable = true)
    private void manhunt$validate(boolean ignoreWarnings, boolean allowSpectators, CallbackInfoReturnable<Boolean> cir) {
        String error = BingoBridge.validateStart();
        if (error != null) {
            ManhuntRuntime.current().server.getPlayerList().broadcastSystemMessage(Component.literal(error), false);
            cir.setReturnValue(false);
        }
    }
}
