package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.client.ManhuntClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets = "me.jfenn.bingo.client.world.WorldServiceImpl", remap = false)
public abstract class WorldServiceMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void manhunt$capture(CallbackInfo ci) { ManhuntClient.worldService = this; }
}
