package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.client.BingoScreenActions;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "me.jfenn.bingo.client.common.hud.screen.BingoHudScreen", remap = false)
public abstract class BingoHudActionsMixin {
    @Unique private BingoScreenActions manhunt$actions;
    @Inject(method = "init", at = @At("RETURN"))
    private void manhunt$installActions(CallbackInfo ci) {
        if (manhunt$actions == null) manhunt$actions = new BingoScreenActions(this);
        manhunt$actions.install();
    }
    @Inject(method = {"updatePositions", "render"}, at = @At("RETURN"))
    private void manhunt$layoutActions(CallbackInfo ci) { if (manhunt$actions != null) manhunt$actions.layout(); }
}
