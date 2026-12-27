package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.LobbyLayout;
import dev.yksir.bingomanhunt.ManhuntSpawns;
import kotlin.jvm.functions.Function1;
import me.jfenn.bingo.platform.IEntity;
import org.joml.Matrix4d;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "me.jfenn.bingo.common.menu.MenuInstance", remap = false)
public abstract class LobbyLayoutMixin {
    @Shadow @Final private Matrix4d matrix;
    @Redirect(method = "spawn", at = @At(value = "INVOKE", target = "Lkotlin/jvm/functions/Function1;invoke(Ljava/lang/Object;)Ljava/lang/Object;"), require = 2)
    private Object manhunt$initLayout(Function1<Object, ?> initializer, Object entity) {
        if (!ManhuntSpawns.active()) return initializer.invoke(entity);
        return LobbyLayout.duringInit(() -> initializer.invoke(entity));
    }
    @Inject(method = "transformPos", at = @At("HEAD"))
    private void manhunt$compact(IEntity entity, CallbackInfo ci) {
        if (ManhuntSpawns.active()) LobbyLayout.compact(entity, matrix);
    }
}
