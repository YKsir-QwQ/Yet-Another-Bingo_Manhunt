package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.LobbyLayout;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets = "me.jfenn.bingo.impl.DisplayEntityImpl", remap = false)
public abstract class LobbyDisplayTransformMixin {
    @ModifyVariable(method = "setTransformation", at = @At("HEAD"), argsOnly = true)
    private Matrix4f manhunt$resizeLayout(Matrix4f original) {
        return LobbyLayout.transformation(original);
    }
}
