package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.LobbyLayout;
import me.jfenn.bingo.platform.IEntity;
import org.joml.Matrix4d;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "me.jfenn.bingo.common.menu.MenuInstance", remap = false)
public abstract class LobbyLayoutMixin {
    @Shadow @Final private Matrix4d matrix;
    @Inject(method = "transformPos", at = @At("HEAD"))
    private void manhunt$compact(IEntity entity, CallbackInfo ci) { LobbyLayout.compact(entity, matrix); }
}
