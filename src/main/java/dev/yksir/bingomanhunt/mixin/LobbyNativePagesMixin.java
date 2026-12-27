package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.LobbyNativePages;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(targets = "me.jfenn.bingo.common.menu.MenuPageKt", remap = false)
public abstract class LobbyNativePagesMixin {
    @Inject(method = "createRootPage$lambda$0", at = @At("RETURN"))
    private static void manhunt$pages(Vector3d origin, @Coerce Object options, @Coerce Object game, @Coerce Object state, @Coerce Object component, CallbackInfoReturnable<Object> cir) {
        LobbyNativePages.register(component, origin, options, game, state);
    }
}
