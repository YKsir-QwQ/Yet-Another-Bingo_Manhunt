package dev.yksir.bingospectator.mixin;

import dev.yksir.bingospectator.client.*;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class SpectatorBackpackKeyMixin {
    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void bingoSpectator$viewInventory(CallbackInfo ci) {
        var client = (Minecraft) (Object) this;
        if (client.gui.screen() == null && SpectatorInventoryView.backpack() && client.options.keyInventory.consumeClick())
            client.gui.setScreen(new SpectatorBackpackScreen(null));
    }
}
