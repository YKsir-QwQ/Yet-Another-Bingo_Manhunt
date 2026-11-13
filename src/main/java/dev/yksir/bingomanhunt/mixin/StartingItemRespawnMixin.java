package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.ManhuntKeepItems;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class StartingItemRespawnMixin {
    @Inject(method = "restoreFrom", at = @At("RETURN"))
    private void manhunt$copyRemaining(ServerPlayer oldPlayer, boolean alive, CallbackInfo ci) {
        if (!alive && ManhuntKeepItems.active(oldPlayer))
            ManhuntKeepItems.copyRemaining(oldPlayer.getInventory(), ((ServerPlayer) (Object) this).getInventory());
    }
}
