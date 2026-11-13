package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.LobbyTrackingOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets = "me.jfenn.bingo.common.menu.MenuController", remap = false)
public abstract class LobbyMenuMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void manhunt$captureMenu(CallbackInfo ci) { LobbyTrackingOption.attach(this); }
}
