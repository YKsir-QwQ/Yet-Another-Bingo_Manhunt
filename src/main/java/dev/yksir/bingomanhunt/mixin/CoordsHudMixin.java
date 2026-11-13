package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.ManhuntTracking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** Modify the actual coordinate/direction/time message before CoordsHUD records and sends it. */
@Pseudo
@Mixin(targets = "me.jfenn.coordshud.common.hud.HudController", remap = false)
public abstract class CoordsHudMixin {
    @Inject(method = "getPlayerMessage", at = @At("RETURN"), cancellable = true)
    private void manhunt$distance(ServerPlayer player, CallbackInfoReturnable<Component> cir) {
        cir.setReturnValue(ManhuntTracking.append(cir.getReturnValue(), player));
    }
}
