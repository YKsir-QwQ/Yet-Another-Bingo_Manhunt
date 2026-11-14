package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.client.SpectatorHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public abstract class SpectatorHudMixin {
    @Inject(method = "extractHotbarAndDecorations", at = @At("HEAD"), cancellable = true)
    private void manhunt$targetHud(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        if (SpectatorHud.extract(graphics)) ci.cancel();
    }
}
